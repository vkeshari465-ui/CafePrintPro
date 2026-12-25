package com.cafeprint.pro.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.PersistableBundle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cafeprint.pro.imaging.Corner
import com.cafeprint.pro.imaging.Marks

/** Sign with a finger; returns a transparent bitmap. */
@Composable
fun SignaturePad(onDone: (Bitmap?) -> Unit) {
    var strokes by remember { mutableStateOf(listOf<List<Offset>>()) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    Canvas(Modifier.fillMaxWidth().height(150.dp).background(Color.White).border(1.dp, Color.Gray)
        .pointerInput(Unit) {
            detectDragGestures(onDragStart = { size = this.size; strokes = strokes + listOf(listOf(it)) }) { change, _ ->
                change.consume()
                strokes = strokes.dropLast(1) + listOf(strokes.last() + change.position)
            }
        }) {
        strokes.forEach { s -> s.zipWithNext().forEach { (a, b) -> drawLine(Color.Black, a, b, 6f) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({
            if (strokes.isEmpty()) return@OutlinedButton
            val bmp = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 6f; strokeCap = Paint.Cap.ROUND }
            val canvas = Canvas(bmp)
            strokes.forEach { s -> s.zipWithNext().forEach { (a, b) -> canvas.drawLine(a.x, a.y, b.x, b.y, paint) } }
            onDone(bmp)
        }) { Text("Sign लगाएँ") }
        TextButton({ strokes = emptyList(); onDone(null) }) { Text("Sign हटाएँ") }
    }
}

@Composable
fun MarkControls(
    watermark: String, onWatermark: (String) -> Unit, note: String, onNote: (String) -> Unit,
    corner: Corner, onCorner: (Corner) -> Unit, onSignature: (Bitmap?) -> Unit
) {
    OutlinedTextField(watermark, onWatermark, label = { Text("Watermark (जैसे: केवल KYC के लिए)") })
    OutlinedTextField(note, onNote, label = { Text("Note (नीचे छपेगा)") })
    Text("Signature (सिर्फ़ sign करने वाले व्यक्ति का अपना)")
    SignaturePad(onSignature)
    Choices(Corner.entries.toList(), corner, { it.name }, onCorner)
}

@Composable
fun OcrSection(m: AppModel, pages: List<Bitmap>) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    BigButton("🔤 Text निकालें (OCR)", pages.isNotEmpty()) {
        m.work {
            text = pages.map { Marks.text(it) }.joinToString("\n\n")
            if (text.isBlank()) m.message = "Text नहीं मिला"
        }
    }
    if (text.isNotBlank()) {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Text (edit कर सकते हैं)") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                val clip = ClipData.newPlainText("OCR", text)
                // Hide customer text from the clipboard preview.
                clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
            }) { Text("Copy") }
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType(ClipDescription.MIMETYPE_TEXT_PLAIN).putExtra(Intent.EXTRA_TEXT, text)
                ctx.startActivity(Intent.createChooser(send, "Share text"))
            }) { Text("Share") }
        }
    }
}
