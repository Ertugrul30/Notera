package com.inknote.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.NoteImage
import java.io.File
import kotlin.math.roundToInt

/**
 * Tuvaldeki fotoğrafları ([NoteImage]) gösteren ve seçili fotoğrafı ortak
 * [UniversalTransformOverlay] (8 tutamaç + 360° döndürme + 1:1 taşıma + Sil)
 * ile düzenleyen katman.
 */
@Composable
fun NoteImageOverlay(
    images: List<NoteImage>,
    layers: List<CanvasLayer>,
    transform: CanvasTransformState,
    selectedImageId: String?,
    isEraserActive: Boolean = false,
    onSelectImage: (String?) -> Unit,
    onMoveImage: (id: String, newCenterX: Float, newCenterY: Float) -> Unit,
    onResizeImage: (id: String, newWidth: Float, newHeight: Float) -> Unit,
    onEdgeResizeImage: (id: String, newCenterX: Float, newCenterY: Float, newWidth: Float, newHeight: Float) -> Unit,
    onRotateImage: (id: String, newRotationDegrees: Float) -> Unit,
    onDeleteImage: (String) -> Unit,
    onToggleLockImage: ((String) -> Unit)? = null,
    revealedLockedImageId: String? = null,
    onDismissRevealedLock: () -> Unit = {},
    liveLassoTransform: LassoLiveTransform? = null,
    lassoSelectedIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val layerMap = remember(layers) { layers.associateBy { it.id } }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Kilitsiz fotoğrafları çiz; kilitli fotoğraflar mürekkebin altında DrawingCanvas'ta çizilir,
        // burada yalnızca sağ üst köşede küçük "Kilidi Aç" rozeti gösterilir (fotoğrafın gövdesi çizime tamamen açıktır!)
        images.forEach { item ->
            val layer = layerMap[item.layerId]
            if (layer == null || layer.isVisible) {
                key(item.id) {
                    if (item.isLocked) {
                        // Kilit simgesi normalde gizlidir; yalnızca kullanıcı kilitli fotoğrafa basılı tuttuğunda görünür
                        if (onToggleLockImage != null && !isEraserActive && revealedLockedImageId == item.id) {
                            val topCenterScreen = transform.worldToScreen(Offset(item.centerX, item.top))
                            androidx.compose.material3.Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (topCenterScreen.x - 62f).roundToInt(),
                                            (topCenterScreen.y - 42f).roundToInt().coerceAtLeast(16)
                                        )
                                    }
                                    .pointerInput(item.id) {
                                        detectTapGestures(onTap = {
                                            onDismissRevealedLock()
                                            onToggleLockImage(item.id)
                                        })
                                    }
                            ) {
                                androidx.compose.foundation.layout.Row(
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Rounded.Lock,
                                        contentDescription = "Fotoğraf Kilidini Aç",
                                        tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    androidx.compose.material3.Text(
                                        text = "Kilidi Aç",
                                        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    } else {
                        NoteImageItemView(
                            item = item,
                            transform = transform,
                            layerOpacity = layer?.opacity ?: 1f,
                            isInteractive = !(layer?.isLocked ?: false) && !isEraserActive,
                            liveLasso = if (item.id in lassoSelectedIds) liveLassoTransform else null,
                            onSelect = { onSelectImage(item.id) }
                        )
                    }
                }
            }
        }

        // 2. Seçili (kilitsiz) fotoğraf için ortak 8 tutamaçlı + döndürmeli UniversalTransformOverlay
        val selected = if (isEraserActive) null else images.firstOrNull { it.id == selectedImageId && !it.isLocked }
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
                    onMoveImage(selected.id, selected.centerX + dxWorld, selected.centerY + dyWorld)
                },
                onCornerResize = { newW, newH, _ ->
                    onResizeImage(selected.id, newW, newH)
                },
                onEdgeResize = { newCx, newCy, newW, newH ->
                    onEdgeResizeImage(selected.id, newCx, newCy, newW, newH)
                },
                onRotate = { deg -> onRotateImage(selected.id, deg) },
                onDelete = { onDeleteImage(selected.id) }
            )
        }
    }
}

@Composable
private fun NoteImageItemView(
    item: NoteImage,
    transform: CanvasTransformState,
    layerOpacity: Float,
    isInteractive: Boolean,
    liveLasso: LassoLiveTransform? = null,
    onSelect: () -> Unit
) {
    val density = LocalDensity.current
    val bitmap = remember(item.filePath) {
        val f = File(item.filePath)
        if (f.exists()) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                var sample = 1
                while ((opts.outWidth / sample) > 1600 || (opts.outHeight / sample) > 1600) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    f.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )?.asImageBitmap()
            }.getOrNull()
        } else null
    } ?: return

    val w = item.width.coerceAtLeast(24f)
    val h = item.height.coerceAtLeast(24f)
    val effCx = if (liveLasso != null) {
        liveLasso.pivotX + (item.centerX - liveLasso.pivotX) * liveLasso.scaleX + liveLasso.dxWorld
    } else item.centerX
    val effCy = if (liveLasso != null) {
        liveLasso.pivotY + (item.centerY - liveLasso.pivotY) * liveLasso.scaleY + liveLasso.dyWorld
    } else item.centerY
    val screenCenter = transform.worldToScreen(Offset(effCx, effCy))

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
                rotationZ = item.rotationDegrees
            }
            .then(
                if (isInteractive) {
                    Modifier.pointerInput(item.id) {
                        detectTapGestures(onTap = { onSelect() })
                    }
                } else Modifier
            )
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
    }
}
