package com.cafeprint.pro.imaging

import android.content.Context
import android.graphics.*
import android.graphics.pdf.LoadParams
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.UUID

object Loader {
    private const val MAX_SIDE = 3000

    fun cacheDir(ctx: Context) = File(ctx.cacheDir, "customer").apply { mkdirs() }

    /** Share URIs are temporary, so copy immediately. */
    fun importToCache(ctx: Context, uri: Uri): File {
        val ext = if (ctx.contentResolver.getType(uri) == "application/pdf") "pdf" else "img"
        val file = File(cacheDir(ctx), "${UUID.randomUUID()}.$ext")
        ctx.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        return file
    }

    fun clear(ctx: Context) { cacheDir(ctx).deleteRecursively() }

    /** ImageDecoder applies the photo's EXIF rotation. */
    fun image(file: File): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val w = info.size.width
            val h = info.size.height
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(w, h))
            decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
        }

    /** Password PDFs (common for e-documents) need Android 15+. Throws SecurityException otherwise. */
    fun pdfPages(file: File, password: String? = null, maxSide: Int = 2480, maxPages: Int = 40): List<Bitmap> {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = if (password != null && Build.VERSION.SDK_INT >= 35) {
            PdfRenderer(fd, LoadParams.Builder().setPassword(password).build())
        } else PdfRenderer(fd)
        return renderer.use { pdf ->
            (0 until minOf(pdf.pageCount, maxPages)).map { i ->
                pdf.openPage(i).use { page ->
                    val scale = maxSide.toFloat() / maxOf(page.width, page.height)
                    val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    bmp
                }
            }
        }
    }

    fun rotate(src: Bitmap, degrees: Float): Bitmap =
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(degrees) }, true)
}
