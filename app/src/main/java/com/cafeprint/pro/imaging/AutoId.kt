package com.cafeprint.pro.imaging

import android.graphics.Bitmap
import com.cafeprint.pro.core.SideDetector
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class ScannedCard(val source: Bitmap, val quad: Quad, val card: Bitmap, val found: Boolean)

/** Pictures in, ordered front/back cards out. No manual selection. */
object AutoId {
    suspend fun scan(pictures: List<Bitmap>): List<ScannedCard> {
        val cards = mutableListOf<ScannedCard>()
        for (picture in pictures) {
            if (cards.size >= 2) break
            // One picture may hold both sides (flatbed scan or e-document page).
            val quads = DocScanner.detect(picture, if (pictures.size == 1) 2 else 1)
            if (quads.isEmpty()) {
                val q = DocScanner.fullQuad(picture)
                cards += ScannedCard(picture, q, DocScanner.warp(picture, q, true), false)
            } else quads.forEach { cards += ScannedCard(picture, it, DocScanner.warp(picture, it, true), true) }
        }
        val two = cards.take(2)
        if (two.size == 2 && SideDetector.shouldSwap(read(two[0].card), read(two[1].card))) return two.reversed()
        return two
    }

    private suspend fun read(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(it.text); recognizer.close() }
            .addOnFailureListener { cont.resume(""); recognizer.close() }
    }
}
