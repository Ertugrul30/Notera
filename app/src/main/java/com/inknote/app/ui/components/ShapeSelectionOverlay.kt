package com.inknote.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.NoteShape

/**
 * Seçili bir [NoteShape] öğesini ortak [UniversalTransformOverlay] (8 tutamaç +
 * 360° döndürme + 1:1 taşıma + Sil) ile düzenleyen ince sarmalayıcı katman.
 */
@Composable
fun ShapeSelectionOverlay(
    shape: NoteShape,
    transform: CanvasTransformState,
    onMoveDelta: (dxWorld: Float, dyWorld: Float) -> Unit,
    onResizeBounds: (centerX: Float, centerY: Float, newWidth: Float, newHeight: Float) -> Unit,
    onRotate: (newRotationDegrees: Float) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    UniversalTransformOverlay(
        itemId = shape.id,
        centerX = shape.centerX,
        centerY = shape.centerY,
        width = shape.width.coerceAtLeast(60f),
        height = shape.height.coerceAtLeast(60f),
        rotationDegrees = shape.rotationDegrees,
        transform = transform,
        minSize = 60f,
        onMoveDelta = onMoveDelta,
        onCornerResize = { newW, newH, _ ->
            onResizeBounds(shape.centerX, shape.centerY, newW, newH)
        },
        onEdgeResize = { newCx, newCy, newW, newH ->
            onResizeBounds(newCx, newCy, newW, newH)
        },
        onRotate = onRotate,
        onDelete = onDelete,
        modifier = modifier
    )
}
