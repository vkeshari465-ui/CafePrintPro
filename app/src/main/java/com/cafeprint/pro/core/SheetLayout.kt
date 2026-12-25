package com.cafeprint.pro.core

data class RectMm(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right get() = left + width
    val bottom get() = top + height
}

/** slot = which bitmap goes into this rectangle (0 = front/photo, 1 = back). */
data class Placement(val slot: Int, val rect: RectMm)

data class Sheet(val widthMm: Float, val heightMm: Float, val items: List<Placement>)

enum class CardLayout { SIDE_BY_SIDE, STACKED }
enum class PaperSize { A4, INCH_4X6 }

object SheetLayout {
    const val A4_W = 210f
    const val A4_H = 297f
    const val CARD_W = 85.6f
    const val CARD_H = 54f
    const val PHOTO_W = 35f
    const val PHOTO_H = 45f

    /** Cards start at the very top of A4; [sets] repeats the pair further down. */
    fun idCards(layout: CardLayout, topMarginMm: Float, sets: Int, hasBack: Boolean, gap: Float = 6f): Sheet {
        val items = mutableListOf<Placement>()
        val sides = if (hasBack) 2 else 1
        val sideBySide = layout == CardLayout.SIDE_BY_SIDE
        val rowWidth = if (sideBySide) sides * CARD_W + (sides - 1) * gap else CARD_W
        val setHeight = if (sideBySide) CARD_H else sides * CARD_H + (sides - 1) * gap
        val left = (A4_W - rowWidth) / 2
        for (set in 0 until sets) {
            val top = topMarginMm + set * (setHeight + gap)
            if (top + setHeight > A4_H) break
            for (s in 0 until sides) {
                val x = if (sideBySide) left + s * (CARD_W + gap) else left
                val y = if (sideBySide) top else top + s * (CARD_H + gap)
                items += Placement(s, RectMm(x, y, CARD_W, CARD_H))
            }
        }
        return Sheet(A4_W, A4_H, items)
    }

    fun allowedCounts(paper: PaperSize) = if (paper == PaperSize.INCH_4X6) listOf(8) else listOf(8, 12, 16, 32)

    fun photos(paper: PaperSize, count: Int, topMarginMm: Float = 5f): Sheet {
        require(count in allowedCounts(paper)) { "$count photos do not fit on $paper" }
        // 4x6 is used in landscape; 32 copies need A4 landscape.
        val (w, h) = when {
            paper == PaperSize.INCH_4X6 -> 152.4f to 101.6f
            count == 32 -> A4_H to A4_W
            else -> A4_W to A4_H
        }
        val cols = if (count == 32) 8 else 4
        val gap = if (count == 32) 1f else 2f
        val left = (w - (cols * PHOTO_W + (cols - 1) * gap)) / 2
        val rows = (count + cols - 1) / cols
        val top = minOf(topMarginMm, (h - (rows * PHOTO_H + (rows - 1) * gap)) / 2)
        val items = List(count) { i ->
            Placement(0, RectMm(left + (i % cols) * (PHOTO_W + gap), top + (i / cols) * (PHOTO_H + gap), PHOTO_W, PHOTO_H))
        }
        return Sheet(w, h, items)
    }

    /** Up to 8 pictures on A4, two per row, each fitted inside its cell. [sizes] are pixel width to height. */
    fun collage(sizes: List<Pair<Int, Int>>, margin: Float = 5f, gap: Float = 4f): Sheet {
        val n = sizes.size.coerceIn(1, 8)
        val cols = if (n <= 2) 1 else 2
        val rows = (n + cols - 1) / cols
        val cellW = (A4_W - 2 * margin - (cols - 1) * gap) / cols
        val cellH = (A4_H - 2 * margin - (rows - 1) * gap) / rows
        val items = sizes.take(n).mapIndexed { i, (pw, ph) ->
            val scale = minOf(cellW / pw, cellH / ph)
            val w = pw * scale
            val h = ph * scale
            val x = margin + (i % cols) * (cellW + gap) + (cellW - w) / 2
            val y = margin + (i / cols) * (cellH + gap) + (cellH - h) / 2
            Placement(i, RectMm(x, y, w, h))
        }
        return Sheet(A4_W, A4_H, items)
    }

    fun fullPage(imageW: Int, imageH: Int, margin: Float = 5f): Sheet {
        val scale = minOf((A4_W - 2 * margin) / imageW, (A4_H - 2 * margin) / imageH)
        val w = imageW * scale
        val h = imageH * scale
        return Sheet(A4_W, A4_H, listOf(Placement(0, RectMm((A4_W - w) / 2, margin, w, h))))
    }
}
