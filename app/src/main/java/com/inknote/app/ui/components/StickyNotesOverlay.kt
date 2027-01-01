package com.inknote.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.data.preferences.NoteStickyNote
import com.inknote.app.model.CanvasTransformState
import kotlin.math.roundToInt

/**
 * Sayfanın herhangi bir noktasına tutturulabilen, sürüklenebilen,
 * açılıp kapanabilen (pin) Google Keep tarzı renkli yapışkan not katmanı.
 */
@Composable
fun StickyNotesOverlay(
    stickyNotes: List<NoteStickyNote>,
    transform: CanvasTransformState,
    onMove: (id: String, deltaWorldX: Float, deltaWorldY: Float) -> Unit,
    onMoveFinished: () -> Unit = {},
    onToggleCollapsed: (id: String) -> Unit,
    onCycleColor: (id: String) -> Unit,
    onEdit: (NoteStickyNote) -> Unit,
    onDelete: (id: String) -> Unit,
    isInteractionDisabled: Boolean = false,
    isReadOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (stickyNotes.isEmpty()) return
    val currentScale by rememberUpdatedState(transform.scale)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnMoveFinished by rememberUpdatedState(onMoveFinished)

    Box(modifier = modifier.fillMaxSize()) {
        stickyNotes.forEach { note ->
            val screenPos = transform.worldToScreen(Offset(note.x, note.y))
            val bgColor = remember(note.colorHex) {
                runCatching { Color(android.graphics.Color.parseColor(note.colorHex)) }
                    .getOrDefault(Color(0xFFFFF9C4))
            }
            val darkInk = Color(0xFF1F1F1F)
            val noteScale = transform.scale.coerceAtLeast(0.15f)

            if (note.isCollapsed) {
                // Küçültülmüş (Pin) modu: Sayfayla 1:1 sabit ölçeklenir, oran bozulmaz
                Surface(
                    shape = CircleShape,
                    color = bgColor,
                    shadowElevation = 5.dp,
                    border = BorderStroke(1.2.dp, Color.Black.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .offset { IntOffset(screenPos.x.roundToInt(), screenPos.y.roundToInt()) }
                        .graphicsLayer {
                            scaleX = noteScale
                            scaleY = noteScale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .size(40.dp)
                        .then(
                            when {
                                isInteractionDisabled -> Modifier
                                isReadOnly -> Modifier.clickable { onToggleCollapsed(note.id) }
                                else -> Modifier
                                    .pointerInput(note.id) {
                                        detectDragGestures(
                                            onDragEnd = { latestOnMoveFinished() },
                                            onDragCancel = { latestOnMoveFinished() }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            latestOnMove(note.id, dragAmount.x, dragAmount.y)
                                        }
                                    }
                                    .clickable { onToggleCollapsed(note.id) }
                            }
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                            contentDescription = "Yapışkan Notu Aç",
                            tint = darkInk.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                // Genişletilmiş Yapışkan Not Kartı: Sabit fiziksel ölçüler + sayfayla 1:1 kilitli ölçek!
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .offset { IntOffset(screenPos.x.roundToInt(), screenPos.y.roundToInt()) }
                        .graphicsLayer {
                            scaleX = noteScale
                            scaleY = noteScale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .width(196.dp)
                        .heightIn(min = 124.dp, max = 220.dp)
                        .then(
                            if (!isInteractionDisabled && !isReadOnly) {
                                Modifier.pointerInput(note.id) {
                                    detectDragGestures(
                                        onDragEnd = { latestOnMoveFinished() },
                                        onDragCancel = { latestOnMoveFinished() }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        latestOnMove(note.id, dragAmount.x, dragAmount.y)
                                    }
                                }
                            } else Modifier
                        )
                ) {
                    Column {
                        // Üst kontrol şeridi (Okuma modunda yalnızca Küçült butonu görünür)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.06f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (!isReadOnly) {
                                    IconButton(
                                        onClick = { onCycleColor(note.id) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Palette,
                                            contentDescription = "Rengi Değiştir",
                                            tint = darkInk.copy(alpha = 0.72f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleCollapsed(note.id) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.UnfoldLess,
                                        contentDescription = "Küçült",
                                        tint = darkInk.copy(alpha = 0.72f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (!isReadOnly) {
                                IconButton(
                                    onClick = { onDelete(note.id) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Sil",
                                        tint = Color(0xFFB3261E),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // Metin gövdesi (Okuma modunda yalnızca okunur, düzenleme açılmaz)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isReadOnly && !isInteractionDisabled) Modifier.clickable { onEdit(note) } else Modifier)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = note.text.ifBlank { "Not yazmak için dokun..." },
                                color = if (note.text.isBlank()) darkInk.copy(alpha = 0.45f) else darkInk,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StickyNoteEditDialog(
    note: NoteStickyNote,
    onSave: (text: String, colorHex: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(note.id) { mutableStateOf(note.text) }
    var colorHex by remember(note.id) { mutableStateOf(note.colorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.StickyNote2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Yapışkan Not", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Kısa hatırlatma, formül veya not...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NoteStickyNote.PaletteHexes.forEach { hex ->
                        val col = remember(hex) { Color(android.graphics.Color.parseColor(hex)) }
                        val selected = hex.equals(colorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim(), colorHex) },
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteTagsDialog(
    currentTags: List<String>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val presetTags = listOf("vize", "final", "önemli", "ödev", "özet", "toplantı")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Not Etiketleri (#Tags)", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Yeni etiket (ör. fizik)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                onAddTag(input)
                                input = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Etiket Ekle", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if (currentTags.isNotEmpty()) {
                    Text("Ekli Etiketler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        currentTags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveTag(tag) },
                                label = { Text("#$tag") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Kaldır", modifier = Modifier.size(15.dp))
                                }
                            )
                        }
                    }
                }

                Text("Hızlı Etiketler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    presetTags.filterNot { it in currentTags }.forEach { preset ->
                        AssistChip(
                            onClick = { onAddTag(preset) },
                            label = { Text("#$preset") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tamam") }
        }
    )
}
