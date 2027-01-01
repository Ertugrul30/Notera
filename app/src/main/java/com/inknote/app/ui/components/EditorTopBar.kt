package com.inknote.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.R
import com.inknote.app.audio.AudioSyncState
import java.util.Locale

/**
 * Editör ekranı için Açık ve Koyu modlar arasında birebir yerleşimi koruyup
 * yalnızca renk paletini değiştiren ortak renk modeli.
 */
data class EditorChromeColors(
    val topBarBackground: Color,
    val toolbarBackground: Color,
    val toolbarBorder: Color,
    val toolbarContentPrimary: Color,
    val toolbarContentSecondary: Color,
    val toolbarActiveChip: Color,
    val toolbarAccent: Color,
    val borderColor: Color,
    val primaryAccent: Color,
    val activeChipBackground: Color,
    val contentPrimary: Color,
    val contentSecondary: Color
) {
    companion object {
        fun forMode(isDark: Boolean): EditorChromeColors = if (isDark) {
            EditorChromeColors(
                topBarBackground = Color(0xFF1E1F20),
                toolbarBackground = Color(0xFF282A2C),
                toolbarBorder = Color(0xFF3C4043),
                toolbarContentPrimary = Color(0xFFE3E3E3),
                toolbarContentSecondary = Color(0xFFC4C7C5),
                toolbarActiveChip = Color(0xFF004A77),
                toolbarAccent = Color(0xFFA8C7FA),
                borderColor = Color(0xFF3C4043),
                primaryAccent = Color(0xFFA8C7FA),
                activeChipBackground = Color(0xFF004A77),
                contentPrimary = Color(0xFFE3E3E3),
                contentSecondary = Color(0xFFC4C7C5)
            )
        } else {
            EditorChromeColors(
                topBarBackground = Color(0xFFF0F4F9),
                toolbarBackground = Color(0xFFFFFFFF),
                toolbarBorder = Color(0xFFDDE3EA),
                toolbarContentPrimary = Color(0xFF1F1F1F),
                toolbarContentSecondary = Color(0xFF444746),
                toolbarActiveChip = Color(0xFFD3E3FD),
                toolbarAccent = Color(0xFF0B57D0),
                borderColor = Color(0xFFDDE3EA),
                primaryAccent = Color(0xFF0B57D0),
                activeChipBackground = Color(0xFFD3E3FD),
                contentPrimary = Color(0xFF1F1F1F),
                contentSecondary = Color(0xFF444746)
            )
        }
    }
}

