package com.cafeprint.pro.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cafeprint.pro.export.Output
import com.cafeprint.pro.imaging.Corner
import com.cafeprint.pro.imaging.Marks
import com.cafeprint.pro.imaging.Loader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream

/** Pages are re-written as images: text in the output is not selectable. */
private fun writePdf(out: OutputStream, pages: List<Bitmap>, maxSide: Int) {
    val doc = PdfDocument()
    try {
        pages.forEachIndexed { i, page ->
            val s = minOf(1f, maxSide.toFloat() / maxOf(page.width, page.height))
            val bmp = Bitmap.createScaledBitmap(page, (page.width * s).toInt(), (page.height * s).toInt(), true)
            // RGB_565 keeps compressed files smaller.
            val small = if (maxSide < 2000) bmp.copy(Bitmap.Config.RGB_565, false) else bmp
            val landscape = page.width > page.height
            val w = if (landscape) 842 else 595
            val h = if (landscape) 595 else 842
            val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
            val fit = minOf(w.toFloat() / small.width, h.toFloat() / small.height)
            val dw = small.width * fit
            val dh = small.height * fit
            val canvas: Canvas = pdfPage.canvas
            canvas.drawBitmap(small, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(pdfPage)
        }
        doc.writeTo(out)
    } finally { doc.close() }
}

@Composable
fun PdfScreen(m: AppModel) {
    val ctx = LocalContext.current
    val originals = m.pdfPages.filter { it.selected }.map { it.bitmap }
    var watermark by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var corner by remember { mutableStateOf(Corner.RIGHT) }
    var signature by remember { mutableStateOf<Bitmap?>(null) }
    var signAll by remember { mutableStateOf(false) }
    // Signature goes on the last chosen page unless "all pages" is ticked.
    fun marked(i: Int, page: Bitmap) =
        Marks.apply(page, watermark, note, signature.takeIf { signAll || i == originals.lastIndex }, corner)
    fun output() = originals.mapIndexed(::marked)
    val chosen = originals

    fun savePdf(maxSide: Int) = m.work {
        withContext(Dispatchers.IO) {
            Output.save(ctx, "doc_${System.currentTimeMillis()}.pdf", "application/pdf") { writePdf(it, output(), maxSide) }
        }
        m.message = "Saved: Downloads/CafePrint"
    }

    Page("PDF Tools (${chosen.size}/${m.pdfPages.size} pages)") {
        Text("कई files = merge। Page हटाने या split के लिए untick करें। नीचे preview देखें।")
        m.pdfPages.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(item.selected, { on ->
                    m.pdfPages = m.pdfPages.mapIndexed { n, p -> if (n == i) p.copy(selected = on) else p }
                })
                Image(item.bitmap.asImageBitmap(), "Page ${i + 1}", Modifier.size(140.dp))
                TextButton({
                    m.pdfPages = m.pdfPages.mapIndexed { n, p -> if (n == i) p.copy(bitmap = Loader.rotate(p.bitmap, 90f)) else p }
                }) { Text("⟳ 90°") }
                TextButton({
                    m.pdfPages = m.pdfPages.toMutableList().apply { add(i - 1, removeAt(i)) }
                }, enabled = i > 0) { Text("↑") }
            }
        }
        MarkControls(watermark, { watermark = it }, note, { note = it }, corner, { corner = it }) { signature = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(signAll, { signAll = it })
            Text("हर page पर sign")
        }
        if (originals.isNotEmpty()) {
            Text("Save से पहले preview (आखिरी page)")
            val preview = remember(originals.last(), watermark, note, signature, corner) {
                marked(originals.lastIndex, originals.last())
            }
            ZoomImage(preview)
        }
        OcrSection(m, originals)
        BigButton("Selected pages → PDF", chosen.isNotEmpty()) { savePdf(2480) }
        BigButton("Compressed PDF (छोटी size)", chosen.isNotEmpty()) { savePdf(1240) }
        BigButton("Pages → JPG", chosen.isNotEmpty()) {
            m.work {
                withContext(Dispatchers.IO) {
                    output().forEachIndexed { i, page ->
                        Output.save(ctx, "page${i + 1}_${System.currentTimeMillis()}.jpg", "image/jpeg") {
                            page.compress(Bitmap.CompressFormat.JPEG, 90, it)
                        }
                    }
                }
                m.message = "Saved: Downloads/CafePrint"
            }
        }
    }
}
