package com.cafeprint.pro.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.IntentCompat
import org.opencv.android.OpenCVLoader

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Customer documents are hidden from screenshots and the recent-apps list.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!OpenCVLoader.initLocal()) Toast.makeText(this, "OpenCV load failed", Toast.LENGTH_LONG).show()
        if (savedInstanceState == null) handleShare(intent)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0D47A1))) { App(model) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent) {
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        if (uris.isNotEmpty()) model.receive(uris)
    }
}

@Composable
fun App(m: AppModel) {
    BackHandler(m.screen != Screen.HOME) {
        m.screen = when (m.screen) {
            Screen.CROP -> Screen.ID
            Screen.INCOMING, Screen.HISTORY -> Screen.HOME
            else -> if (m.files.isEmpty()) Screen.HOME else Screen.INCOMING
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            when (m.screen) {
                Screen.HOME -> HomeScreen(m)
                Screen.INCOMING -> IncomingScreen(m)
                Screen.ID -> IdPreviewScreen(m)
                Screen.CROP -> CropScreen(m)
                Screen.PHOTO -> PhotoScreen(m)
                Screen.PAGE -> PageScreen(m)
                Screen.PDF -> PdfScreen(m)
                Screen.HISTORY -> HistoryScreen(m)
                Screen.COLLAGE -> CollageScreen(m)
            }
            if (m.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
    m.qr?.let { QrDialog(it) { m.qr = null } }
    m.message?.let { text ->
        AlertDialog(onDismissRequest = { m.message = null }, text = { Text(text) },
            confirmButton = { TextButton({ m.message = null }) { Text("OK") } })
    }
    if (m.lockedPdf != null && !m.busy) {
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { m.lockedPdf = null },
            title = { Text("PDF password") },
            text = {
                if (Build.VERSION.SDK_INT >= 35) {
                    OutlinedTextField(password, { password = it }, visualTransformation = PasswordVisualTransformation())
                } else Text("Password वाली PDF के लिए Android 15 या नया चाहिए।")
            },
            confirmButton = {
                TextButton({ if (Build.VERSION.SDK_INT >= 35) m.unlock(password) else m.lockedPdf = null }) { Text("OK") }
            })
    }
}