/**
 * Notera v1.1.0 Kompakt & Derli Toplu Editör Üst Barı:
 * - **Sol:** Geri/Kapat oku + düzenlenebilir Not Başlığı ve durum bilgisi.
 * - **Sağ:** Birleşik Geri Al / Yinele hapı + (aktifse) canlı kayıt göstergesi +
 *   Okuma Modu + Sayfa Ayarları + PDF/PNG Dışa Aktar + `⋯` Diğer Araçlar menüsü
 *   (Ses Kaydı, Katmanlar, Cetvel, Etiketler, Arama, Bölünmüş Ekran).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorTopBar(
    title: String,
    audioState: AudioSyncState,
    audioRecordingsCount: Int,
    isSaving: Boolean,
    isExportingPdf: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isSplitActive: Boolean = false,
    isSecondaryPane: Boolean = false,
    isRulerActive: Boolean = false,
    isReadingMode: Boolean = false,
    hasTags: Boolean = false,
    colors: EditorChromeColors,
    onBackClick: () -> Unit,
    onTitleClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onToggleRecordClick: () -> Unit,
    onLongPressRecordingsList: () -> Unit,
    onOpenLayersClick: () -> Unit,
    onOpenPageSettingsClick: () -> Unit,
    onToggleRulerClick: (() -> Unit)? = null,
    onToggleReadingModeClick: (() -> Unit)? = null,
    onOpenOutlineClick: (() -> Unit)? = null,
    onOpenDocumentScannerClick: (() -> Unit)? = null,
    onRunOcrClick: (() -> Unit)? = null,
    onOpenTagsClick: (() -> Unit)? = null,
    onOpenSearchClick: (() -> Unit)? = null,
    onToggleSplitClick: (() -> Unit)? = null,
    onExportPdfClick: () -> Unit,
    onExportPngClick: (() -> Unit)? = null,
    onExportTransparentPngClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(colors.topBarBackground, tween(300), label = "topBarBg")
    var exportMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val pillSurface = if (colors.topBarBackground == Color(0xFF1E1F20)) {
        Color(0xFF282A2C)
    } else {
        Color(0xFFFFFFFF)
    }

    Surface(
        color = bgColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // --- SOL TARAF: Geri / Kapat + Düzenlenebilir Başlık ---
                IconButton(onClick = onBackClick, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = if (isSecondaryPane) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (isSecondaryPane) stringResource(R.string.editor_close_split_pane) else stringResource(R.string.editor_back),
                        tint = colors.contentPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onTitleClick)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.contentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.editor_edit_title),
                            tint = colors.contentSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = when {
                            audioState.isRecording -> stringResource(
                                R.string.editor_status_recording,
                                formatTopBarTime(audioState.recordingElapsedMs)
                            )
                            audioState.isPlaying -> stringResource(
                                R.string.editor_status_playing,
                                formatTopBarTime(audioState.playbackPositionMs)
                            )
                            isReadingMode -> stringResource(R.string.editor_reading_mode)
                            isSaving -> stringResource(R.string.editor_saving)
                            else -> stringResource(R.string.editor_saved)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = when {
                            audioState.isRecording -> Color(0xFFDC2626)
                            isReadingMode -> colors.primaryAccent
                            else -> colors.contentSecondary
                        },
                        maxLines = 1
                    )
                }

                // --- SAĞ TARAF: Kompakt Gruplanmış Kontroller ---

                // Aktif ses kaydı varsa durdurma hapı doğrudan görünür
                if (audioState.isRecording) {
                    TopBarAudioRecordButton(
                        audioState = audioState,
                        recordingsCount = audioRecordingsCount,
                        iconTint = colors.contentPrimary,
                        onTapToggleRecord = onToggleRecordClick,
                        onLongPressOpenList = onLongPressRecordingsList
                    )
                }

                // 1. Birleşik Geri Al / Yinele Kapsülü
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = pillSurface,
                    border = BorderStroke(1.dp, colors.borderColor.copy(alpha = 0.7f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        TopBarIconButton(
                            enabled = canUndo,
                            tint = colors.contentPrimary,
                            onClick = onUndoClick
                        ) { tint ->
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = stringResource(R.string.action_undo),
                                tint = tint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(colors.borderColor.copy(alpha = 0.65f))
                        )
                        TopBarIconButton(
                            enabled = canRedo,
                            tint = colors.contentPrimary,
                            onClick = onRedoClick
                        ) { tint ->
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = stringResource(R.string.action_redo),
                                tint = tint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // 2. Okuma Modu + Sayfa Ayarları Kapsülü
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = pillSurface,
                    border = BorderStroke(1.dp, colors.borderColor.copy(alpha = 0.7f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        if (onToggleReadingModeClick != null) {
                            val readBg by animateColorAsState(
                                targetValue = if (isReadingMode) colors.activeChipBackground else Color.Transparent,
                                label = "readModeBg"
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(readBg)
                                    .clickable(onClick = onToggleReadingModeClick),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = if (isReadingMode) {
                                        stringResource(R.string.editor_reading_mode_off)
                                    } else {
                                        stringResource(R.string.editor_reading_mode)
                                    },
                                    tint = if (isReadingMode) colors.primaryAccent else colors.contentPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        TopBarIconButton(
                            enabled = true,
                            tint = colors.contentPrimary,
                            onClick = onOpenPageSettingsClick
                        ) { tint ->
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.page_settings_title),
                                tint = tint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // 3. PDF / PNG Dışa Aktar
                if (isExportingPdf) {
                    Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.primaryAccent
                        )
                    }
                } else {
                    Box {
                        TopBarIconButton(
                            enabled = true,
                            tint = colors.primaryAccent,
                            onClick = {
                                if (onExportPngClick != null || onExportTransparentPngClick != null) {
                                    exportMenuExpanded = true
                                } else {
                                    onExportPdfClick()
                                }
                            }
                        ) { tint ->
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = stringResource(R.string.editor_export_pdf),
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = exportMenuExpanded,
                            onDismissRequest = { exportMenuExpanded = false },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_share_pdf)) },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    exportMenuExpanded = false
                                    onExportPdfClick()
                                }
                            )
                            if (onExportPngClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.editor_export_png_paper)) },
                                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                    onClick = {
                                        exportMenuExpanded = false
                                        onExportPngClick()
                                    }
                                )
                            }
                            if (onExportTransparentPngClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.editor_export_png_transparent)) },
                                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                    onClick = {
                                        exportMenuExpanded = false
                                        onExportTransparentPngClick()
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. Diğer Araçlar Açılır Menüsü (⋯)
                Box {
                    val hasActiveExtra = isRulerActive || isSplitActive || hasTags || audioRecordingsCount > 0
                    Box(contentAlignment = Alignment.Center) {
                        TopBarIconButton(
                            enabled = true,
                            tint = colors.contentPrimary,
                            onClick = { moreMenuExpanded = true }
                        ) { tint ->
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.editor_more_tools),
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (hasActiveExtra) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-6).dp, y = 6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryAccent)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_layers)) },
                            leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                onOpenLayersClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (audioState.isRecording) {
                                        stringResource(R.string.editor_stop_recording)
                                    } else {
                                        stringResource(R.string.editor_start_recording)
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (audioState.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = if (audioState.isRecording) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onToggleRecordClick()
                            }
                        )
                        if (audioRecordingsCount > 0) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_recordings_count, audioRecordingsCount)) },
                                leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onLongPressRecordingsList()
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        if (onToggleRulerClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_virtual_ruler)) },
                                leadingIcon = { Icon(Icons.Rounded.Straighten, contentDescription = null) },
                                trailingIcon = if (isRulerActive) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    moreMenuExpanded = false
                                    onToggleRulerClick()
                                }
                            )
                        }
                        if (onOpenSearchClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_search_in_note)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenSearchClick()
                                }
                            )
                        }
                        if (onOpenOutlineClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_outline)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenOutlineClick()
                                }
                            )
                        }
                        if (onOpenDocumentScannerClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_scan_document)) },
                                leadingIcon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenDocumentScannerClick()
                                }
                            )
                        }
                        if (onRunOcrClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_ocr)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.TextSnippet, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onRunOcrClick()
                                }
                            )
                        }
                        if (onOpenTagsClick != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_tags)) },
                                leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) },
                                trailingIcon = if (hasTags) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenTagsClick()
                                }
                            )
                        }
                        if (onToggleSplitClick != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isSplitActive) {
                                            stringResource(R.string.editor_manage_split_screen)
                                        } else {
                                            stringResource(R.string.editor_split_screen)
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.VerticalSplit, contentDescription = null) },
                                trailingIcon = if (isSplitActive) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    moreMenuExpanded = false
                                    onToggleSplitClick()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.8.dp,
                color = colors.borderColor.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun TopBarIconButton(
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val animatedTint by animateColorAsState(
        targetValue = if (enabled) tint else tint.copy(alpha = 0.28f),
        label = "topBarIconTint"
    )
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(36.dp)
    ) {
        icon(animatedTint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopBarAudioRecordButton(
    audioState: AudioSyncState,
    recordingsCount: Int,
    iconTint: Color,
    onTapToggleRecord: () -> Unit,
    onLongPressOpenList: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRecording = audioState.isRecording
    val stopRecordingDescription = stringResource(R.string.editor_stop_recording)
    val audioRecordLongPressDescription = stringResource(R.string.editor_audio_record_long_press)

    val infinite = rememberInfiniteTransition(label = "topRecPulse")
    val dotAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "topRecDotAlpha"
    )

    val pillColor by animateColorAsState(
        targetValue = if (isRecording) Color(0xFFDC2626) else Color.Transparent,
        label = "topRecPillBg"
    )

    Box(
        modifier = Modifier
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(pillColor)
            .combinedClickable(
                onClick = onTapToggleRecord,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPressOpenList()
                }
            )
            .padding(horizontal = if (isRecording) 10.dp else 8.dp)
            .semantics {
                contentDescription = if (isRecording) stopRecordingDescription else audioRecordLongPressDescription
            },
        contentAlignment = Alignment.Center
    ) {
        if (isRecording) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Text(
                    text = formatTopBarTime(audioState.recordingElapsedMs),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.editor_stop),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.editor_audio_recording),
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                if (recordingsCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDC2626))
                    )
                }
            }
        }
    }
}

private fun formatTopBarTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
