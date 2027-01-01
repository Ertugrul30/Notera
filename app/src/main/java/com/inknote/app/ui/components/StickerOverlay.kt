package com.inknote.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.NoteSticker
import java.io.File
import kotlin.math.roundToInt

/**
 * Tuvale eklenen vektörel ve özel çıkartmaları ([NoteSticker]) çizen, seçili çıkartmayı
 * ortak [UniversalTransformOverlay] ve hemen üzerindeki hızlı eylem kapsülü (`Çoğalt` / `Sil`)
 * ile yöneten katman. Tüm ekleme ve silme işlemleri Geri Al / Yinele destekler.
 */
@Composable
fun StickerOverlay(
    stickers: List<NoteSticker>,
    layers: List<CanvasLayer>,
    transform: CanvasTransformState,
    selectedStickerId: String?,
    isEraserActive: Boolean = false,
    onSelectSticker: (String?) -> Unit,
    onMoveSticker: (String, Float, Float) -> Unit,
    onResizeSticker: (String, Float, Float) -> Unit,
    onEdgeResizeSticker: (String, Float, Float, Float, Float) -> Unit,
    onRotateSticker: (String, Float) -> Unit,
    onDeleteSticker: (String) -> Unit,
    onDuplicateSticker: ((String) -> Unit)? = null,
    liveLassoTransform: LassoLiveTransform? = null,
    lassoSelectedIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val layerMap = remember(layers) { layers.associateBy { it.id } }

    Box(modifier = modifier.fillMaxSize()) {
        stickers.forEach { sticker ->
            val layer = layerMap[sticker.layerId]
            if (layer == null || layer.isVisible) {
                key(sticker.id) {
                    StickerItemView(
                        sticker = sticker,
                        transform = transform,
                        layerOpacity = layer?.opacity ?: 1f,
                        isInteractive = !(layer?.isLocked ?: false) && !isEraserActive,
                        liveLasso = if (sticker.id in lassoSelectedIds) liveLassoTransform else null,
                        onSelect = { onSelectSticker(sticker.id) }
                    )
                }
            }
        }

        val selected = if (isEraserActive) null else stickers.firstOrNull { it.id == selectedStickerId }
        val selectedLayer = selected?.let { layerMap[it.layerId] }
        if (selected != null && (selectedLayer == null || (selectedLayer.isVisible && !selectedLayer.isLocked))) {
            UniversalTransformOverlay(
                itemId = selected.id,
                centerX = selected.centerX,
                centerY = selected.centerY,
                width = selected.width,
                height = selected.height,
                rotationDegrees = selected.rotationDegrees,
                transform = transform,
                minSize = 60f,
                onMoveDelta = { dxWorld, dyWorld ->
                    onMoveSticker(selected.id, selected.centerX + dxWorld, selected.centerY + dyWorld)
                },
                onCornerResize = { newW, newH, _ ->
                    onResizeSticker(selected.id, newW, newH)
                },
                onEdgeResize = { newCx, newCy, newW, newH ->
                    onEdgeResizeSticker(selected.id, newCx, newCy, newW, newH)
                },
                onRotate = { deg -> onRotateSticker(selected.id, deg) },
                onDelete = { onDeleteSticker(selected.id) }
            )

            // Seçili çıkartmanın hemen ALTINDA çakışmasız, sade Hızlı Çoğalt Kapsülü
            // (Üstteki Döndür ve Sil tutamaçlarıyla asla üst üste binmez!)
            if (onDuplicateSticker != null) {
                val density = LocalDensity.current
                val screenCenter = transform.worldToScreen(Offset(selected.centerX, selected.centerY))
                val halfH = (selected.height * transform.scale * 0.5f).coerceAtLeast(24f)
                val gapPx = with(density) { 24.dp.toPx() }
                val pillHalfW = with(density) { 52.dp.toPx() }
                val pillTopPx = screenCenter.y + halfH + gapPx
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 5.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (screenCenter.x - pillHalfW).roundToInt().coerceAtLeast(12),
                            y = pillTopPx.roundToInt()
                        )
                    }
                ) {
                    TextButton(
                        onClick = { onDuplicateSticker(selected.id) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Çoğalt",
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Çoğalt",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerItemView(
    sticker: NoteSticker,
    transform: CanvasTransformState,
    layerOpacity: Float,
    isInteractive: Boolean,
    liveLasso: LassoLiveTransform? = null,
    onSelect: () -> Unit
) {
    val density = LocalDensity.current
    val w = sticker.width.coerceAtLeast(24f)
    val h = sticker.height.coerceAtLeast(24f)
    val effCx = if (liveLasso != null) {
        liveLasso.pivotX + (sticker.centerX - liveLasso.pivotX) * liveLasso.scaleX + liveLasso.dxWorld
    } else sticker.centerX
    val effCy = if (liveLasso != null) {
        liveLasso.pivotY + (sticker.centerY - liveLasso.pivotY) * liveLasso.scaleY + liveLasso.dyWorld
    } else sticker.centerY
    val screenCenter = transform.worldToScreen(Offset(effCx, effCy))

    val customBitmap = remember(sticker.customImagePath) {
        sticker.customImagePath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                    var sample = 1
                    while ((opts.outWidth / sample) > 768 || (opts.outHeight / sample) > 768) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(
                        f.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )?.asImageBitmap()
                }.getOrNull()
            } else null
        }
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (screenCenter.x - w * 0.5f).roundToInt(),
                    (screenCenter.y - h * 0.5f).roundToInt()
                )
            }
            .size(
                width = with(density) { w.toDp() },
                height = with(density) { h.toDp() }
            )
            .alpha(layerOpacity)
            .graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                scaleX = transform.scale * (liveLasso?.scaleX ?: 1f)
                scaleY = transform.scale * (liveLasso?.scaleY ?: 1f)
                rotationZ = sticker.rotationDegrees
            }
            .then(
                if (isInteractive) {
                    Modifier.pointerInput(sticker.id) {
                        detectTapGestures(onTap = { onSelect() })
                    }
                } else Modifier
            )
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = "Özel Çıkartma",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val assetImg = remember(sticker.type.assetFile) {
                StickerAssetCache.loadImageBitmap(ctx, sticker.type.assetFile)
            }
            if (assetImg != null) {
                Image(
                    bitmap = assetImg,
                    contentDescription = sticker.type.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
