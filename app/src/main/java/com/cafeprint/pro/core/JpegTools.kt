package com.cafeprint.pro.core

object JpegTools {
    /**
     * Highest quality that fits [maxBytes]; shrinks the image if even quality 40 is too big.
     * [encode] gets (scale, quality). Returns null if nothing fits.
     */
    fun fitToSize(maxBytes: Int, encode: (Float, Int) -> ByteArray): ByteArray? {
        var scale = 1f
        repeat(12) {
            var lo = 40
            var hi = 95
            var best: ByteArray? = null
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                val out = encode(scale, mid)
                if (out.size <= maxBytes) { best = out; lo = mid + 1 } else hi = mid - 1
            }
            if (best != null) return best
            scale *= 0.85f
        }
        return null
    }

    /** Writes the DPI into a JFIF header; leaves other data untouched. */
    fun withDpi(jpeg: ByteArray, dpi: Int): ByteArray {
        if (jpeg.size < 18 || jpeg[6] != 'J'.code.toByte() || jpeg[7] != 'F'.code.toByte()) return jpeg
        return jpeg.copyOf().also {
            it[13] = 1
            it[14] = (dpi shr 8).toByte(); it[15] = dpi.toByte()
            it[16] = (dpi shr 8).toByte(); it[17] = dpi.toByte()
        }
    }
}
