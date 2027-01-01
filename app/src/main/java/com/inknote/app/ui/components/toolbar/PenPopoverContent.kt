package com.inknote.app.ui.components.toolbar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.inknote.app.model.StrokePoint
import com.inknote.app.ui.canvas.WatercolorTextureEngine
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.R
import com.inknote.app.data.preferences.GridSnapStrength
import com.inknote.app.data.preferences.ToolbarDockEdge
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.EraserMode
import com.inknote.app.model.EraserSettings
import com.inknote.app.model.HighlighterColorOption
import com.inknote.app.model.LaserColorOption
import com.inknote.app.model.LaserMode
import com.inknote.app.model.NoteShape
import com.inknote.app.model.PenColorOption
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeSettings
import com.inknote.app.model.ShapeType
import com.inknote.app.model.ToolbarDockPosition
import com.inknote.app.recognition.RecognitionModelState
import com.inknote.app.ui.canvas.PathBuilder
import com.inknote.app.ui.canvas.ShapeRenderer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import com.inknote.app.ui.components.*

@Composable
internal fun EditorPenPopoverContent(
    penType: PenType,
    settings: PenSettings,
    isDarkTheme: Boolean,
    onUpdate: ((PenSettings) -> PenSettings) -> Unit,
    onOpenCustomColorPicker: () -> Unit
) {
    val quickColors = when {
        penType == PenType.HIGHLIGHTER -> HighlighterColorOption.entries.map { it.label to it.color }
        penType == PenType.LASER -> LaserColorOption.entries.map { it.label to it.color }
        isDarkTheme -> listOf(
            PenColorOption.WHITE, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE
        ).map { it.label to it.color }
        else -> listOf(
            PenColorOption.BLACK, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE
        ).map { it.label to it.color }
    }
    val isWritingPen = penType == PenType.FOUNTAIN || penType == PenType.BALLPOINT ||
        penType == PenType.PENCIL || penType == PenType.FLUID

    Column(
        modifier = Modifier
            .width(284.dp)
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = penType.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        PenLivePreviewBox(
            penType = penType,
            settings = settings,
            isDarkTheme = isDarkTheme
        )

        // Freenotes tarzı tek sade Kalınlık kontrolü: - / + hassas adım + Slider + İnce/Orta/Kalın
        val widthRange = if (penType == PenType.HIGHLIGHTER) 8f..54f else 1f..45f
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kalınlık",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = (settings.strokeWidth - 1f).coerceIn(widthRange.start, widthRange.endInclusive)
                                    onUpdate { it.copy(strokeWidth = next) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("−", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${settings.strokeWidth.roundToInt()} px",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = (settings.strokeWidth + 1f).coerceIn(widthRange.start, widthRange.endInclusive)
                                    onUpdate { it.copy(strokeWidth = next) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Slider(
                value = settings.strokeWidth.coerceIn(widthRange.start, widthRange.endInclusive),
                onValueChange = { w -> onUpdate { it.copy(strokeWidth = w) } },
                valueRange = widthRange,
                modifier = Modifier.height(28.dp)
            )
        }

        // Hızlı Kalınlık Önayarları (İnce / Orta / Kalın)
        val presets = if (penType == PenType.HIGHLIGHTER) {
            listOf("İnce" to 18f, "Orta" to 30f, "Kalın" to 44f)
        } else {
            listOf("İnce" to 4f, "Orta" to 9f, "Kalın" to 18f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, wVal) ->
                val isClose = kotlin.math.abs(settings.strokeWidth - wVal) <= 2f
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isClose) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isClose) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onUpdate { it.copy(strokeWidth = wVal) } }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isClose) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isClose) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickColors.forEach { (label, color) ->
                EditorColorDot(color = color, label = label, selected = settings.color == color) {
                    onUpdate { it.copy(color = color) }
                }
            }
            if (penType != PenType.LASER) {
                val isCustom = quickColors.none { it.second == settings.color }
                EditorCustomColorPlus(
                    activeColor = if (isCustom) settings.color else null,
                    onClick = onOpenCustomColorPicker
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        when (penType) {
            PenType.BALLPOINT -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
            }
            PenType.FOUNTAIN -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Uç Sivriliği",
                    valueText = "${(settings.fluidTaper * 100).roundToInt()}%",
                    value = settings.fluidTaper,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(fluidTaper = v) } }
                )
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.PENCIL -> {
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
                PopoverSliderRow(
                    label = "Doku Yoğunluğu",
                    valueText = "${(settings.textureDensity * 100).roundToInt()}%",
                    value = settings.textureDensity,
                    valueRange = 0.2f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(textureDensity = v) } }
                )
            }
            PenType.HIGHLIGHTER -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Yoğunluk",
                    valueText = "${(settings.highlighterAlpha * 100).roundToInt()}%",
                    value = settings.highlighterAlpha,
                    valueRange = 0.15f..0.60f,
                    onValueChange = { v -> onUpdate { it.copy(highlighterAlpha = v) } }
                )
                GoogleSegmentedToggle(
                    options = listOf("Düz Uç", "Yuvarlak Uç"),
                    selectedIndex = if (settings.highlighterRoundCap) 1 else 0,
                    onSelect = { idx -> onUpdate { it.copy(highlighterRoundCap = idx == 1) } }
                )
                PopoverSwitchRow(
                    label = "Otomatik Düz Çizgi",
                    checked = settings.highlighterAutoStraighten || settings.highlighterStraightLine,
                    onCheckedChange = { c ->
                        onUpdate { it.copy(highlighterAutoStraighten = c, highlighterStraightLine = c) }
                    }
                )
            }
            PenType.FLUID -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "${(settings.stabilization * 100).roundToInt()}%",
                    value = settings.stabilization,
                    valueRange = 0f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
                PopoverSliderRow(
                    label = "Uç Sivriliği",
                    valueText = "${(settings.fluidTaper * 100).roundToInt()}%",
                    value = settings.fluidTaper,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(fluidTaper = v) } }
                )
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "${(settings.pressureSensitivity * 100).roundToInt()}%",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.DASHED_LINE -> {
                DashStyleSelectorRow(
                    selectedStyle = settings.dashStyle,
                    onSelect = { style -> onUpdate { it.copy(dashStyle = style) } }
                )
                if (settings.dashStyle == DashStyle.WAVY || settings.dashStyle == DashStyle.ZIGZAG) {
                    val isWavy = settings.dashStyle == DashStyle.WAVY
                    PopoverSliderRow(
                        label = if (isWavy) "Dalga Yüksekliği" else "Zikzak Yüksekliği",
                        valueText = String.format(Locale.US, "%.1fx", settings.waveAmplitude),
                        value = settings.waveAmplitude,
                        valueRange = 0.5f..2.0f,
                        onValueChange = { v -> onUpdate { it.copy(waveAmplitude = v) } }
                    )
                    PopoverSliderRow(
                        label = if (isWavy) "Dalga Boyu" else "Zikzak Genişliği",
                        valueText = String.format(Locale.US, "%.1fx", settings.waveLength),
                        value = settings.waveLength,
                        valueRange = 0.5f..2.0f,
                        onValueChange = { v -> onUpdate { it.copy(waveLength = v) } }
                    )
                } else {
                    PopoverSliderRow(
                        label = "Boşluk Aralığı",
                        valueText = String.format(Locale.US, "%.1fx", settings.dashGapFactor),
                        value = settings.dashGapFactor,
                        valueRange = 0.5f..2.5f,
                        onValueChange = { v -> onUpdate { it.copy(dashGapFactor = v) } }
                    )
                }
                PopoverSwitchRow(
                    label = "Yatay çizgiler",
                    checked = settings.horizontalLock,
                    onCheckedChange = { c -> onUpdate { it.copy(horizontalLock = c) } }
                )
                PopoverSwitchRow(
                    label = "Otomatik Düz Çizgi",
                    checked = settings.dashStraightLine,
                    onCheckedChange = { c -> onUpdate { it.copy(dashStraightLine = c) } }
                )
            }
            PenType.CALLIGRAPHY -> {
                PopoverSliderRow(
                    label = "Basınç Hassasiyeti",
                    valueText = "%${(settings.pressureSensitivity * 100f).roundToInt()}",
                    value = settings.pressureSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(pressureSensitivity = v) } }
                )
            }
            PenType.TECHNICAL -> {
                PopoverSliderRow(
                    label = "Stabilizasyon",
                    valueText = "%${(settings.stabilization * 100f).roundToInt()}",
                    value = settings.stabilization,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdate { it.copy(stabilization = v) } }
                )
            }
            PenType.WATERCOLOR -> {
                PopoverSliderRow(
                    label = "Boya Yoğunluğu",
                    valueText = "%${(settings.highlighterAlpha * 100f).roundToInt()}",
                    value = settings.highlighterAlpha.coerceIn(0.20f, 0.85f),
                    valueRange = 0.20f..0.85f,
                    onValueChange = { v -> onUpdate { it.copy(highlighterAlpha = v) } }
                )
            }
            PenType.LASER -> {
                val trailEnabled = settings.laserTrailEnabled && settings.laserMode != LaserMode.DOT
                GoogleSegmentedToggle(
                    options = listOf("Kuyruk", "Kuyruk Yok"),
                    selectedIndex = if (trailEnabled) 0 else 1,
                    onSelect = { idx ->
                        val nextTrail = idx == 0
                        onUpdate {
                            it.copy(
                                laserTrailEnabled = nextTrail,
                                laserMode = if (nextTrail) LaserMode.TRAIL else LaserMode.DOT
                            )
                        }
                    }
                )
                val clampedDuration = settings.laserFadeDurationSec.coerceIn(0.5f, 3.0f)
                PopoverSliderRow(
                    label = "Süre",
                    valueText = String.format(Locale.US, "%.1fs", clampedDuration),
                    value = clampedDuration,
                    valueRange = 0.5f..3.0f,
                    onValueChange = { v ->
                        val clamped = v.coerceIn(0.5f, 3.0f)
                        onUpdate {
                            it.copy(
                                laserFadeDurationSec = clamped,
                                laserFadeSeconds = clamped
                            )
                        }
                    }
                )
            }
        }
    }
}
