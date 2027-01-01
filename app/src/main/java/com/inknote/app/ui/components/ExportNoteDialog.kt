package com.inknote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class NoteExportFormat(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    STANDARD_PDF(
        title = "Standart PDF",
        subtitle = "Diğer PDF uygulamalarıyla uyumlu, düzenlenebilir standart vektör format",
        icon = Icons.Rounded.PictureAsPdf
    ),
    IMAGE_PDF(
        title = "Görsel PDF (Image PDF)",
        subtitle = "Yüksek görüntü kalitesini ve tüm efektleri birebir koruyan görsel tabanlı PDF",
        icon = Icons.Rounded.Description
    ),
    IMAGES(
        title = "Görseller (PNG)",
        subtitle = "Sayfaları tek tek yüksek kaliteli PNG görsel olarak dışa aktarır",
        icon = Icons.Rounded.Image
    ),
    NOTERA_PROJECT(
        title = "Notera Dosyası (.notera)",
        subtitle = "Tüm katmanlar ve çizimler yeniden düzenlenebilir özel proje/yedek formatı",
        icon = Icons.Rounded.FolderZip
    ),
    OPEN_NOTE_JSON(
        title = "Açık Not (.ink.json)",
        subtitle = "Sürümlü, insan-okur açık JSON formatı; Locus ve diğer araçlarla taşınabilir",
        icon = Icons.Rounded.Description
    )
}

data class ExportNoteConfig(
    val fileName: String,
    val format: NoteExportFormat,
    val allPages: Boolean,
    val startPage: Int,
    val endPage: Int
)

/**
 * Google Material Design 3 Gelişmiş Dışa Aktarma Penceresi:
 * - Dosya adı düzenleme
 * - 5 dışa aktarma formatı (Standart PDF, Görsel PDF, Görseller, .notera Proje Dosyası, .ink.json Açık Not)
 * - Sayfa aralığı seçimi (Tüm Sayfalar veya Özel Aralık)
 */
@Composable
fun ExportNoteDialog(
    initialTitle: String,
    totalPages: Int,
    onConfirmExport: (ExportNoteConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val safeTotal = totalPages.coerceAtLeast(1)
    var fileName by remember { mutableStateOf(initialTitle.ifBlank { "Notera_Notu" }) }
    var selectedFormat by remember { mutableStateOf(NoteExportFormat.STANDARD_PDF) }
    var allPages by remember { mutableStateOf(true) }
    var startPageText by remember { mutableStateOf("1") }
    var endPageText by remember { mutableStateOf(safeTotal.toString()) }

    val parsedStart = (startPageText.toIntOrNull() ?: 1).coerceIn(1, safeTotal)
    val parsedEnd = (endPageText.toIntOrNull() ?: safeTotal).coerceIn(parsedStart, safeTotal)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.9f)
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
                        text = "Dosyayı Dışa Aktar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Formatı, dosya adını ve sayfa aralığını seçin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 1. Dosya Adı
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Dosya Adı") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // 2. Format Seçimi
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Dışa Aktarma Biçimi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NoteExportFormat.entries.forEach { fmt ->
                        val selected = selectedFormat == fmt
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (selected) 1.8.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(role = Role.RadioButton) { selectedFormat = fmt }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedFormat = fmt }
                                )
                                Icon(
                                    imageVector = fmt.icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fmt.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = fmt.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Sayfa Aralığı (Çoklu sayfa ve tam proje dışa aktarımları dışındaki formatlar için)
                if (safeTotal > 1 &&
                    selectedFormat != NoteExportFormat.NOTERA_PROJECT &&
                    selectedFormat != NoteExportFormat.OPEN_NOTE_JSON
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Sayfa Aralığı (Toplam $safeTotal sayfa)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = allPages,
                                onClick = { allPages = true },
                                label = { Text("Tüm Sayfalar") }
                            )
                            FilterChip(
                                selected = !allPages,
                                onClick = { allPages = false },
                                label = { Text("Özel Aralık") }
                            )
                        }
                        if (!allPages) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = startPageText,
                                    onValueChange = { s -> startPageText = s.filter(Char::isDigit).take(4) },
                                    label = { Text("Başlangıç") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Text("–", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(
                                    value = endPageText,
                                    onValueChange = { s -> endPageText = s.filter(Char::isDigit).take(4) },
                                    label = { Text("Bitiş") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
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
                        onClick = {
                            onConfirmExport(
                                ExportNoteConfig(
                                    fileName = fileName.trim().ifBlank { initialTitle.ifBlank { "Notera_Notu" } },
                                    format = selectedFormat,
                                    allPages = allPages,
                                    startPage = parsedStart,
                                    endPage = parsedEnd
                                )
                            )
                        },
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Dışa Aktar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
