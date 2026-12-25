package com.cafeprint.pro.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cafeprint.pro.core.*
import com.cafeprint.pro.imaging.*
import kotlinx.coroutines.*
import java.io.File

enum class Screen { HOME, INCOMING, ID, CROP, PHOTO, PAGE, PDF, HISTORY, COLLAGE }

data class PdfPageItem(val bitmap: Bitmap, val selected: Boolean = true)

class AppModel(app: Application) : AndroidViewModel(app) {
    var screen by mutableStateOf(Screen.HOME)
    var busy by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var files by mutableStateOf(listOf<File>())
    var lockedPdf by mutableStateOf<File?>(null)
    private var afterPassword: ((String) -> Unit)? = null

    var cards by mutableStateOf(listOf<ScannedCard>())
    var cropIndex by mutableIntStateOf(0)
    var preset by mutableStateOf(Preset.AUTO_CLEAN)
    var contrast by mutableFloatStateOf(0.55f)
    var brightness by mutableFloatStateOf(0f)
    var shadow by mutableFloatStateOf(0.6f)

    var photo by mutableStateOf<Bitmap?>(null)
    var mask: Bitmap? = null
    var maskVersion by mutableIntStateOf(0)
    var page by mutableStateOf<Bitmap?>(null)
    var pdfPages by mutableStateOf(listOf<PdfPageItem>())
    var collage by mutableStateOf(listOf<Bitmap>())
    var qr by mutableStateOf<String?>(null)

    init { Loader.clear(app) }   // nothing from the last customer survives a restart

    fun work(block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: OutOfMemoryError) { message = "Phone memory कम है। कम files चुनें।" }
            catch (e: Exception) { message = "काम नहीं हुआ: ${e.message}" }
            finally { busy = false }
        }
    }

    fun receive(uris: List<Uri>, then: (() -> Unit)? = null) = work {
        val added = withContext(Dispatchers.IO) { uris.map { Loader.importToCache(getApplication(), it) } }
        files = if (screen == Screen.INCOMING) files + added else added
        screen = Screen.INCOMING
        if (then != null) viewModelScope.launch { yield(); then() }
    }

    /** New customer: forget files and images. */
    fun reset() {
        Loader.clear(getApplication())
        files = emptyList(); cards = emptyList(); photo = null; mask = null; page = null; pdfPages = emptyList(); collage = emptyList(); qr = null
        screen = Screen.HOME
    }

    private suspend fun pictures(password: String? = null): List<Bitmap> = withContext(Dispatchers.Default) {
        files.flatMap { f ->
            if (f.extension == "pdf") {
                try { Loader.pdfPages(f, password) }
                catch (e: SecurityException) { lockedPdf = f; emptyList() }
            } else listOf(Loader.image(f))
        }
    }

    private fun withPictures(password: String? = null, use: suspend (List<Bitmap>) -> Unit): Unit = work {
        lockedPdf = null
        val list = pictures(password)
        if (lockedPdf != null) afterPassword = { withPictures(it, use) }
        else if (list.isNotEmpty()) use(list)
    }

    fun unlock(password: String) { afterPassword?.invoke(password) }

    fun scanId() = withPictures { list ->
        cards = withContext(Dispatchers.Default) { AutoId.scan(list) }
        if (cards.any { !it.found }) message = "किनारे नहीं मिले — Crop जाँच लें।"
        screen = Screen.ID
    }

    fun swap() { cards = cards.reversed() }

    fun rotateCard(i: Int) {
        cards = cards.mapIndexed { n, c -> if (n == i) c.copy(card = Loader.rotate(c.card, 180f)) else c }
    }

    fun rotateSource(degrees: Float) = work {
        val old = cards[cropIndex]
        val turned = withContext(Dispatchers.Default) { Loader.rotate(old.source, degrees) }
        val next = old.copy(source = turned, quad = DocScanner.fullQuad(turned))
        cards = cards.mapIndexed { n, c -> if (n == cropIndex) next else c }
    }

    fun openQr() = withPictures { list ->
        val found = list.flatMap { QrReader.read(it) }.distinct()
        if (found.isEmpty()) message = "QR code नहीं मिला" else qr = found.joinToString("\n\n")
    }

    fun openCollage() = withPictures { list ->
        collage = list.take(8)
        screen = Screen.COLLAGE
    }

    fun applyCrop(quad: Quad) = work {
        val old = cards[cropIndex]
        val warped = withContext(Dispatchers.Default) { DocScanner.warp(old.source, quad, true) }
        cards = cards.mapIndexed { n, c -> if (n == cropIndex) old.copy(quad = quad, card = warped, found = true) else c }
        screen = Screen.ID
    }

    fun openPhoto() = withPictures { list ->
        val cropped = withContext(Dispatchers.Default) { Background.cropPassport(list.first()) }
        photo = cropped
        mask = Background.mask(cropped)
        maskVersion++
        screen = Screen.PHOTO
    }

    fun openPage() = withPictures { list ->
        page = withContext(Dispatchers.Default) {
            val first = list.first()
            val quad = DocScanner.detect(first, 1).firstOrNull()
            DocScanner.deskew(if (quad != null) DocScanner.warp(first, quad, false) else first)
        }
        screen = Screen.PAGE
    }

    fun openPdfTools() = withPictures { list ->
        pdfPages = list.map { PdfPageItem(it) }
        screen = Screen.PDF
    }
}
