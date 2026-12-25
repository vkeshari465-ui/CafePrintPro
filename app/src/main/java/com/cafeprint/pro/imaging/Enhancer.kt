package com.cafeprint.pro.imaging

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

enum class Preset(val label: String) {
    ORIGINAL("Original"), NO_SHADOW("No Shadow"), LIGHTEN("Lighten"), AUTO_CLEAN("Magic"), GRAY("Grayscale"), SHARP_BW("B&W")
}

/** Classical filters only: nothing is generated, so no characters are invented. */
object Enhancer {
    fun apply(src: Bitmap, preset: Preset, contrast: Float, brightness: Float, shadow: Float): Bitmap {
        val rgba = Mat().also { Utils.bitmapToMat(src, it) }
        var img = Mat().also { Imgproc.cvtColor(rgba, it, Imgproc.COLOR_RGBA2RGB) }

        if (preset != Preset.ORIGINAL && shadow > 0f) img = removeShadow(img, shadow)

        if (preset == Preset.SHARP_BW) {
            val gray = Mat().also { Imgproc.cvtColor(img, it, Imgproc.COLOR_RGB2GRAY) }
            Imgproc.adaptiveThreshold(gray, gray, 255.0, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C, Imgproc.THRESH_BINARY, 31, 15.0)
            Imgproc.cvtColor(gray, img, Imgproc.COLOR_GRAY2RGB)
        } else if (preset == Preset.AUTO_CLEAN) {
            // Unsharp mask for faint Hindi/English print.
            val blur = Mat().also { Imgproc.GaussianBlur(img, it, Size(0.0, 0.0), 2.0) }
            Core.addWeighted(img, 1.6, blur, -0.6, 0.0, img)
        }

        if (preset == Preset.LIGHTEN) img.convertTo(img, -1, 1.08, 28.0)
        if (preset == Preset.GRAY) {
            val gray = Mat().also { Imgproc.cvtColor(img, it, Imgproc.COLOR_RGB2GRAY) }
            Imgproc.cvtColor(gray, img, Imgproc.COLOR_GRAY2RGB)
        }

        val alpha = 1.0 + (contrast - 0.5f)          // 0.5..1.5
        val beta = brightness * 100.0 + 128 * (1 - alpha)
        img.convertTo(img, -1, alpha, beta)
        return Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(img, it) }
    }

    /** Divides each channel by the estimated paper background. */
    private fun removeShadow(img: Mat, strength: Float): Mat {
        val channels = ArrayList<Mat>().also { Core.split(img, it) }
        val flat = channels.map { c ->
            val small = Mat().also { Imgproc.resize(c, it, Size(), 0.25, 0.25, Imgproc.INTER_AREA) }
            Imgproc.dilate(small, small, Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(9.0, 9.0)))
            Imgproc.medianBlur(small, small, 21)
            val bg = Mat().also { Imgproc.resize(small, it, c.size()) }
            Mat().also { Core.divide(c, bg, it, 245.0) }
        }
        val out = Mat().also { Core.merge(flat, it) }
        Core.addWeighted(out, strength.toDouble(), img, 1.0 - strength, 0.0, out)
        return out
    }
}
