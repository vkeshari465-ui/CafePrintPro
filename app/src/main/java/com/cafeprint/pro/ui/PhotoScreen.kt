package com.cafeprint.pro.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cafeprint.pro.core.*
import com.cafeprint.pro.export.Output
import com.cafeprint.pro.imaging.Background
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private val colours = listOf("White" to "#FFFFFF", "Light Blue" to "#BBDEFB", "Sky" to "#4FC3F7", "Off-White" to "#FAF7F0")

@Composable
fun PhotoScreen(m: AppModel) {
    val ctx = LocalContext.current
    val photo = m.photo ?: return
    val mask = m.mask ?: return
    var hex by remember { mutableStateOf("#FFFFFF") }
    var feather by remember { mutableFloatStateOf(0.35f) }
    var brush by remember { mutableFloatStateOf(0.05f) }
    var erase by remember { mutableStateOf(true) }
    var paper by remember { mutableStateOf(PaperSize.INCH_4X6) }
    var count by remember { mutableIntStateOf(8) }
    var guides by remember { mutableStateOf(true) }
    var gray by remember { mutableStateOf(false) }
    var kb by remember { mutableIntStateOf(50) }
    val colour = runCatching { android.graphics.Color.parseColor(hex) }.getOrDefault(android.graphics.Color.WHITE)
    val result by produceState<Bitmap?>(null, photo, m.maskVersion, colour, feather) {
        value = withContext(Dispatchers.Default) { Background.compose(photo, mask, colour, feather) }
    }

    Page("Photo Studio + Preview") {
        val img = result ?: return@Page
        SheetActions(m, "Passport Photo", SheetLayout.photos(paper, count), listOf(img), gray, guides)
        Choices(PaperSize.entries.toList(), paper, { if (it == PaperSize.A4) "A4" else "4×6" }) {
            paper = it; if (count !in SheetLayout.allowedCounts(it)) count = 8
        }
        Choices(SheetLayout.allowedCounts(paper), count, { "$it" }) { count = it }
        Choices(listOf(false, true), gray, { if (it) "B&W" else "Color" }) { gray = it }
        Choices(listOf(true, false), guides, { if (it) "Cut lines" else "No lines" }) { guides = it }

        Text("Background")
        Choices(colours.map { it.second }, hex, { h -> colours.first { it.second == h }.first }) { hex = it }
        OutlinedTextField(hex, { hex = it.take(7) }, label = { Text("Custom hex") })
        Labeled("Edge feather", feather, 0f..1f) { feather = it }

        Text("Brush: photo पर उँगली चलाएँ")
        Choices(listOf(true, false), erase, { if (it) "Erase" else "Restore" }) { erase = it }
        Labeled("Brush size", brush, 0.02f..0.15f) { brush = it }
        Image(img.asImageBitmap(), "Brush area",
            Modifier.fillMaxWidth().aspectRatio(img.width.toFloat() / img.height).pointerInput(mask, erase, brush) {
                detectDragGestures(onDragEnd = { m.maskVersion++ }) { change, _ ->
                    change.consume()
                    val s = mask.width.toFloat() / size.width
                    Background.brush(mask, change.position.x * s, change.position.y * s, brush * mask.width, erase)
                }
            })

        Text("Form upload (एक photo, 413×531 px, 300 DPI)")
        Choices(listOf(20, 50, 100), kb, { "$it KB" }) { kb = it }
        BigButton("Portal JPG save करें") {
            m.work {
                val data = withContext(Dispatchers.Default) {
                    JpegTools.fitToSize(kb * 1024) { scale, quality ->
                        val small = Bitmap.createScaledBitmap(img, (413 * scale).toInt(), (531 * scale).toInt(), true)
                        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, quality, it) }
                        JpegTools.withDpi(bytes.toByteArray(), 300)
                    }
                } ?: error("Size limit में नहीं आया")
                withContext(Dispatchers.IO) {
                    Output.save(ctx, "photo_${System.currentTimeMillis()}.jpg", "image/jpeg") { it.write(data) }
                }
                m.message = "Saved (${data.size / 1024} KB): Downloads/CafePrint"
            }
        }
    }
}
