package com.cafeprint.pro.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.cafeprint.pro.data.JobHistory

@Composable
fun HomeScreen(m: AppModel) {
    var next by remember { mutableStateOf<() -> Unit>({}) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) {
        if (it.isNotEmpty()) m.receive(it, next)
    }
    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) m.receive(it, next)
    }
    fun pickImages(then: () -> Unit) {
        m.reset(); next = then
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    fun pickFiles(then: () -> Unit) {
        m.reset(); next = then
        documents.launch(arrayOf("application/pdf", "image/*"))
    }
    Page("CafePrint Pro") {
        BigButton("🪪 ID Card (आगे + पीछे) — Auto Scan") { pickImages(m::scanId) }
        BigButton("📄 ID Card PDF से") { pickFiles(m::scanId) }
        BigButton("🧑 Passport Photo / पासपोर्ट फोटो") { pickImages(m::openPhoto) }
        BigButton("📃 Document → A4 (साफ़ करें)") { pickFiles(m::openPage) }
        BigButton("🗂 PDF Tools") { pickFiles(m::openPdfTools) }
        BigButton("🧾 History / रसीद") { m.screen = Screen.HISTORY }
        Text("🔒 Offline: customer की files phone से बाहर नहीं जातीं।")
    }
}

/** Shown for files shared from WhatsApp or a file manager. */
@Composable
fun IncomingScreen(m: AppModel) {
    Page("Files आ गईं (${m.files.size})") {
        BigButton("🪪 ID Card — Auto Scan", enabled = !m.busy) { m.scanId() }
        BigButton("🧑 Passport Photo", enabled = !m.busy) { m.openPhoto() }
        BigButton("📃 A4 Document", enabled = !m.busy) { m.openPage() }
        BigButton("🗂 PDF Tools", enabled = !m.busy) { m.openPdfTools() }
        TextButton({ m.reset() }) { Text("Clear / नया customer") }
    }
}

@Composable
fun HistoryScreen(m: AppModel) {
    val history = JobHistory(LocalContext.current)
    var jobs by remember { mutableStateOf(history.all()) }
    Page("History (${jobs.size})") {
        TextButton({ history.clear(); jobs = emptyList() }) { Text("सब मिटाएँ") }
        jobs.forEach { Text(it); HorizontalDivider() }
    }
}
