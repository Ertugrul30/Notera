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
internal fun EditorShapePopoverContent(
    settings: ShapeSettings,
    isDarkTheme: Boolean,
    onUpdate: ((ShapeSettings) -> ShapeSettings) -> Unit,
    onOpenCustomColorPicker: () -> Unit
) {
    val quickColors = if (isDarkTheme) {
        listOf(PenColorOption.WHITE, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE)
    } else {
        listOf(PenColorOption.BLACK, PenColorOption.NAVY, PenColorOption.RED, PenColorOption.GREEN, PenColorOption.PURPLE)
    }
    val wellBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)

    Column(
        modifier = Modifier
            .width(296.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Şekil Aracı",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = wellBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 204.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShapeType.entries.chunked(3).forEach { rowShapes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowShapes.forEach { shapeType ->
                            val isSelected = settings.type == shapeType
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdate { it.copy(type = shapeType) } }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(26.dp)) {
                                        val pad = 4f
                                        val isLine = shapeType == ShapeType.LINE || shapeType == ShapeType.ARROW_SINGLE || shapeType == ShapeType.ARROW_DOUBLE
                                        val preview = NoteShape(
                                            type = shapeType,
                                            startX = pad,
                                            startY = if (isLine) size.height - pad else pad,
                                            endX = size.width - pad,
                                            endY = if (isLine) pad else size.height - pad,
                                            color = settings.color,
                                            strokeWidth = 2.6f,
                                            isDashed = settings.isDashed,
                                            isFilled = settings.isFilled && shapeType.supportsFill,
                                            fillAlpha = settings.fillAlpha
                                        )
                                        with(ShapeRenderer) { drawNoteShape(preview, 1f) }
                                    }
                                    Text(
                                        text = shapeType.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickColors.forEach { option ->
                EditorColorDot(option.color, option.label, settings.color == option.color) {
                    onUpdate { it.copy(color = option.color) }
                }
            }
            val isCustom = quickColors.none { it.color == settings.color }
            EditorCustomColorPlus(if (isCustom) settings.color else null, onOpenCustomColorPicker)
        }

        PopoverSliderRow(
            label = "Çizgi Kalınlığı",
            valueText = "${settings.strokeWidth.roundToInt()} px",
            value = settings.strokeWidth,
            valueRange = 2f..24f,
            onValueChange = { w -> onUpdate { it.copy(strokeWidth = w) } }
        )

        GoogleSegmentedToggle(
            options = listOf("Düz Çizgi", "Kesikli"),
            selectedIndex = if (settings.isDashed) 1 else 0,
            onSelect = { idx -> onUpdate { it.copy(isDashed = idx == 1) } }
        )

        if (settings.type.supportsFill) {
            PopoverSwitchRow(
                label = "İç Dolgu",
                checked = settings.isFilled,
                onCheckedChange = { c -> onUpdate { it.copy(isFilled = c) } }
            )
            if (settings.isFilled) {
                PopoverSliderRow(
                    label = "Dolgu Opaklığı",
                    valueText = "${(settings.fillAlpha * 100).roundToInt()}%",
                    value = settings.fillAlpha,
                    valueRange = 0.10f..0.60f,
                    onValueChange = { a -> onUpdate { it.copy(fillAlpha = a) } }
                )
            }
        }
    }
}

