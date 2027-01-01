package com.inknote.app.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme

/**
 * Mevcut bir notun içine varsayılandan FARKLI kağıt şablonu ve rengiyle yeni sayfa ekleme penceresi (Google M3).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomPageDialog(
    initialStyle: PaperStyle,
    initialTheme: PaperTheme,
    onConfirmAddPage: (PaperStyle, PaperTheme) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStyle by remember { mutableStateOf(initialStyle) }
    var selectedTheme by remember { mutableStateOf(initialTheme) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Özel Şablonla Sayfa Ekle",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Bu sayfa notun diğer sayfalarından bağımsız kendi kağıt stiline sahip olur",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Canlı Mini Sayfa Önizlemesi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = selectedTheme.backgroundColor,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .width(120.dp)
                            .height(156.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lc = selectedTheme.lineColor
                            val mc = selectedTheme.marginLineColor
                            val step = 11.dp.toPx()
                            when (selectedStyle) {
                                PaperStyle.BLANK -> Unit
                                PaperStyle.LINED -> {
                                    drawLine(mc, Offset(size.width * 0.16f, 0f), Offset(size.width * 0.16f, size.height), 1.2f)
                                    var y = step
                                    while (y < size.height) { drawLine(lc, Offset(0f, y), Offset(size.width, y), 1f); y += step }
                                }
                                PaperStyle.GRID, PaperStyle.ENGINEERING_GRID -> {
                                    var x = step
                                    while (x < size.width) { drawLine(lc, Offset(x, 0f), Offset(x, size.height), 0.9f); x += step }
                                    var y = step
                                    while (y < size.height) { drawLine(lc, Offset(0f, y), Offset(size.width, y), 0.9f); y += step }
                                }
                                PaperStyle.DOTTED -> {
                                    var x = step
                                    while (x < size.width) {
                                        var y = step
                                        while (y < size.height) { drawCircle(lc, 1.4f, Offset(x, y)); y += step }
                                        x += step
                                    }
                                }
                                PaperStyle.CORNELL -> {
                                    drawLine(mc, Offset(0f, size.height * 0.18f), Offset(size.width, size.height * 0.18f), 1.4f)
                                    drawLine(mc, Offset(size.width * 0.3f, size.height * 0.18f), Offset(size.width * 0.3f, size.height * 0.8f), 1.4f)
                                    drawLine(mc, Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.8f), 1.4f)
                                }
                                else -> {
                                    drawLine(mc, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.2f)
                                    var y = step * 1.4f
                                    while (y < size.height) { drawLine(lc, Offset(0f, y), Offset(size.width, y), 1f); y += step * 1.4f }
                                }
                            }
                        }
                    }
                }

                // Kağıt Rengi Seçimi (3 Renk: Beyaz, Krem, Siyah)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kağıt Rengi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PaperTheme.entries.forEach { theme ->
                            val sel = selectedTheme == theme
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    if (sel) 1.8.dp else 1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedTheme = theme }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(theme.backgroundColor)
                                            .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = theme.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Kağıt Şablonu
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kağıt Şablonu",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PaperStyle.PickerStyles.forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(style.label) }
                            )
                        }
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
                        onClick = { onConfirmAddPage(selectedStyle, selectedTheme) },
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Sayfa Ekle", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
