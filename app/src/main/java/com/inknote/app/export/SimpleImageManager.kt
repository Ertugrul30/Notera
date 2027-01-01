package com.inknote.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Başarıyla yerel klasöre kaydedilen görselin kesin dosya yolu ve piksel boyutları.
 */
data class SavedNoteImage(
    val filePath: String,
    val pixelWidth: Int,
    val pixelHeight: Int
)

/**
 * Galeriden (`PickVisualMedia`) seçilen [Uri] görsellerini tek geçişte güvenli şekilde
 * okuyup en uzun kenarı maksimum `2048px` olacak biçimde ölçekleyen ve uygulamanın kendi
 * `filesDir/note_images/` klasörüne PNG olarak kaydeden yönetici.
 */
object SimpleImageManager {

    private const val TAG = "SimpleImageManager"
    private const val IMAGES_SUBDIR = "note_images"
    private const val MAX_EDGE_PX = 2048

    suspend fun savePickedImage(context: Context, uri: Uri): Result<SavedNoteImage> =
        withContext(Dispatchers.IO) {
            com.inknote.app.util.runCatchingLogged(TAG, "savePickedImage($uri)") {
                val appContext = context.applicationContext

                // 1. Tek seferde InputStream üzerinden BitmapFactory.decodeStream ile oku
                var decoded: Bitmap? = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }

                // 2. HEIC/HEIF veya özel galeri sağlayıcıları için Android 9+ ImageDecoder yedeği
                if (decoded == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                    decoded = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = false
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }

                val rawBitmap = decoded ?: error("Seçilen fotoğraf açılamadı.")

                // 3. OOM önlemek için en uzun kenarı max 2048px olacak şekilde orantılı küçült
                val longestEdge = max(rawBitmap.width, rawBitmap.height)
                val finalBitmap = if (longestEdge > MAX_EDGE_PX) {
                    val scale = MAX_EDGE_PX.toFloat() / longestEdge.toFloat()
                    val targetW = (rawBitmap.width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (rawBitmap.height * scale).roundToInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
                        if (it !== rawBitmap) rawBitmap.recycle()
                    }
                } else {
                    rawBitmap
                }

                try {
                    val dir = File(appContext.filesDir, IMAGES_SUBDIR).apply { mkdirs() }
                    val outFile = File(dir, "${UUID.randomUUID()}.png")
                    FileOutputStream(outFile).use { out ->
                        finalBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    SavedNoteImage(
                        filePath = outFile.absolutePath,
                        pixelWidth = finalBitmap.width,
                        pixelHeight = finalBitmap.height
                    )
                } finally {
                    finalBitmap.recycle()
                }
            }
        }

    fun deleteFileQuietly(filePath: String) {
        runCatching { File(filePath).delete() }
    }
}
