package com.inknote.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.inknote.app.model.StickerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Kullanıcının oluşturduğu adlandırılmış özel çıkartma koleksiyonu.
 */
data class StickerCollection(
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * "Son Kullanılanlar" sekmesi için kalıcı son çıkartma kaydı (yerleşik veya özel dosya).
 */
sealed class RecentStickerItem {
    abstract val stableKey: String

    data class BuiltIn(val type: StickerType) : RecentStickerItem() {
        override val stableKey: String = "builtin:${type.name}"
    }

    data class Custom(val filePath: String) : RecentStickerItem() {
        override val stableKey: String = "custom:$filePath"
    }
}

/**
 * Kullanıcının galeriden veya dosyalardan eklediği özel çıkartmaları (`filesDir/custom_stickers/`),
 * kullanıcı tanımlı koleksiyonları (`collections.json` + `col_<id>/`) ve "Son Kullanılanlar"
 * geçmişini kalıcı olarak yöneten yardımcı sınıf.
 *
 * Önceden kaydedilmiş düz `filesDir/custom_stickers/` PNG dosyalarıyla %100 geriye dönük uyumludur.
 */
object CustomStickerStorage {

    private const val DIR_NAME = "custom_stickers"
    private const val COLLECTIONS_META_FILE = "collections.json"
    private const val COLLECTION_DIR_PREFIX = "col_"
    private const val MAX_DIM = 512

    private const val PREFS_NAME = "notera_sticker_prefs"
    private const val KEY_RECENT_STICKERS = "recent_stickers_v1"
    private const val MAX_RECENT_ITEMS = 24

    private fun getDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun getCollectionDir(context: Context, collectionId: String): File =
        File(getDir(context), "$COLLECTION_DIR_PREFIX$collectionId").apply { mkdirs() }

    private fun getCollectionsMetaFile(context: Context): File =
        File(getDir(context), COLLECTIONS_META_FILE)

    private fun isImageFile(f: File): Boolean =
        f.isFile && (
            f.extension.equals("png", true) ||
                f.extension.equals("webp", true) ||
                f.extension.equals("jpg", true) ||
                f.extension.equals("jpeg", true)
            )

    // =========================================================================
    // Geriye Dönük Uyumlu Varsayılan "Özel" Çıkartmalar
    // =========================================================================

    suspend fun loadSavedStickers(context: Context): List<File> = withContext(Dispatchers.IO) {
        getDir(context)
            .listFiles { f -> isImageFile(f) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    suspend fun importCustomSticker(context: Context, uri: Uri): Result<File> =
        importStickerIntoDir(context, uri, getDir(context))

    suspend fun deleteCustomSticker(file: File) = withContext(Dispatchers.IO) {
        runCatching { file.delete() }
    }

    // =========================================================================
    // Adlandırılmış Özel Koleksiyonlar (+ Yeni Koleksiyon)
    // =========================================================================

    suspend fun loadCollections(context: Context): List<StickerCollection> = withContext(Dispatchers.IO) {
        val meta = getCollectionsMetaFile(context)
        if (!meta.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(meta.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val createdAt = obj.optLong("createdAt", 0L)
                    add(StickerCollection(id = id, name = name, createdAt = createdAt))
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun createCollection(context: Context, rawName: String): Result<StickerCollection> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = rawName.trim()
                require(trimmed.isNotEmpty()) { "Koleksiyon adı boş olamaz." }
                val existing = loadCollections(context).toMutableList()
                val collection = StickerCollection(
                    id = UUID.randomUUID().toString().replace("-", "").take(12),
                    name = trimmed.take(32),
                    createdAt = System.currentTimeMillis()
                )
                getCollectionDir(context, collection.id)
                existing.add(collection)
                saveCollectionsMeta(context, existing)
                collection
            }
        }

    suspend fun renameCollection(
        context: Context,
        collectionId: String,
        rawNewName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawNewName.trim()
            require(trimmed.isNotEmpty()) { "Koleksiyon adı boş olamaz." }
            val updated = loadCollections(context).map { col ->
                if (col.id == collectionId) col.copy(name = trimmed.take(32)) else col
            }
            saveCollectionsMeta(context, updated)
        }
    }

    suspend fun deleteCollection(context: Context, collectionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val remaining = loadCollections(context).filterNot { it.id == collectionId }
                saveCollectionsMeta(context, remaining)
                val dir = File(getDir(context), "$COLLECTION_DIR_PREFIX$collectionId")
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }
        }

    suspend fun loadCollectionStickers(context: Context, collectionId: String): List<File> =
        withContext(Dispatchers.IO) {
            val dir = File(getDir(context), "$COLLECTION_DIR_PREFIX$collectionId")
            if (!dir.exists()) return@withContext emptyList()
            dir.listFiles { f -> isImageFile(f) }
                ?.sortedByDescending { it.lastModified() }
                ?: emptyList()
        }

    suspend fun importStickerToCollection(
        context: Context,
        collectionId: String,
        uri: Uri
    ): Result<File> = importStickerIntoDir(context, uri, getCollectionDir(context, collectionId))

    private fun saveCollectionsMeta(context: Context, collections: List<StickerCollection>) {
        val arr = JSONArray()
        collections.forEach { col ->
            arr.put(
                JSONObject().apply {
                    put("id", col.id)
                    put("name", col.name)
                    put("createdAt", col.createdAt)
                }
            )
        }
        getCollectionsMetaFile(context).writeText(arr.toString())
    }

    // =========================================================================
    // Son Kullanılan Çıkartmalar (Kalıcı Geçmiş)
    // =========================================================================

    fun loadRecentStickers(context: Context): List<RecentStickerItem> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECENT_STICKERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    when (obj.optString("kind")) {
                        "builtin" -> {
                            val typeName = obj.optString("value")
                            val type = runCatching { StickerType.valueOf(typeName) }.getOrNull()
                            if (type != null) add(RecentStickerItem.BuiltIn(type))
                        }
                        "custom" -> {
                            val path = obj.optString("value")
                            if (path.isNotBlank() && File(path).exists()) {
                                add(RecentStickerItem.Custom(path))
                            }
                        }
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    fun recordRecentBuiltIn(context: Context, type: StickerType) {
        recordRecentItem(context, RecentStickerItem.BuiltIn(type))
    }

    fun recordRecentCustom(context: Context, filePath: String) {
        if (filePath.isBlank()) return
        recordRecentItem(context, RecentStickerItem.Custom(filePath))
    }

    private fun recordRecentItem(context: Context, item: RecentStickerItem) {
        val current = loadRecentStickers(context)
            .filterNot { it.stableKey == item.stableKey }
        val updated = (listOf(item) + current).take(MAX_RECENT_ITEMS)
        val arr = JSONArray()
        updated.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    when (entry) {
                        is RecentStickerItem.BuiltIn -> {
                            put("kind", "builtin")
                            put("value", entry.type.name)
                        }
                        is RecentStickerItem.Custom -> {
                            put("kind", "custom")
                            put("value", entry.filePath)
                        }
                    }
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENT_STICKERS, arr.toString())
            .apply()
    }

    // =========================================================================
    // Ortak Görsel İçe Aktarma & Çözümleme
    // =========================================================================

    private suspend fun importStickerIntoDir(
        context: Context,
        uri: Uri,
        targetDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val rawBitmap = decodeBitmap(appContext, uri)
                ?: error("Çıkartma görseli okunamadı.")

            val maxSide = max(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            val scaled = if (maxSide > MAX_DIM) {
                val ratio = MAX_DIM.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            targetDir.mkdirs()
            val outFile = File(targetDir, "sticker_${UUID.randomUUID()}.png")
            try {
                FileOutputStream(outFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            } finally {
                scaled.recycle()
            }
            outFile
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()?.let { return it }
        }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
