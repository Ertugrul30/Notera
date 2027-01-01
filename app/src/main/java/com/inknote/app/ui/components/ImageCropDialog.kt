package com.inknote.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

private enum class CropDragHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    LEFT, RIGHT, TOP, BOTTOM, MOVE
}

private enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Serbest", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

/**
 * Notera v1.1.0 Doğrudan Dokunmatik Fotoğraf Kırpma Stüdyosu:
 * - Parmak veya kalemle doğrudan fotoğraf üzerinde sürüklenen 4 köşe + 4 kenar tutamağı
 * - Kırpma penceresini içinden sürükleyerek taşıma
 * - Üçte bir kuralı (3x3) kılavuz ızgarası
 * - Hazır oranlar (`Serbest`, `1:1`, `4:3`, `16:9`) ve 90° döndürme
 */
@Composable
fun ImageCropDialog(
    imagePath: String,
    onConfirmCrop: (leftFrac: Float, topFrac: Float, rightFrac: Float, bottomFrac: Float, rotationDegrees: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var selectedAspect by remember { mutableStateOf(CropAspectPreset.FREE) }

    val baseBitmap = remember(imagePath) { decodeSafePreviewBitmap(imagePath, maxDim = 1400) }
    val displayBitmap = remember(baseBitmap, rotationDegrees) {
        if (baseBitmap == null || baseBitmap.isRecycled) null
        else if (rotationDegrees % 360 == 0) baseBitmap
        else runCatching {
            val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(baseBitmap, 0, 0, baseBitmap.width, baseBitmap.height, m, true)
        }.getOrNull() ?: baseBitmap
    }

    DisposableEffect(baseBitmap) {
        onDispose {
            if (baseBitmap != null && !baseBitmap.isRecycled) {
                baseBitmap.recycle()
            }
        }
    }

    var leftFrac by remember { mutableFloatStateOf(0.06f) }
    var topFrac by remember { mutableFloatStateOf(0.06f) }
    var rightFrac by remember { mutableFloatStateOf(0.94f) }
    var bottomFrac by remember { mutableFloatStateOf(0.94f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf<CropDragHandle?>(null) }

    val imgAspect = remember(displayBitmap) {
        if (displayBitmap != null && displayBitmap.height > 0) {
            (displayBitmap.width.toFloat() / displayBitmap.height.toFloat()).coerceIn(0.45f, 2.2f)
        } else 1.33f
    }

    fun applyAspectPreset(preset: CropAspectPreset) {
        selectedAspect = preset
        val targetRatio = preset.ratio ?: return
        // Normalized crop box ratio = (wFrac * imgAspect) / hFrac == targetRatio
        val cx = (leftFrac + rightFrac) * 0.5f
        val cy = (topFrac + bottomFrac) * 0.5f
        var wFrac = (rightFrac - leftFrac).coerceAtLeast(0.2f)
        var hFrac = (wFrac * imgAspect) / targetRatio
        if (hFrac > 0.94f) {
            hFrac = 0.94f
            wFrac = (hFrac * targetRatio) / imgAspect
        }
        if (wFrac > 0.94f) {
            wFrac = 0.94f
            hFrac = (wFrac * imgAspect) / targetRatio
        }
        val halfW = (wFrac * 0.5f).coerceAtMost(0.49f)
        val halfH = (hFrac * 0.5f).coerceAtMost(0.49f)
        val clampedCx = cx.coerceIn(halfW, 1f - halfW)
        val clampedCy = cy.coerceIn(halfH, 1f - halfH)
        leftFrac = (clampedCx - halfW).coerceIn(0f, 0.9f)
        rightFrac = (clampedCx + halfW).coerceIn(leftFrac + 0.1f, 1f)
        topFrac = (clampedCy - halfH).coerceIn(0f, 0.9f)
        bottomFrac = (clampedCy + halfH).coerceIn(topFrac + 0.1f, 1f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Fotoğrafı Kırp",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Köşe veya kenarlardan sürükleyerek kırpma alanını ayarla",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                rotationDegrees = (rotationDegrees + 90) % 360
                                leftFrac = 0.04f; topFrac = 0.04f; rightFrac = 0.96f; bottomFrac = 0.96f
                                selectedAspect = CropAspectPreset.FREE
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("90°")
                        }
                        OutlinedButton(
                            onClick = {
                                rotationDegrees = 0
                                leftFrac = 0f; topFrac = 0f; rightFrac = 1f; bottomFrac = 1f
                                selectedAspect = CropAspectPreset.FREE
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Sıfırla", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Doğrudan Dokunmatik Kırpma Tuvali
                if (displayBitmap != null && !displayBitmap.isRecycled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 420.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(imgAspect)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0F1115))
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(imgAspect, selectedAspect) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            val l = leftFrac * w
                                            val r = rightFrac * w
                                            val t = topFrac * h
                                            val b = bottomFrac * h
                                            val hit = 44f
                                            activeHandle = when {
                                                (start - Offset(l, t)).getDistance() <= hit -> CropDragHandle.TOP_LEFT
                                                (start - Offset(r, t)).getDistance() <= hit -> CropDragHandle.TOP_RIGHT
                                                (start - Offset(l, b)).getDistance() <= hit -> CropDragHandle.BOTTOM_LEFT
                                                (start - Offset(r, b)).getDistance() <= hit -> CropDragHandle.BOTTOM_RIGHT
                                                abs(start.x - l) <= hit && start.y in (t - hit)..(b + hit) -> CropDragHandle.LEFT
                                                abs(start.x - r) <= hit && start.y in (t - hit)..(b + hit) -> CropDragHandle.RIGHT
                                                abs(start.y - t) <= hit && start.x in (l - hit)..(r + hit) -> CropDragHandle.TOP
                                                abs(start.y - b) <= hit && start.x in (l - hit)..(r + hit) -> CropDragHandle.BOTTOM
                                                start.x in l..r && start.y in t..b -> CropDragHandle.MOVE
                                                else -> null
                                            }
                                        },
                                        onDragEnd = { activeHandle = null },
                                        onDragCancel = { activeHandle = null },
                                        onDrag = { change, dragAmount ->
                                            val handle = activeHandle ?: return@detectDragGestures
                                            change.consume()
                                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                            val dx = dragAmount.x / w
                                            val dy = dragAmount.y / h
                                            val minSpan = 0.12f

                                            when (handle) {
                                                CropDragHandle.MOVE -> {
                                                    val spanX = rightFrac - leftFrac
                                                    val spanY = bottomFrac - topFrac
                                                    val nl = (leftFrac + dx).coerceIn(0f, 1f - spanX)
                                                    val nt = (topFrac + dy).coerceIn(0f, 1f - spanY)
                                                    leftFrac = nl
                                                    rightFrac = nl + spanX
                                                    topFrac = nt
                                                    bottomFrac = nt + spanY
                                                }
                                                CropDragHandle.TOP_LEFT -> {
                                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minSpan)
                                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minSpan)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.TOP_RIGHT -> {
                                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minSpan, 1f)
                                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minSpan)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.BOTTOM_LEFT -> {
                                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minSpan)
                                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minSpan, 1f)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.BOTTOM_RIGHT -> {
                                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minSpan, 1f)
                                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minSpan, 1f)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.LEFT -> {
                                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minSpan)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.RIGHT -> {
                                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minSpan, 1f)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.TOP -> {
                                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minSpan)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                                CropDragHandle.BOTTOM -> {
                                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minSpan, 1f)
                                                    selectedAspect = CropAspectPreset.FREE
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            Image(
                                bitmap = displayBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val l = size.width * leftFrac
                                val r = size.width * rightFrac
                                val t = size.height * topFrac
                                val b = size.height * bottomFrac
                                val cw = (r - l).coerceAtLeast(8f)
                                val ch = (b - t).coerceAtLeast(8f)

                                // Karartılmış dış maske
                                val dim = Color.Black.copy(alpha = 0.58f)
                                drawRect(dim, Offset.Zero, Size(size.width, t))
                                drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(dim, Offset(0f, t), Size(l, ch))
                                drawRect(dim, Offset(r, t), Size(size.width - r, ch))

                                // Üçte bir kuralı (3x3) kılavuz çizgileri
                                val gridColor = Color.White.copy(alpha = 0.42f)
                                drawLine(gridColor, Offset(l + cw / 3f, t), Offset(l + cw / 3f, b), 1.2f)
                                drawLine(gridColor, Offset(l + cw * 2f / 3f, t), Offset(l + cw * 2f / 3f, b), 1.2f)
                                drawLine(gridColor, Offset(l, t + ch / 3f), Offset(r, t + ch / 3f), 1.2f)
                                drawLine(gridColor, Offset(l, t + ch * 2f / 3f), Offset(r, t + ch * 2f / 3f), 1.2f)

                                // İnce beyaz dış çerçeve
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(l, t),
                                    size = Size(cw, ch),
                                    style = Stroke(width = 2.4f)
                                )

                                // Kalın L şeklinde 4 köşe tutamağı + 4 kenar orta tutamağı
                                val arm = 24f.coerceAtMost(minOf(cw, ch) * 0.35f)
                                val stroke = 6.5f
                                // Sol Üst
                                drawLine(Color.White, Offset(l, t), Offset(l + arm, t), stroke, StrokeCap.Round)
                                drawLine(Color.White, Offset(l, t), Offset(l, t + arm), stroke, StrokeCap.Round)
                                // Sağ Üst
                                drawLine(Color.White, Offset(r, t), Offset(r - arm, t), stroke, StrokeCap.Round)
                                drawLine(Color.White, Offset(r, t), Offset(r, t + arm), stroke, StrokeCap.Round)
                                // Sol Alt
                                drawLine(Color.White, Offset(l, b), Offset(l + arm, b), stroke, StrokeCap.Round)
                                drawLine(Color.White, Offset(l, b), Offset(l, b - arm), stroke, StrokeCap.Round)
                                // Sağ Alt
                                drawLine(Color.White, Offset(r, b), Offset(r - arm, b), stroke, StrokeCap.Round)
                                drawLine(Color.White, Offset(r, b), Offset(r, b - arm), stroke, StrokeCap.Round)

                                // Kenar orta tutamakları
                                val midArm = 14f.coerceAtMost(minOf(cw, ch) * 0.22f)
                                val mx = (l + r) * 0.5f
                                val my = (t + b) * 0.5f
                                drawLine(Color.White, Offset(mx - midArm, t), Offset(mx + midArm, t), 5f, StrokeCap.Round)
                                drawLine(Color.White, Offset(mx - midArm, b), Offset(mx + midArm, b), 5f, StrokeCap.Round)
                                drawLine(Color.White, Offset(l, my - midArm), Offset(l, my + midArm), 5f, StrokeCap.Round)
                                drawLine(Color.White, Offset(r, my - midArm), Offset(r, my + midArm), 5f, StrokeCap.Round)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Fotoğraf önizlemesi yüklenemedi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Oran Seçim Chipleri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CropAspectPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedAspect == preset,
                            onClick = { applyAspectPreset(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Vazgeç") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirmCrop(leftFrac, topFrac, rightFrac, bottomFrac, rotationDegrees) },
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Kırpmayı Uygula", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun decodeSafePreviewBitmap(path: String, maxDim: Int): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    val w = opts.outWidth
    val h = opts.outHeight
    if (w <= 0 || h <= 0) return null
    var sample = 1
    while ((w / sample) > maxDim || (h / sample) > maxDim) {
        sample *= 2
    }
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    })
}.getOrNull()
