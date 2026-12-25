package com.cafeprint.pro.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafeprint.pro.core.Sheet
import com.cafeprint.pro.data.JobHistory
import com.cafeprint.pro.export.Output
import com.cafeprint.pro.export.SheetRenderer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
fun BigButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = enabled) { Text(label, fontSize = 18.sp) }
}

@Composable
fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onPick(it) }, { Text(label(it)) }) }
    }
}

@Composable
fun Labeled(name: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(name)
        Slider(value, onChange, valueRange = range)
    }
}

/** Pinch to zoom, drag to pan. */
@Composable
fun ZoomImage(bitmap: Bitmap, modifier: Modifier = Modifier.fillMaxWidth().height(420.dp)) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.clipToBounds().background(Color.LightGray).pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                if (event.changes.size > 1 || zoom > 1f) {
                    zoom = (zoom * event.calculateZoom()).coerceIn(1f, 6f)
                    pan = if (zoom == 1f) Offset.Zero else pan + event.calculatePan()
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }) {
        Image(bitmap.asImageBitmap(), "Preview", Modifier.fillMaxSize().padding(8.dp).graphicsLayer {
            scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
        })
    }
}

/** The mandatory preview: print, PDF and share are only reachable from under it. */
@Composable
fun SheetActions(m: AppModel, job: String, sheet: Sheet, images: List<Bitmap>, gray: Boolean, guides: Boolean) {
    val ctx = LocalContext.current
    var copies by remember { mutableIntStateOf(1) }
    var amount by remember { mutableStateOf("") }
    val preview by produceState<Bitmap?>(null, sheet, images, gray, guides) {
        value = withContext(Dispatchers.Default) { SheetRenderer.bitmap(sheet, images, gray, guides, 0.4f) }
    }
    preview?.let { ZoomImage(it) }
    OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(6) }, label = { Text("Amount ₹ (receipt)") })
    Text("Copies print dialog में चुनें। History में: $copies")
    Row {
        TextButton({ if (copies > 1) copies-- }) { Text("−") }
        TextButton({ copies++ }) { Text("+") }
    }
    val name = "CafePrint_${System.currentTimeMillis()}"
    fun record() = JobHistory(ctx).add(job, copies, amount.toIntOrNull() ?: 0)

    BigButton("🖨 Print", preview != null) {
        m.work {
            val file = File(com.cafeprint.pro.imaging.Loader.cacheDir(ctx), "$name.pdf")
            withContext(Dispatchers.IO) { file.outputStream().use { SheetRenderer.pdf(it, sheet, images, gray, guides) } }
            Output.print(ctx, file, sheet.widthMm, sheet.heightMm, gray)
            record()
        }
    }
    fun export(mime: String, share: Boolean) = m.work {
        val uri = withContext(Dispatchers.IO) {
            val ext = if (mime == "application/pdf") "pdf" else "jpg"
            Output.save(ctx, "$name.$ext", mime) { out ->
                if (ext == "pdf") SheetRenderer.pdf(out, sheet, images, gray, guides)
                else out.write(com.cafeprint.pro.core.JpegTools.withDpi(
                    java.io.ByteArrayOutputStream().also {
                        SheetRenderer.bitmap(sheet, images, gray, guides).compress(Bitmap.CompressFormat.JPEG, 95, it)
                    }.toByteArray(), 300))
            }
        }
        record()
        if (share) Output.share(ctx, uri, mime) else m.message = "Saved: Downloads/CafePrint"
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ export("application/pdf", false) }) { Text("Save PDF") }
        OutlinedButton({ export("image/jpeg", false) }) { Text("Save JPG") }
        OutlinedButton({ export("application/pdf", true) }) { Text("Share") }
    }
}
