package com.cafeprint.pro.imaging

import android.graphics.Bitmap
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object QrReader {
    suspend fun read(picture: Bitmap): List<String> = suspendCancellableCoroutine { cont ->
        val scanner = BarcodeScanning.getClient()
        scanner.process(InputImage.fromBitmap(picture, 0))
            .addOnSuccessListener { codes -> cont.resume(codes.mapNotNull { it.rawValue }); scanner.close() }
            .addOnFailureListener { cont.resumeWithException(it); scanner.close() }
    }
}
