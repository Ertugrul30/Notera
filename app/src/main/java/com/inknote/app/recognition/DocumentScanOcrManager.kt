package com.inknote.app.recognition

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.inknote.app.util.runCatchingLogged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Google ML Kit **Belge Tarayıcı (Document Scanner)** ve **Görsel/PDF Metin Tanıma (OCR)** yöneticisi.
 * Play Services dinamik modülünü kullandığı için APK boyutunu neredeyse hiç büyütmez.
 */
object DocumentScanOcrManager {

    private const val TAG = "DocumentScanOcr"

    fun createDocumentScanner(pageLimit: Int = 5): GmsDocumentScanner {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(pageLimit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        return GmsDocumentScanning.getClient(options)
    }

    suspend fun recognizeTextFromFile(context: Context, imagePath: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatchingLogged(TAG, "Görsel OCR metin tanıma ($imagePath)") {
                val file = File(imagePath)
                require(file.exists()) { "Görsel dosyası bulunamadı." }
                val inputImage = InputImage.fromFilePath(context, Uri.fromFile(file))
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                try {
                    val result = recognizer.process(inputImage).await()
                    result.text.trim()
                } finally {
                    recognizer.close()
                }
            }
        }
}
