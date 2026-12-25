package com.cafeprint.pro.ui

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.cafeprint.pro.core.SheetLayout

/** The content is only shown; links are never opened automatically. */
@Composable
fun QrDialog(text: String, onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text("QR Code") },
        text = { SelectionContainer { Text(text.take(2000)) } },
        confirmButton = { TextButton(onClose) { Text("OK") } })
}

@Composable
fun CollageScreen(m: AppModel) {
    var gray by remember { mutableStateOf(false) }
    Page("Collage Preview (A4)") {
        if (m.collage.isNotEmpty()) {
            Choices(listOf(false, true), gray, { if (it) "B&W" else "Color" }) { gray = it }
            val sheet = SheetLayout.collage(m.collage.map { it.width to it.height })
            SheetActions(m, "Collage", sheet, m.collage, gray, false)
        }
    }
}
