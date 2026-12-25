package com.cafeprint.pro.imaging

import android.graphics.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class Corner { LEFT, CENTER, RIGHT }

/** Watermark, note and signature drawn onto a copy of a page. */
object Marks {
    fun apply(page: Bitmap, watermark: String, note: String, signature: Bitmap?, corner: Corner): Bitmap {
        if (watermark.isBlank() && note.isBlank() && signature == null) return page
        val out = page.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (watermark.isNotBlank()) {
            paint.color = Color.argb(70, 90, 90, 90)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 100f
            paint.textSize = minOf(w / 12, 100f * w * 0.85f / paint.measureText(watermark))
            canvas.save()
            canvas.rotate(-35f, w / 2, h / 2)
            canvas.drawText(watermark, w / 2, h / 2, paint)
            canvas.restore()
        }
        if (note.isNotBlank()) {
            paint.color = Color.BLACK
            paint.textAlign = Paint.Align.LEFT
            paint.textSize = w / 40
            canvas.drawText(note, w * 0.05f, h - w / 30, paint)
        }
        if (signature != null) {
            val sw = w * 0.25f
            val sh = sw * signature.height / signature.width
            val x = when (corner) { Corner.LEFT -> w * 0.06f; Corner.CENTER -> (w - sw) / 2; Corner.RIGHT -> w * 0.94f - sw }
            val y = h - sh - w * 0.08f
            paint.color = Color.BLACK
            canvas.drawBitmap(signature, null, RectF(x, y, x + sw, y + sh), paint)
        }
        return out
    }

    /** On-device OCR for English and Hindi (Devanagari). */
    suspend fun text(page: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        recognizer.process(InputImage.fromBitmap(page, 0))
            .addOnSuccessListener { cont.resume(it.text); recognizer.close() }
            .addOnFailureListener { cont.resumeWithException(it); recognizer.close() }
    }
}
