package com.inknote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inknote.app.audio.AudioSyncState
import com.inknote.app.model.AudioRecordingItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mikrofon butonuna basılı tutulduğunda (Long-Press) açılan Ses Kayıtları Listesi:
 * - Oynat/Duraklat, İlerleme Çubuğu (SeekBar), Oynatma Hızı (`1.0x`, `1.5x`, `2.0x`),
 * - Yeniden Adlandır, Sil ve "Yazıya Dokunarak Dinle" modu anahtarı.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioRecordingsSheet(
    recordings: List<AudioRecordingItem>,
    audioState: AudioSyncState,
    isAudioListenMode: Boolean,
    onTogglePlay: (AudioRecordingItem) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onRename: (id: String, newTitle: String) -> Unit,
    onDelete: (String) -> Unit,
    onToggleListenMode: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renamingItem by remember { mutableStateOf<AudioRecordingItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Ses Kayıtları (${recordings.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (recordings.isNotEmpty()) {
                    FilterChip(
                        selected = isAudioListenMode,
                        onClick = onToggleListenMode,
                        leadingIcon = {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Yazıya Dokun", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (recordings.isEmpty()) {
                Text(
                    text = "Bu notta henüz ses kaydı yok. Araç çubuğundaki mikrofon simgesine dokunarak ses kaydı başlatabilirsiniz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(recordings, key = { it.id }) { item ->
                        val isThisPlaying = audioState.isPlaying && audioState.activeAudioFilePath == item.filePath
                        val formattedDate = remember(item.createdAt) {
                            SimpleDateFormat("d MMM, HH:mm", Locale("tr", "TR")).format(Date(item.createdAt))
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isThisPlaying) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isThisPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        IconButton(
                                            onClick = { onTogglePlay(item) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isThisPlaying) "Duraklat" else "Oynat",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "$formattedDate · ${formatDuration(item.durationMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = onCycleSpeed) {
                                            Text(
                                                text = "${audioState.playbackSpeed}x",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(onClick = { renamingItem = item }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Yeniden Adlandır", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDelete(item.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Aktif çalan kayıt için canlı SeekBar
                                if (isThisPlaying) {
                                    val totalMs = audioState.playbackDurationMs.coerceAtLeast(1L)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(audioState.playbackPositionMs),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Slider(
                                            value = audioState.playbackPositionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                                            onValueChange = { onSeekTo(it.toLong()) },
                                            valueRange = 0f..totalMs.toFloat(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatDuration(totalMs),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingItem?.let { item ->
        var text by remember(item.id) { mutableStateOf(item.title) }
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            title = { Text("Kaydı Yeniden Adlandır") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(item.id, text)
                    renamingItem = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) { Text("Vazgeç") }
            }
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
}
