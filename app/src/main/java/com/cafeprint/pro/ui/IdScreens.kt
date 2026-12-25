package com.cafeprint.pro.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cafeprint.pro.core.*
import com.cafeprint.pro.imaging.DocScanner
import com.cafeprint.pro.imaging.Enhancer
import com.cafeprint.pro.imaging.Preset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
private fun CleanControls(m: AppModel) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Choices(Preset.entries.toList(), m.preset, { it.label }) { m.preset = it }
    }
    Labeled("Contrast", m.contrast, 0f..1f) { m.contrast = it }
    Labeled("Brightness", m.brightness, -0.5f..0.5f) { m.brightness = it }
    Labeled("Shadow removal", m.shadow, 0f..1f) { m.shadow = it }
}

@Composable
private fun enhanced(m: AppModel, sources: List<Bitmap>): List<Bitmap> {
    val out by produceState(emptyList<Bitmap>(), sources, m.preset, m.contrast, m.brightness, m.shadow) {
        delay(150)   // wait for the slider to settle
        value = withContext(Dispatchers.Default) {
            sources.map { Enhancer.apply(it, m.preset, m.contrast, m.brightness, m.shadow) }
        }
    }
    return out
}

@Composable
fun IdPreviewScreen(m: AppModel) {
    var layout by remember { mutableStateOf(CardLayout.SIDE_BY_SIDE) }
    var margin by remember { mutableFloatStateOf(6f) }
    var sets by remember { mutableIntStateOf(1) }
    var gray by remember { mutableStateOf(false) }
    var guides by remember { mutableStateOf(false) }
    val images = enhanced(m, remember(m.cards) { m.cards.map { it.card } })
    Page("ID Card Preview (A4)") {
        if (images.isNotEmpty()) {
            val sheet = SheetLayout.idCards(layout, margin, sets, images.size > 1)
            Choices(listOf(false, true), gray, { if (it) "B&W" else "Color" }) { gray = it }
            SheetActions(m, "ID Card", sheet, images, gray, guides)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ m.swap() }) { Text("⇄ आगे/पीछे") }
            OutlinedButton({ guides = !guides }) { Text("Cut lines") }
        }
        m.cards.indices.forEach { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ m.cropIndex = i; m.screen = Screen.CROP }) { Text("Crop ${i + 1}") }
                OutlinedButton({ m.rotateCard(i) }) { Text("Rotate ${i + 1}") }
            }
        }
        Choices(CardLayout.entries.toList(), layout, { if (it == CardLayout.STACKED) "ऊपर-नीचे" else "अगल-बगल" }) { layout = it }
        Choices(listOf(1, 2), sets, { "$it set" }) { sets = it }
        Labeled("Top margin: ${margin.toInt()} mm", margin, 5f..10f) { margin = it }
        CleanControls(m)
        Text("Print dialog में scale 100% / Actual size रखें।")
    }
}

/** Drag the four corners. */
@Composable
fun CropScreen(m: AppModel) {
    val item = m.cards[m.cropIndex]
    val bmp = item.source
    var quad by remember(item) { mutableStateOf(item.quad.map { Offset(it.x, it.y) }) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var active by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("चारों कोने card के कोनों पर रखें")
        Canvas(
            Modifier.weight(1f).fillMaxWidth().padding(12.dp).pointerInput(item) {
                detectDragGestures(onDragStart = { p ->
                    size = this.size
                    val s = minOf(size.width.toFloat() / bmp.width, size.height.toFloat() / bmp.height)
                    val handles = quad + quad.indices.map { (quad[it] + quad[(it + 1) % 4]) / 2f }
                    active = handles.indices.minBy { (handles[it] * s - p).getDistance() }
                }) { change, drag ->
                    change.consume()
                    val s = minOf(size.width.toFloat() / bmp.width, size.height.toFloat() / bmp.height)
                    quad = quad.mapIndexed { i, o ->
                        // 0..3 move one corner; 4..7 move both corners of an edge.
                        val moves = if (active < 4) i == active else i == active - 4 || i == (active - 3) % 4
                        if (!moves) o else Offset(
                            (o.x + drag.x / s).coerceIn(0f, bmp.width.toFloat()),
                            (o.y + drag.y / s).coerceIn(0f, bmp.height.toFloat()))
                    }
                }
            }
        ) {
            val s = minOf(this.size.width / bmp.width, this.size.height / bmp.height)
            drawImage(bmp.asImageBitmap(), dstSize = IntSize((bmp.width * s).toInt(), (bmp.height * s).toInt()))
            quad.forEachIndexed { i, p ->
                drawLine(Color(0xFF00C853), p * s, quad[(i + 1) % 4] * s, 5f)
                drawCircle(Color(0xFFFF8F00), 28f, p * s)
                drawCircle(Color.White, 18f, (p + quad[(i + 1) % 4]) / 2f * s)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ m.rotateSource(-90f) }) { Text("⟲ Left") }
            OutlinedButton({ m.rotateSource(90f) }) { Text("⟳ Right") }
            OutlinedButton({ quad = DocScanner.fullQuad(bmp).map { Offset(it.x, it.y) } }) { Text("पूरी photo") }
        }
        BigButton("✓ Crop") { m.applyCrop(quad.map { android.graphics.PointF(it.x, it.y) }) }
    }
}

@Composable
fun PageScreen(m: AppModel) {
    var gray by remember { mutableStateOf(false) }
    val images = enhanced(m, remember(m.page) { listOfNotNull(m.page) })
    Page("A4 Preview") {
        images.firstOrNull()?.let { img ->
            Choices(listOf(false, true), gray, { if (it) "B&W" else "Color" }) { gray = it }
            SheetActions(m, "A4 Document", SheetLayout.fullPage(img.width, img.height), images, gray, false)
        }
        CleanControls(m)
        OcrSection(m, images)
    }
}
