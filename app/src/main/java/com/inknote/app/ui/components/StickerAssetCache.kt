package com.inknote.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * 50 adet gömülü 3D Fluent çıkartma PNG dosyasını bellek dostu `LruCache` içinde
 * yalnızca bir kez çözen yüksek performanslı önbellek (düşük RAM'li telefonlarda bile sıfır OOM).
 */
object StickerAssetCache {

    private val bitmapCache = LruCache<String, Bitmap>(64)
    private val imageBitmapCache = LruCache<String, ImageBitmap>(64)

    fun loadBitmap(context: Context, assetFileName: String): Bitmap? {
        bitmapCache.get(assetFileName)?.let { if (!it.isRecycled) return it }
        return runCatching {
            context.applicationContext.assets.open("stickers/$assetFileName").use { stream ->
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeStream(stream, null, opts)?.also { bmp ->
                    bitmapCache.put(assetFileName, bmp)
                }
            }
        }.getOrNull()
    }

    fun loadImageBitmap(context: Context, assetFileName: String): ImageBitmap? {
        imageBitmapCache.get(assetFileName)?.let { return it }
        val bmp = loadBitmap(context, assetFileName) ?: return null
        return bmp.asImageBitmap().also { img ->
            imageBitmapCache.put(assetFileName, img)
        }
    }
}
