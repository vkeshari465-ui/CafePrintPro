package com.cafeprint.pro.imaging

import android.graphics.Bitmap
import android.graphics.PointF
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.atan2
import kotlin.math.hypot

/** 4 corners in order: top-left, top-right, bottom-right, bottom-left (bitmap pixels). */
typealias Quad = List<PointF>

object DocScanner {
    const val CARD_PX_W = 1011   // 85.6 mm at 300 DPI
    const val CARD_PX_H = 638    // 54 mm at 300 DPI

    fun fullQuad(b: Bitmap): Quad = listOf(
        PointF(0f, 0f), PointF(b.width.toFloat(), 0f),
        PointF(b.width.toFloat(), b.height.toFloat()), PointF(0f, b.height.toFloat()))

    /** Finds up to [max] four-sided documents, largest first. */
    fun detect(bitmap: Bitmap, max: Int = 2): List<Quad> {
        val src = Mat().also { Utils.bitmapToMat(bitmap, it) }
        val scale = 800.0 / maxOf(src.width(), src.height())
        val small = Mat()
        Imgproc.resize(src, small, Size(), scale, scale, Imgproc.INTER_AREA)
        val gray = Mat()
        Imgproc.cvtColor(small, gray, Imgproc.COLOR_RGBA2GRAY)
        Imgproc.GaussianBlur(gray, gray, Size(5.0, 5.0), 0.0)
        val edges = Mat()
        Imgproc.Canny(gray, edges, 40.0, 120.0)
        Imgproc.dilate(edges, edges, Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0)))

        val contours = ArrayList<MatOfPoint>()
        Imgproc.findContours(edges, contours, Mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
        val minArea = small.width() * small.height() * 0.06
        val found = mutableListOf<Pair<Double, Quad>>()
        val centres = mutableListOf<PointF>()
        contours.sortedByDescending { Imgproc.contourArea(it) }.forEach { c ->
            val area = Imgproc.contourArea(c)
            if (area < minArea || found.size >= max) return@forEach
            val curve = MatOfPoint2f(*c.toArray())
            val approx = MatOfPoint2f()
            Imgproc.approxPolyDP(curve, approx, 0.02 * Imgproc.arcLength(curve, true), true)
            val pts = approx.toArray()
            if (pts.size != 4 || !Imgproc.isContourConvex(MatOfPoint(*pts))) return@forEach
            val cx = pts.map { it.x }.average().toFloat()
            val cy = pts.map { it.y }.average().toFloat()
            // Skip the inner/outer duplicate of a border already taken.
            if (centres.any { hypot((it.x - cx).toDouble(), (it.y - cy).toDouble()) < 40 }) return@forEach
            centres += PointF(cx, cy)
            found += area to order(pts.map { PointF((it.x / scale).toFloat(), (it.y / scale).toFloat()) })
        }
        // Reading order: top-to-bottom, then left-to-right.
        return found.map { it.second }.sortedWith(compareBy({ (it[0].y / (bitmap.height / 4f)).toInt() }, { it[0].x }))
    }

    private fun order(p: List<PointF>): Quad = listOf(
        p.minBy { it.x + it.y }, p.maxBy { it.x - it.y },
        p.maxBy { it.x + it.y }, p.minBy { it.x - it.y })

    private fun dist(a: PointF, b: PointF) = hypot(a.x - b.x, a.y - b.y)

    /** Perspective-corrects [quad]. With card = true the output is exactly CR-80 at 300 DPI, landscape. */
    fun warp(bitmap: Bitmap, quad: Quad, card: Boolean): Bitmap {
        var q = quad
        var w = maxOf(dist(q[0], q[1]), dist(q[3], q[2]))
        var h = maxOf(dist(q[0], q[3]), dist(q[1], q[2]))
        if (card && h > w) {           // card photographed sideways
            q = listOf(q[3], q[0], q[1], q[2])
            w = h.also { h = w }
        }
        val outW = if (card) CARD_PX_W else w.toInt().coerceAtLeast(1)
        val outH = if (card) CARD_PX_H else h.toInt().coerceAtLeast(1)
        val src = Mat().also { Utils.bitmapToMat(bitmap, it) }
        val from = MatOfPoint2f(*q.map { Point(it.x.toDouble(), it.y.toDouble()) }.toTypedArray())
        val to = MatOfPoint2f(Point(0.0, 0.0), Point(outW.toDouble(), 0.0), Point(outW.toDouble(), outH.toDouble()), Point(0.0, outH.toDouble()))
        val out = Mat()
        Imgproc.warpPerspective(src, out, Imgproc.getPerspectiveTransform(from, to), Size(outW.toDouble(), outH.toDouble()), Imgproc.INTER_CUBIC)
        return Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(out, it) }
    }

    /** Straightens slightly tilted text lines (up to 10 degrees). Pixels are only rotated. */
    fun deskew(bitmap: Bitmap): Bitmap {
        val src = Mat().also { Utils.bitmapToMat(bitmap, it) }
        val gray = Mat().also { Imgproc.cvtColor(src, it, Imgproc.COLOR_RGBA2GRAY) }
        val edges = Mat().also { Imgproc.Canny(gray, it, 50.0, 150.0) }
        val lines = Mat()
        Imgproc.HoughLinesP(edges, lines, 1.0, Math.PI / 360, 100, src.width() / 5.0, 10.0)
        val angles = (0 until lines.rows()).map {
            val l = lines.get(it, 0)
            Math.toDegrees(atan2(l[3] - l[1], l[2] - l[0]))
        }.filter { it in -10.0..10.0 }.sorted()
        if (angles.isEmpty()) return bitmap
        val angle = angles[angles.size / 2]
        val out = Mat()
        val m = Imgproc.getRotationMatrix2D(Point(src.width() / 2.0, src.height() / 2.0), angle, 1.0)
        Imgproc.warpAffine(src, out, m, src.size(), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, Scalar(255.0, 255.0, 255.0, 255.0))
        return Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { Utils.matToBitmap(out, it) }
    }
}
