package com.inknote.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.inknote.app.data.preferences.AppAccentTheme
import com.inknote.app.data.preferences.AppSettings
import com.inknote.app.data.preferences.StylusAction
import com.inknote.app.data.preferences.StylusFunctionSlot
import com.inknote.app.ui.theme.AppIconCategory
import com.inknote.app.ui.theme.NoteraAppIcon

/**
 * Notera vektörel dolma kalem ucu (nib) uygulama simgesini verilen tema renkleriyle canlı çizer.
 */
@Composable
fun NoteraAppIconPreview(
    icon: NoteraAppIcon,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Brush.linearGradient(listOf(icon.bgStart, icon.bgEnd)))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(size * 0.24f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = this.size.minDimension / 108f
            val nibPath = Path().apply {
                moveTo(54f * s, 23f * s)
                lineTo(75f * s, 54f * s)
                lineTo(66f * s, 81f * s)
                lineTo(42f * s, 81f * s)
                lineTo(33f * s, 54f * s)
                close()
            }
            drawPath(
                path = nibPath,
                color = icon.nibColor,
                style = Stroke(width = 4.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(
                color = icon.nibColor,
                start = Offset(54f * s, 23f * s),
                end = Offset(54f * s, 37f * s),
                strokeWidth = 3.6f * s,
                cap = StrokeCap.Round
            )
            drawLine(
                color = icon.nibColor,
                start = Offset(41f * s, 85f * s),
                end = Offset(67f * s, 85f * s),
                strokeWidth = 4.0f * s,
                cap = StrokeCap.Round
            )
            val aPath = Path().apply {
                moveTo(45f * s, 70f * s)
                lineTo(54f * s, 45f * s)
                lineTo(63f * s, 70f * s)
            }
            drawPath(
                path = aPath,
                color = icon.accentColor,
                style = Stroke(width = 4.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(
                color = icon.accentColor,
                start = Offset(48f * s, 62f * s),
                end = Offset(60f * s, 62f * s),
                strokeWidth = 4.0f * s,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * 1. Referans Görsel: Uygulama Simgesi Özelleştirme Penceresi (Düz Renkler + Özel Tasarımlar).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppIconPickerDialog(
    currentIconKey: String,
    onSaveIcon: (NoteraAppIcon) -> Unit,
    onDismiss: () -> Unit
) {
    val initial = remember(currentIconKey) {
        NoteraAppIcon.entries.firstOrNull { it.name == currentIconKey } ?: NoteraAppIcon.DEFAULT
    }
    var selected by remember { mutableStateOf(initial) }
    val solidIcons = remember { NoteraAppIcon.entries.filter { it.category == AppIconCategory.SOLID } }
    val specialIcons = remember { NoteraAppIcon.entries.filter { it.category == AppIconCategory.SPECIAL } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 540.dp)
                .heightIn(max = 660.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Sabit Üst Başlık + Canlı Seçili Simge Önizleme Kartı
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Uygulama Simgesi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                NoteraAppIconPreview(icon = selected, size = 56.dp)
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = selected.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = selected.category.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Kaydırılabilir Orta Alan: Düz Renkler + Özel Tasarımlar Izgarası
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 1. Düz Renkler Bölümü (Dengeli hizalı renk paleti)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Düz Renkler",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${solidIcons.size} renk",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            solidIcons.forEach { icon ->
                                val isSel = selected == icon
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(icon.bgStart, icon.bgEnd)))
                                        .border(
                                            width = if (isSel) 2.5.dp else 1.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable { selected = icon },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSel) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = icon.nibColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // 2. Özel Tasarımlar Bölümü (4 sütunlu ferah ve okunaklı kart ızgarası)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Özel Tasarımlar",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${specialIcons.size} tasarım",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            specialIcons.chunked(4).forEach { rowIcons ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowIcons.forEach { icon ->
                                        val isSel = selected == icon
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSel) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            },
                                            border = BorderStroke(
                                                width = if (isSel) 2.dp else 1.dp,
                                                color = if (isSel) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { selected = icon }
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                            ) {
                                                NoteraAppIconPreview(icon = icon, size = 50.dp)
                                                Text(
                                                    text = icon.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    // Son satırda 4'ten az öğe varsa eşit sütun hizası için boşluk bırak
                                    repeat(4 - rowIcons.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Sabit Alt Eylem Çubuğu (Vazgeç + Kaydet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Vazgeç")
                    }
                    Button(
                        onClick = {
                            onSaveIcon(selected)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Kaydet", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * 2. Referans Görsel: Ekranı Açık Tut, Tam Ekran, Uygulama Simgesi ve Öne Çıkan Temalar kartları.
 */
@Composable
fun AppearanceDisplayAndThemesSection(
    settings: AppSettings,
    isDark: Boolean,
    cardBg: Color,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetFullScreenMode: (Boolean) -> Unit,
    onSelectAppIcon: (NoteraAppIcon) -> Unit,
    onSetAccentTheme: (AppAccentTheme) -> Unit
) {
    var showIconPicker by remember { mutableStateOf(false) }
    val activeIcon = remember(settings.selectedAppIcon) {
        NoteraAppIcon.entries.firstOrNull { it.name == settings.selectedAppIcon } ?: NoteraAppIcon.DEFAULT
    }

    // Kart A: Ekran Seçenekleri & Uygulama Simgesi
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ekranı Açık Tut", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "Not alırken tablet ekranı otomatik kapanmaz",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.keepScreenOn, onCheckedChange = onSetKeepScreenOn)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tam Ekran Gösterimi", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "Durum ve gezinme çubuklarını gizleyerek geniş çalışma alanı sunar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.fullScreenMode, onCheckedChange = onSetFullScreenMode)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showIconPicker = true }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NoteraAppIconPreview(icon = activeIcon, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Uygulama Simgesi", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        activeIcon.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Kart B: Öne Çıkan Temalar (6 adet canlı palet önizlemesi)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Öne Çıkan Temalar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            val rows = remember { AppAccentTheme.entries.chunked(3) }
            rows.forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowThemes.forEach { theme ->
                        val selected = settings.accentTheme == theme
                        val frameColor = if (isDark) Color(theme.darkContainer) else Color(theme.lightContainer)
                        val accentColor = if (isDark) Color(theme.darkPrimary) else Color(theme.lightPrimary)
                        val bgTint = if (isDark) Color(0xFF1A1C1E) else Color(theme.lightBgTint)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.2.dp else 1.dp,
                                    color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSetAccentTheme(theme) }
                                .padding(8.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.45f)
                                    .clip(RoundedCornerShape(10.dp))
                            ) {
                                // Dış çerçeve
                                drawRect(color = frameColor)
                                val pad = size.minDimension * 0.11f
                                // İç sayfa
                                drawRoundRect(
                                    color = bgTint,
                                    topLeft = Offset(pad, pad),
                                    size = Size(size.width - pad * 2, size.height - pad * 2),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                // Sol mini kenar çubuğu
                                val railW = size.width * 0.24f
                                drawRoundRect(
                                    color = frameColor.copy(alpha = 0.7f),
                                    topLeft = Offset(pad * 1.3f, pad * 1.4f),
                                    size = Size(railW, size.height - pad * 2.8f),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                // Sağ 2x2 mini not kartları
                                val gridLeft = pad * 1.8f + railW
                                val cardW = (size.width - gridLeft - pad * 1.6f) * 0.45f
                                val cardH = (size.height - pad * 3.2f) * 0.44f
                                for (r in 0..1) {
                                    for (c in 0..1) {
                                        drawRoundRect(
                                            color = accentColor.copy(alpha = if (r == 0 && c == 0) 0.55f else 0.22f),
                                            topLeft = Offset(
                                                gridLeft + c * (cardW + 5f),
                                                pad * 1.5f + r * (cardH + 5f)
                                            ),
                                            size = Size(cardW, cardH),
                                            cornerRadius = CornerRadius(5f, 5f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showIconPicker) {
        AppIconPickerDialog(
            currentIconKey = settings.selectedAppIcon,
            onSaveIcon = onSelectAppIcon,
            onDismiss = { showIconPicker = false }
        )
    }
}

/**
 * 3. Referans Görsel: Marka ve Kalem Modeline Göre Gelişmiş Kalem İşlevi Ayarları.
 * Öncelikli kalemler: Redmi Smart Pen / 1s, Xiaomi Focus Pen, Samsung S Pen + diğer kalemler.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun StylusFunctionSettingsSection(
    settings: AppSettings,
    cardBg: Color,
    onSetStylusSlotAction: (StylusFunctionSlot, StylusAction) -> Unit
) {
    var editingSlot by remember { mutableStateOf<StylusFunctionSlot?>(null) }
    val groupedSlots = remember { StylusFunctionSlot.entries.groupBy { it.groupTitle } }
    val lastDetected by com.inknote.app.ui.canvas.StylusButtonBus.lastDetectedSignal.collectAsStateWithLifecycle()
    var padLiveStatus by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Tam etkileşimli Canlı Kalem Tuşu & Hover Test Pedi (Doğrudan MotionEvent + MainActivity KeyEvent dinler)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInteropFilter { event ->
                    com.inknote.app.ui.canvas.StylusButtonBus.onMotionEvent(event)
                    val tool = event.getToolType(0)
                    val isStylus = tool == android.view.MotionEvent.TOOL_TYPE_STYLUS ||
                        tool == android.view.MotionEvent.TOOL_TYPE_ERASER
                    val btn = event.buttonState
                    val actBtn = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        event.actionButton
                    } else 0
                    val primaryPressed = (btn and android.view.MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ||
                        (btn and android.view.MotionEvent.BUTTON_SECONDARY) != 0 ||
                        actBtn == android.view.MotionEvent.BUTTON_STYLUS_PRIMARY
                    val secondaryPressed = (btn and android.view.MotionEvent.BUTTON_STYLUS_SECONDARY) != 0 ||
                        (btn and android.view.MotionEvent.BUTTON_TERTIARY) != 0 ||
                        actBtn == android.view.MotionEvent.BUTTON_STYLUS_SECONDARY
                    when {
                        primaryPressed -> {
                            padLiveStatus = "Algılandı: Ana Kalem Tuşu (BUTTON_STYLUS_PRIMARY)"
                        }
                        secondaryPressed -> {
                            padLiveStatus = "Algılandı: Yan Kalem Tuşu (BUTTON_STYLUS_SECONDARY)"
                        }
                        isStylus && event.actionMasked == android.view.MotionEvent.ACTION_DOWN -> {
                            padLiveStatus = "Kalem ucu algılandı (Basınç: ${(event.pressure * 100).toInt()}%) • Şimdi yan tuşa bas"
                        }
                        isStylus && event.actionMasked == android.view.MotionEvent.ACTION_HOVER_MOVE -> {
                            padLiveStatus = "Kalem yakında (Hover aktif) • Şimdi yan tuşa bas"
                        }
                    }
                    false
                }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Canlı Kalem Tuşu Test Alanı",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Kalemini bu kutunun üzerine yaklaştır veya dokundur, ardından kalemin yan tuşuna bas:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = padLiveStatus ?: lastDetected,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        groupedSlots.forEach { (groupTitle, slots) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = groupTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        slots.forEachIndexed { idx, slot ->
                            val currentAction = settings.stylusSlotActions[slot.name] ?: slot.defaultAction
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingSlot = slot }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = slot.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = currentAction.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (currentAction == StylusAction.NONE) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < slots.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingSlot?.let { slot ->
        val selectedAction = settings.stylusSlotActions[slot.name] ?: slot.defaultAction
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            shape = RoundedCornerShape(24.dp),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(slot.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        slot.groupTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StylusAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSetStylusSlotAction(slot, action)
                                    editingSlot = null
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = action == selectedAction,
                                onClick = {
                                    onSetStylusSlotAction(slot, action)
                                    editingSlot = null
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (action == selectedAction) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Kapat") }
            }
        )
    }
}
