package com.cafeprint.pro.export

import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.cafeprint.pro.core.Sheet
import java.io.OutputStream

/** One drawing routine for preview, PDF and JPG, so they always match. */
object SheetRenderer {
    private const val PT_PER_MM = 72f / 25.4f
    private const val PX_PER_MM = 300f / 25.4f

    private fun draw(canvas: Canvas, sheet: Sheet, images: List<Bitmap>, gray: Boolean, guides: Boolean) {
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (gray) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        val line = Paint().apply { style = Paint.Style.STROKE; color = Color.GRAY; strokeWidth = 0.2f }
        for (item in sheet.items) {
            val bmp = images.getOrNull(item.slot) ?: continue
            val r = item.rect
            val dst = RectF(r.left, r.top, r.right, r.bottom)
            canvas.drawBitmap(bmp, null, dst, paint)
            if (guides) canvas.drawRect(dst, line)
        }
    }

    fun bitmap(sheet: Sheet, images: List<Bitmap>, gray: Boolean, guides: Boolean, scale: Float = 1f): Bitmap {
        val px = PX_PER_MM * scale
        val out = Bitmap.createBitmap((sheet.widthMm * px).toInt(), (sheet.heightMm * px).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(out).also { it.scale(px, px); draw(it, sheet, images, gray, guides) }
        return out
    }

    fun pdf(out: OutputStream, sheet: Sheet, images: List<Bitmap>, gray: Boolean, guides: Boolean) {
        val doc = PdfDocument()
        try {
            val info = PdfDocument.PageInfo.Builder(
                Math.round(sheet.widthMm * PT_PER_MM), Math.round(sheet.heightMm * PT_PER_MM), 1).create()
            val page = doc.startPage(info)
            page.canvas.scale(PT_PER_MM, PT_PER_MM)
            draw(page.canvas, sheet, images, gray, guides)
            doc.finishPage(page)
            doc.writeTo(out)
        } finally { doc.close() }
    }
}
