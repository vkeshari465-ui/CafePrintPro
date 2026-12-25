package com.cafeprint.pro.imaging

import android.graphics.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object Background {
    /** ALPHA_8 mask: opaque = person. */
    suspend fun mask(photo: Bitmap): Bitmap = suspendCancellableCoroutine { cont ->
        val segmenter = Segmentation.getClient(
            SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())
        segmenter.process(InputImage.fromBitmap(photo, 0))
            .addOnSuccessListener { result ->
                val buf = result.buffer.apply { rewind() }
                val pixels = IntArray(result.width * result.height) {
                    val a = ((buf.float - 0.3f) / 0.4f).coerceIn(0f, 1f)
                    Color.argb((a * 255).toInt(), 0, 0, 0)
                }
                val mask = Bitmap.createBitmap(pixels, result.width, result.height, Bitmap.Config.ARGB_8888)
                cont.resume(Bitmap.createScaledBitmap(mask, photo.width, photo.height, true).extractAlpha())
                segmenter.close()
            }
            .addOnFailureListener { cont.resumeWithException(it); segmenter.close() }
    }

    /** Manual brush: erase = true removes, false restores. */
    fun brush(mask: Bitmap, x: Float, y: Float, radius: Float, erase: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            if (erase) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        Canvas(mask).drawCircle(x, y, radius, paint)
    }

    fun compose(photo: Bitmap, mask: Bitmap, color: Int, feather: Float): Bitmap {
        // OpenCV cannot read ALPHA_8, so blur an ARGB copy and move the result into alpha.
        val argb = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        Canvas(argb).apply {
            drawColor(Color.BLACK)
            drawBitmap(mask, 0f, 0f, Paint().apply { this.color = Color.WHITE })
        }
        val rgba = Mat().also { Utils.bitmapToMat(argb, it) }
        val gray = Mat().also { Imgproc.cvtColor(rgba, it, Imgproc.COLOR_RGBA2GRAY) }
        val sigma = 0.1 + feather * photo.width / 200.0
        Imgproc.GaussianBlur(gray, gray, Size(0.0, 0.0), sigma)
        val zero = Mat.zeros(gray.size(), gray.type())
        val alpha = Mat().also { Core.merge(listOf(zero, zero, zero, gray), it) }
        val soft = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(alpha, it) }

        val cut = Bitmap.createBitmap(photo.width, photo.height, Bitmap.Config.ARGB_8888)
        Canvas(cut).apply {
            drawBitmap(photo, 0f, 0f, null)
            drawBitmap(soft, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        }
        return Bitmap.createBitmap(photo.width, photo.height, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply { drawColor(color); drawBitmap(cut, 0f, 0f, null) }
        }
    }

    /** Centre crop to 35:45, keeping the top (head) when trimming height. */
    fun cropPassport(src: Bitmap): Bitmap {
        val ratio = 35f / 45f
        return if (src.width.toFloat() / src.height > ratio) {
            val w = (src.height * ratio).toInt()
            Bitmap.createBitmap(src, (src.width - w) / 2, 0, w, src.height)
        } else {
            val h = (src.width / ratio).toInt()
            Bitmap.createBitmap(src, 0, (src.height - h) / 5, src.width, h)
        }
    }
}