@Composable
internal fun EditorFontPopoverContent(
    availableFonts: List<AppFontOption>,
    selectedFont: AppFontOption,
    isDarkTheme: Boolean,
    useAutoFontSize: Boolean,
    manualFontSizeSp: Float,
    gridSnapStrength: GridSnapStrength,
    onGridSnapStrengthChange: (GridSnapStrength) -> Unit,
    isRecognizing: Boolean,
    hasConvertibleStrokes: Boolean,
    modelState: RecognitionModelState,
    onSelectFont: (AppFontOption) -> Unit,
    onImportCustomFont: () -> Unit,
    onSetAutoFontSize: (Boolean) -> Unit,
    onSetManualFontSize: (Float) -> Unit,
    onConvertNow: () -> Unit,
    onDownloadModel: () -> Unit
) {
    val cardUnselectedBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)

    Column(
        modifier = Modifier
            .width(296.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Font ve Dönüşüm",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 176.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableFonts.forEach { fontOption ->
                val previewFamily = remember(fontOption) { fontOption.toFontFamily() }
                val isSelected = fontOption.name == selectedFont.name
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else cardUnselectedBg,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectFont(fontOption) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fontOption.displayName,
                                fontFamily = previewFamily,
                                fontSize = 17.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fontOption.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onImportCustomFont,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.filledTonalButtonColors(),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.toolbar_font_add_ttf), fontWeight = FontWeight.Medium)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        PopoverSwitchRow(
            label = "Otomatik Punto",
            checked = useAutoFontSize,
            onCheckedChange = onSetAutoFontSize
        )
        if (!useAutoFontSize) {
            PopoverSliderRow(
                label = "Metin Boyutu",
                valueText = "${manualFontSizeSp.roundToInt()} sp",
                value = manualFontSizeSp,
                valueRange = 14f..48f,
                onValueChange = onSetManualFontSize
            )
        }

        // M13: Yapışma Yoğunluğu (Zayıf / Standart / Güçlü)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Yapışma Yoğunluğu",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val snapStrengths = GridSnapStrength.entries
            GoogleSegmentedToggle(
                options = snapStrengths.map { it.label },
                selectedIndex = snapStrengths.indexOf(gridSnapStrength).coerceAtLeast(0),
                onSelect = { idx -> onGridSnapStrengthChange(snapStrengths[idx]) }
            )
            Text(
                text = gridSnapStrength.desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onConvertNow,
            enabled = hasConvertibleStrokes && !isRecognizing,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            if (isRecognizing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.toolbar_font_convert_now), fontWeight = FontWeight.SemiBold)
        }

        // Alt model durum kapsülü
        val statusBg = when (modelState) {
            RecognitionModelState.Ready -> if (isDarkTheme) Color(0xFF132B1A) else Color(0xFFE6F4EA)
            RecognitionModelState.Downloading, RecognitionModelState.Checking -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.errorContainer
        }
        val statusFg = when (modelState) {
            RecognitionModelState.Ready -> if (isDarkTheme) Color(0xFF81C995) else Color(0xFF137333)
            RecognitionModelState.Downloading, RecognitionModelState.Checking -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onErrorContainer
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = statusBg
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (modelState) {
                        RecognitionModelState.Ready -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusFg)
                            )
                            Text(
                                text = "Türkçe Model Hazır",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = statusFg
                            )
                        }
                        RecognitionModelState.Downloading, RecognitionModelState.Checking -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Türkçe Model İndiriliyor…",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusFg
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Türkçe Model Yüklü Değil",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusFg
                            )
                        }
                    }
                }
                if (modelState !is RecognitionModelState.Ready && modelState !is RecognitionModelState.Downloading) {
                    TextButton(
                        onClick = onDownloadModel,
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(stringResource(R.string.action_download), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}


@Composable
internal fun EditorTapePopoverContent(
    activeTapeColor: Color,
    activeTapeThicknessPx: Float,
    hasAnyTapes: Boolean,
    onSetTapeColor: (Color) -> Unit,
    onSetTapeThickness: (Float) -> Unit,
    onRevealAllTapes: () -> Unit,
    onHideAllTapes: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(236.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.toolbar_tape_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            com.inknote.app.model.NoteTape.Palette.forEach { c ->
                val sel = activeTapeColor == c
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(
                            width = if (sel) 2.5.dp else 1.dp,
                            color = if (sel) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.15f),
                            shape = CircleShape
                        )
                        .clickable { onSetTapeColor(c) }
                )
            }
        }
        PopoverSliderRow(
            label = stringResource(R.string.toolbar_tape_thickness),
            valueText = "${activeTapeThicknessPx.roundToInt()} px",
            value = activeTapeThicknessPx,
            valueRange = 22f..88f,
            onValueChange = onSetTapeThickness
        )
        if (hasAnyTapes) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRevealAllTapes()
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.toolbar_tape_reveal_all), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onHideAllTapes()
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.toolbar_tape_hide_all), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
