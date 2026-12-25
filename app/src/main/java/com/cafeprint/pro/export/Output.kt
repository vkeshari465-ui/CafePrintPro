package com.cafeprint.pro.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.*
import android.print.*
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream

object Output {
    /** [activity] must be an Activity context. */
    fun print(activity: Context, pdf: File, widthMm: Float, heightMm: Float, gray: Boolean) {
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(old: PrintAttributes?, new: PrintAttributes, signal: CancellationSignal,
                                  callback: LayoutResultCallback, extras: Bundle?) {
                if (signal.isCanceled) return callback.onLayoutCancelled()
                callback.onLayoutFinished(PrintDocumentInfo.Builder("CafePrint.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != new)
            }
            override fun onWrite(pages: Array<out PageRange>, dest: ParcelFileDescriptor,
                                 signal: CancellationSignal, callback: WriteResultCallback) {
                try {
                    pdf.inputStream().use { i -> ParcelFileDescriptor.AutoCloseOutputStream(dest.dup()).use { i.copyTo(it) } }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) { callback.onWriteFailed(e.message) }
            }
        }
        val landscape = widthMm > heightMm
        val base = if (maxOf(widthMm, heightMm) > 200) PrintAttributes.MediaSize.ISO_A4 else PrintAttributes.MediaSize.NA_INDEX_4X6
        val attrs = PrintAttributes.Builder()
            .setMediaSize(if (landscape) base.asLandscape() else base.asPortrait())
            .setColorMode(if (gray) PrintAttributes.COLOR_MODE_MONOCHROME else PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        (activity.getSystemService(Context.PRINT_SERVICE) as PrintManager).print("CafePrint Pro", adapter, attrs)
    }

    /** Saves into Downloads/CafePrint; no storage permission needed on Android 10+. */
    fun save(ctx: Context, name: String, mime: String, write: (OutputStream) -> Unit): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/CafePrint")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
        ctx.contentResolver.openOutputStream(uri)!!.use(write)
        return uri
    }

    fun share(activity: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(Intent.createChooser(intent, "Share"))
    }
}
