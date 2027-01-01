package com.inknote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inknote.app.R
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme

/**
 * Sayfa formatı (Sınırsız, A4, 16:9), kağıt stili, kağıt rengi ve satır/kare aralığı
 * ayarlarını barındıran Material 3 alt paneli.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageSettingsSheet(
    pageFormat: PageFormat,
    pageScrollDirection: PageScrollDirection = PageScrollDirection.VERTICAL,
    paperStyle: PaperStyle,
    paperTheme: PaperTheme,
    paperSpacing: PaperSpacing,
    customSpacingDp: Float = paperSpacing.spacingDp.value,
    showMarginLine: Boolean,
    allowFingerDrawing: Boolean,
    freePaperMove: Boolean = false,
    onSelectPageFormat: (PageFormat) -> Unit,
    onSelectPageScrollDirection: (PageScrollDirection) -> Unit = {},
    onSelectPaperStyle: (PaperStyle) -> Unit,
    onSelectPaperTheme: (PaperTheme) -> Unit,
    onSelectPaperSpacing: (PaperSpacing) -> Unit,
    onChangeCustomSpacingDp: (Float) -> Unit = {},
    onToggleMarginLine: () -> Unit,
    onToggleAllowFingerDrawing: () -> Unit,
    onToggleFreePaperMove: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.page_settings_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // --- 1. Sayfa Boyutu / Formatı (5. Aşama) ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sayfa Formatı",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PageFormat.entries.forEach { format ->
                        FilterChip(
                            selected = pageFormat == format,
                            onClick = { onSelectPageFormat(format) },
                            label = {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // --- 1b. Sayfa Geçiş Yönü (Dikey Sürekli / Yatay Kitap / Diğer Modlar) ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.page_settings_scroll_direction),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val orderedDirections = listOf(
                    PageScrollDirection.VERTICAL,
                    PageScrollDirection.HORIZONTAL_PAGED,
                    PageScrollDirection.HORIZONTAL_CONTINUOUS,
                    PageScrollDirection.DOUBLE_PAGE
                ).filter { it in PageScrollDirection.entries }
                orderedDirections.chunked(2).forEach { rowDirs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowDirs.forEach { dir ->
                            val selected = pageScrollDirection == dir
                            val displayLabel = when (dir) {
                                PageScrollDirection.VERTICAL -> stringResource(R.string.page_scroll_vertical_continuous)
                                PageScrollDirection.HORIZONTAL_PAGED -> stringResource(R.string.page_scroll_horizontal_book)
                                else -> dir.label
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.RadioButton) {
                                        onSelectPageScrollDirection(dir)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                    }
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = displayLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = dir.shortDesc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (rowDirs.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // --- 2. Kağıt Stili ---
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.page_settings_style),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PaperStyle.PickerStyles.chunked(4).forEach { rowStyles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowStyles.forEach { style ->
                            PaperStylePreviewCard(
                                style = style,
                                theme = paperTheme,
                                showMarginLine = showMarginLine,
                                selected = paperStyle == style,
                                onClick = { onSelectPaperStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowStyles.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (paperStyle == PaperStyle.LINED) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleMarginLine)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.page_settings_margin_line),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = showMarginLine,
                            onCheckedChange = { onToggleMarginLine() }
                        )
                    }
                }
            }

            // --- 3. Kağıt Rengi ---
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.page_settings_theme),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaperTheme.entries.forEach { theme ->
                        PaperThemeCard(
                            theme = theme,
                            selected = paperTheme == theme,
                            onClick = { onSelectPaperTheme(theme) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // --- 4. Satır / Kare Aralığı ---
            val spacingEnabled = paperStyle != PaperStyle.BLANK
            Column(
                modifier = Modifier.alpha(if (spacingEnabled) 1f else 0.45f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.page_settings_spacing),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaperSpacing.entries.forEach { spacing ->
                        val isExactPreset = abs(customSpacingDp - spacing.spacingDp.value) < 0.6f
                        FilterChip(
                            selected = isExactPreset,
                            enabled = spacingEnabled,
                            onClick = { onSelectPaperSpacing(spacing) },
                            label = {
                                Text(
                                    text = "${spacing.label} (${spacing.spacingDp.value.toInt()}dp)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Özel Satır / Kare Aralığı Kaydırıcısı (14dp .. 64dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Özel Aralık",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${customSpacingDp.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = customSpacingDp.coerceIn(14f, 64f),
                    onValueChange = onChangeCustomSpacingDp,
                    enabled = spacingEnabled,
                    valueRange = 14f..64f
                )
            }

            // --- 5. Dokunma Ayarı: Parmakla Çizime İzin Ver (Varsayılan KAPALI) ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleAllowFingerDrawing)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Parmakla Çizime İzin Ver",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Kapalıyken parmakla sayfayı kaydırır, yalnızca aktif kalemle (Stylus) yazarsınız.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = allowFingerDrawing,
                    onCheckedChange = { onToggleAllowFingerDrawing() }
                )
            }

            // --- 6. Kağıdı Serbestçe Taşı (3. Fotoğraf) ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleFreePaperMove)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Kağıdı Serbestçe Taşı",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Açıkken kağıdı ekran kenarlarına kilitlenmeden her yöne serbestçe kaydırabilirsin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = freePaperMove,
                    onCheckedChange = { onToggleFreePaperMove() }
                )
            }
        }
    }
}

@Composable
private fun PaperStylePreviewCard(
    style: PaperStyle,
    theme: PaperTheme,
    showMarginLine: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
            color = theme.backgroundColor
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = size.height / 4f
                val strokeW = 1.dp.toPx()

                when (style) {
                    PaperStyle.BLANK -> Unit
                    PaperStyle.LINED -> {
                        for (i in 1..3) {
                            val y = step * i
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW)
                        }
                        if (showMarginLine) {
                            val mx = size.width * 0.22f
                            drawLine(theme.marginLineColor, Offset(mx, 0f), Offset(mx, size.height), strokeW * 1.2f)
                        }
                    }
                    PaperStyle.GRID -> {
                        for (i in 1..3) {
                            val y = step * i
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW)
                        }
                        var x = step
                        while (x < size.width) {
                            drawLine(theme.lineColor, Offset(x, 0f), Offset(x, size.height), strokeW)
                            x += step
                        }
                    }
                    PaperStyle.DOTTED -> {
                        val r = 1.3.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            var x = step
                            while (x < size.width) {
                                drawCircle(theme.lineColor, r, Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    PaperStyle.CORNELL -> {
                        val hY = size.height * 0.22f
                        val sY = size.height * 0.78f
                        val cX = size.width * 0.30f
                        drawLine(theme.lineColor, Offset(0f, size.height * 0.42f), Offset(size.width, size.height * 0.42f), strokeW)
                        drawLine(theme.lineColor, Offset(0f, size.height * 0.60f), Offset(size.width, size.height * 0.60f), strokeW)
                        drawLine(theme.marginLineColor, Offset(0f, hY), Offset(size.width, hY), strokeW * 1.4f)
                        drawLine(theme.marginLineColor, Offset(cX, hY), Offset(cX, sY), strokeW * 1.4f)
                        drawLine(theme.marginLineColor, Offset(0f, sY), Offset(size.width, sY), strokeW * 1.4f)
                    }
                    PaperStyle.WEEKLY_PLANNER -> {
                        val midX = size.width * 0.5f
                        drawLine(theme.marginLineColor, Offset(midX, 0f), Offset(midX, size.height), strokeW * 1.2f)
                        for (i in 1..3) {
                            val y = size.height * (i / 4f)
                            drawLine(theme.marginLineColor, Offset(0f, y), Offset(size.width, y), strokeW * 1.2f)
                        }
                    }
                    PaperStyle.MUSIC_STAFF -> {
                        val g1 = size.height * 0.18f
                        val g2 = size.height * 0.60f
                        val st = size.height * 0.065f
                        for (s in 0 until 5) {
                            drawLine(theme.lineColor, Offset(4f, g1 + s * st), Offset(size.width - 4f, g1 + s * st), strokeW * 0.8f)
                            drawLine(theme.lineColor, Offset(4f, g2 + s * st), Offset(size.width - 4f, g2 + s * st), strokeW * 0.8f)
                        }
                    }
                    PaperStyle.ISOMETRIC -> {
                        val dx = step * 1.15f
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(theme.lineColor, Offset(x, 0f), Offset(x + size.height * 0.58f, size.height), strokeW * 0.85f)
                            drawLine(theme.lineColor, Offset(x, 0f), Offset(x - size.height * 0.58f, size.height), strokeW * 0.85f)
                            x += dx
                        }
                    }
                    PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES -> {
                        drawLine(theme.marginLineColor, Offset(0f, size.height * 0.24f), Offset(size.width, size.height * 0.24f), strokeW * 1.3f)
                        drawLine(theme.marginLineColor, Offset(size.width * 0.36f, size.height * 0.24f), Offset(size.width * 0.36f, size.height), strokeW * 1.1f)
                        var y = size.height * 0.24f + step
                        while (y < size.height) {
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW)
                            y += step
                        }
                    }
                    PaperStyle.TWO_COLUMN -> {
                        drawLine(theme.marginLineColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeW * 1.3f)
                        var y = step
                        while (y < size.height) {
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW)
                            y += step
                        }
                    }
                    PaperStyle.THREE_COLUMN -> {
                        drawLine(theme.marginLineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), strokeW * 1.2f)
                        drawLine(theme.marginLineColor, Offset(size.width * (2f / 3f), 0f), Offset(size.width * (2f / 3f), size.height), strokeW * 1.2f)
                        var y = step
                        while (y < size.height) {
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW)
                            y += step
                        }
                    }
                    PaperStyle.CORNELL_GRID -> {
                        val hy = size.height * 0.16f
                        val sy = size.height * 0.80f
                        val cx = size.width * 0.30f
                        var x = step
                        while (x < size.width) {
                            drawLine(theme.lineColor, Offset(x, hy), Offset(x, sy), strokeW * 0.8f)
                            x += step
                        }
                        var y = hy + step
                        while (y < sy) {
                            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeW * 0.8f)
                            y += step
                        }
                        drawLine(theme.marginLineColor, Offset(0f, hy), Offset(size.width, hy), strokeW * 1.3f)
                        drawLine(theme.marginLineColor, Offset(0f, sy), Offset(size.width, sy), strokeW * 1.3f)
                        drawLine(theme.marginLineColor, Offset(cx, hy), Offset(cx, sy), strokeW * 1.3f)
                    }
                    PaperStyle.ENGINEERING_GRID -> {
                        val fine = (step * 0.5f).coerceAtLeast(4f)
                        var x = fine; var i = 1
                        while (x < size.width) {
                            drawLine(if (i % 4 == 0) theme.marginLineColor else theme.lineColor, Offset(x, 0f), Offset(x, size.height), if (i % 4 == 0) strokeW * 1.2f else strokeW * 0.65f)
                            x += fine; i++
                        }
                        var y = fine; var j = 1
                        while (y < size.height) {
                            drawLine(if (j % 4 == 0) theme.marginLineColor else theme.lineColor, Offset(0f, y), Offset(size.width, y), if (j % 4 == 0) strokeW * 1.2f else strokeW * 0.65f)
                            y += fine; j++
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = style.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun PaperThemeCard(
    theme: PaperTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(theme.backgroundColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (theme.isDark) Color.White else Color(0xFF1C1B1F),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = theme.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
