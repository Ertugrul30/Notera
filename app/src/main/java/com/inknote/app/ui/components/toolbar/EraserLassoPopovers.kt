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
internal fun EditorEraserPopoverContent(
    settings: EraserSettings,
    isDarkTheme: Boolean,
    hasCanvasContent: Boolean,
    onUpdate: ((EraserSettings) -> EraserSettings) -> Unit,
    onRequestClearPage: () -> Unit
) {
    val wellBg = if (isDarkTheme) Color(0xFF1E1F20) else Color(0xFFF8FAFD)
    val errorAccent = MaterialTheme.colorScheme.error

    Column(
        modifier = Modifier
            .width(284.dp)
            .heightIn(max = 500.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Evrensel Silgi",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            shape = RoundedCornerShape(16.dp),
            color = wellBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val maxR = size.minDimension * 0.44f
                    val r = (settings.sizePx / 100f * maxR).coerceIn(5f, maxR)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(errorAccent.copy(alpha = 0.24f), errorAccent.copy(alpha = 0.06f)),
                            center = center,
                            radius = r * 1.15f
                        ),
                        radius = r * 1.15f
                    )
                    drawCircle(errorAccent.copy(alpha = 0.16f), radius = r)
                    drawCircle(errorAccent.copy(alpha = 0.85f), radius = r, style = Stroke(width = 2.2f))
                }
            }
        }

        PopoverSliderRow(
            label = "Silgi Boyutu",
            valueText = "${settings.sizePx.roundToInt()} px",
            value = settings.sizePx,
            valueRange = 10f..100f,
            onValueChange = { v -> onUpdate { it.copy(sizePx = v) } }
        )

        val modes = EraserMode.entries
        GoogleSegmentedToggle(
            options = modes.map { it.label },
            selectedIndex = modes.indexOf(settings.mode).coerceAtLeast(0),
            onSelect = { idx -> onUpdate { it.copy(mode = modes[idx]) } }
        )

        PopoverSwitchRow(
            label = "Sadece Fosforluyu Sil",
            checked = settings.highlighterOnly,
            onCheckedChange = { c -> onUpdate { it.copy(highlighterOnly = c) } }
        )

        PopoverSwitchRow(
            label = "Otomatik Kaleme Dön",
            checked = settings.autoDeselect,
            onCheckedChange = { c -> onUpdate { it.copy(autoDeselect = c) } }
        )

        PopoverSwitchRow(
            label = "Basınca Duyarlı Silgi",
            checked = settings.pressureSensitive,
            onCheckedChange = { c -> onUpdate { it.copy(pressureSensitive = c) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Button(
            onClick = onRequestClearPage,
            enabled = hasCanvasContent,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_clear), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun FreenotesLassoPopoverContent(
    settings: com.inknote.app.model.LassoSettings,
    onUpdate: ((com.inknote.app.model.LassoSettings) -> com.inknote.app.model.LassoSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .width(276.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Kement",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val modes = com.inknote.app.model.LassoMode.entries
        GoogleSegmentedToggle(
            options = listOf("Serbest Şekil", "Dikdörtgen"),
            selectedIndex = modes.indexOf(settings.mode).coerceAtLeast(0),
            onSelect = { idx -> onUpdate { it.copy(mode = modes[idx]) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Text(
            text = "Seçilecek Öğeler",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        PopoverSwitchRow(
            label = "El Yazısı",
            checked = settings.includeHandwriting,
            onCheckedChange = { c -> onUpdate { it.copy(includeHandwriting = c) } }
        )
        PopoverSwitchRow(
            label = "Vurgu Kalemi",
            checked = settings.includeHighlighter,
            onCheckedChange = { c -> onUpdate { it.copy(includeHighlighter = c) } }
        )
        PopoverSwitchRow(
            label = "Metin",
            checked = settings.includeText,
            onCheckedChange = { c -> onUpdate { it.copy(includeText = c) } }
        )
        PopoverSwitchRow(
            label = "Görüntü",
            checked = settings.includeImages,
            onCheckedChange = { c -> onUpdate { it.copy(includeImages = c) } }
        )
        PopoverSwitchRow(
            label = "Bant",
            checked = settings.includeTapes,
            onCheckedChange = { c -> onUpdate { it.copy(includeTapes = c) } }
        )
        PopoverSwitchRow(
            label = "Şekiller",
            checked = settings.includeShapes,
            onCheckedChange = { c -> onUpdate { it.copy(includeShapes = c) } }
        )
        PopoverSwitchRow(
            label = "Çıkartmalar",
            checked = settings.includeStickers,
            onCheckedChange = { c -> onUpdate { it.copy(includeStickers = c) } }
        )
    }
}
