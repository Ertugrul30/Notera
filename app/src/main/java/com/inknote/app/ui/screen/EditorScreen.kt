package com.inknote.app.ui.screen

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inknote.app.MainActivity
import com.inknote.app.R
import com.inknote.app.audio.PageTurnSoundPlayer
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.preferences.NoteStickyNote
import com.inknote.app.data.preferences.SettingsDataStore
import com.inknote.app.data.preferences.ToolbarDockEdge
import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.model.PenType
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.ToolbarDockPosition
import com.inknote.app.viewmodel.DrawingUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.inknote.app.ui.components.InkTipPenIcon
import com.inknote.app.ui.components.InteractiveBookPageTurnOverlay
import com.inknote.app.ui.components.NoteTagsDialog
import com.inknote.app.ui.components.StickyNoteEditDialog
import com.inknote.app.ui.components.StickyNotesOverlay
import com.inknote.app.ui.components.VirtualRulerOverlay
import com.inknote.app.ui.components.VirtualRulerState
import androidx.compose.ui.unit.sp
import com.inknote.app.model.PaperTheme
import kotlinx.coroutines.launch
import com.inknote.app.ui.canvas.CanvasContentState
import com.inknote.app.ui.canvas.CanvasInteractions
import com.inknote.app.ui.canvas.CanvasPaperConfig
import com.inknote.app.ui.canvas.CanvasToolConfig
import com.inknote.app.ui.canvas.DrawingCanvas
import com.inknote.app.ui.components.AudioRecordingsSheet
import com.inknote.app.ui.components.ClearConfirmDialog
import com.inknote.app.ui.components.ColorPickerDialog
import com.inknote.app.ui.components.ConvertedTextLayer
import com.inknote.app.ui.components.EditTextBlockDialog
import com.inknote.app.ui.components.EditorChromeColors
import com.inknote.app.ui.components.EditorTopBar
import com.inknote.app.ui.components.FloatingEditorToolbar
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.drawscope.withTransform
import com.inknote.app.ui.canvas.drawStudyTape
import com.inknote.app.ui.components.LassoOverlay
import com.inknote.app.ui.components.LayersSheet
import com.inknote.app.ui.components.ModelStatusBanner
import com.inknote.app.ui.components.NoteImageOverlay
import com.inknote.app.ui.components.PageSettingsSheet
import com.inknote.app.ui.components.PageThumbnailsSheet
import com.inknote.app.ui.components.ShapeSelectionOverlay
import com.inknote.app.ui.components.StickerBottomSheet
import com.inknote.app.ui.components.StickerOverlay
import com.inknote.app.ui.theme.KalemtiTheme
import com.inknote.app.viewmodel.DrawingViewModel
import kotlin.math.roundToInt

/**
 * Uygulama içi İkiye Bölünmüş Ekran (Split-Screen) destekli Editör kapsayıcısı:
 * - Tek ekranda normal editör açılır.
 * - Üst bardaki Bölünmüş Ekran (`VerticalSplit`) butonuna dokununca başka bir notu veya yeni boş notu
 *   hemen yan ekranda açabilir, ya da Android tablet çoklu penceresinde ikinci bir Notera penceresi başlatabilirsin.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitEditorHost(
    primaryNoteId: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { NoteRepository(context.applicationContext) }
    val allNotes by repository.observeAllNotes().collectAsStateWithLifecycle(initialValue = emptyList())

    var openTabIds by remember(primaryNoteId) { mutableStateOf(listOf(primaryNoteId)) }
    var activeTabId by remember(primaryNoteId) { mutableStateOf(primaryNoteId) }
    var showTabPicker by remember { mutableStateOf(false) }
    var secondaryNoteId by remember { mutableStateOf<String?>(null) }
    var showSplitPicker by remember { mutableStateOf(false) }
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var hostWidthPx by remember { mutableFloatStateOf(1200f) }

    val noteTitlesById = remember(allNotes) { allNotes.associate { it.id to it.title } }
    val openTabs = remember(openTabIds, noteTitlesById) {
        openTabIds.map { id ->
            com.inknote.app.ui.components.OpenNoteTab(
                noteId = id,
                title = noteTitlesById[id] ?: "Not"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { if (it.width > 0) hostWidthPx = it.width.toFloat() }
    ) {
        // Çoklu Not Sekmeleri (Tabbed Notes) + Tek Tık Bölünmüş Ekran
        com.inknote.app.ui.components.EditorTabsBar(
            tabs = openTabs,
            activeNoteId = activeTabId,
            isSplitActive = secondaryNoteId != null,
            onSelectTab = { activeTabId = it },
            onCloseTab = { closingId ->
                if (openTabIds.size > 1) {
                    val remaining = openTabIds.filterNot { it == closingId }
                    openTabIds = remaining
                    if (activeTabId == closingId) {
                        activeTabId = remaining.last()
                    }
                }
            },
            onAddTabClick = { showTabPicker = true },
            onToggleSplitClick = {
                if (secondaryNoteId != null) {
                    secondaryNoteId = null
                } else {
                    showSplitPicker = true
                }
            }
        )

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val leftWeight = if (secondaryNoteId != null) splitRatio.coerceIn(0.30f, 0.70f) else 1f
            Box(modifier = Modifier.weight(leftWeight).fillMaxHeight()) {
                key(activeTabId) {
                    EditorScreen(
                        noteId = activeTabId,
                        paneKey = "primary_$activeTabId",
                        isSplitActive = secondaryNoteId != null,
                        isSecondaryPane = false,
                        onToggleSplit = {
                            if (secondaryNoteId != null) {
                                secondaryNoteId = null
                            } else {
                                showSplitPicker = true
                            }
                        },
                        onNavigateBack = onNavigateBack
                    )
                }
            }

            val rightId = secondaryNoteId
            if (rightId != null) {
                // Sürüklenebilir Bölünmüş Ekran Ayırıcı Tutamaç
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaFrac = dragAmount / hostWidthPx.coerceAtLeast(300f)
                                splitRatio = (splitRatio + deltaFrac).coerceIn(0.30f, 0.70f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    )
                }
                Box(modifier = Modifier.weight((1f - leftWeight).coerceAtLeast(0.30f)).fillMaxHeight()) {
                    key(rightId) {
                        EditorScreen(
                            noteId = rightId,
                            paneKey = "secondary_$rightId",
                            isSplitActive = true,
                            isSecondaryPane = true,
                            onToggleSplit = { showSplitPicker = true },
                            onNavigateBack = { secondaryNoteId = null }
                        )
                    }
                }
            }
        }
    }

    if (showTabPicker) {
        AlertDialog(
            onDismissRequest = { showTabPicker = false },
            title = { Text(stringResource(R.string.editor_open_in_new_tab)) },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(allNotes.filterNot { it.id in openTabIds || it.id == secondaryNoteId }, key = { it.id }) { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    openTabIds = openTabIds + note.id
                                    activeTabId = note.id
                                    showTabPicker = false
                                }
                        ) {
                            Text(
                                text = note.title.ifBlank { "Adsız Not" },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val created = repository.createNewNote(null)
                        openTabIds = openTabIds + created.id
                        activeTabId = created.id
                        showTabPicker = false
                    }
                }) {
                    Text(stringResource(R.string.editor_new_blank_note_plus))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTabPicker = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showSplitPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSplitPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bölünmüş Ekran (Yan Yana Not)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            showSplitPicker = false
                            scope.launch {
                                val created = repository.createNewNote(
                                    notebookId = null,
                                    pageFormat = PageFormat.A4_PORTRAIT,
                                    paperStyle = PaperStyle.GRID,
                                    paperTheme = PaperTheme.CLASSIC_WHITE
                                )
                                secondaryNoteId = created.id
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_open_new_note), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            showSplitPicker = false
                            val intent = Intent(context, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                                )
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_new_window), maxLines = 1)
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Veya Mevcut Bir Notu Yan Ekranda Aç",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val candidates = allNotes.filter { it.id != activeTabId }
                    items(candidates, key = { it.id }) { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    secondaryNoteId = note.id
                                    showSplitPicker = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/**
 * Modern, ferah, Açık ve Koyu modlar arasında birebir yerleşim
 * bütünlüğü sunan Notera Not Editörü Ekranı.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(
    noteId: String,
    onNavigateBack: () -> Unit,
    paneKey: String = "editor_$noteId",
    isSplitActive: Boolean = false,
    isSecondaryPane: Boolean = false,
    onToggleSplit: (() -> Unit)? = null,
    viewModel: DrawingViewModel = viewModel(key = paneKey)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current.density

    LaunchedEffect(noteId) {
        viewModel.loadNote(noteId)
    }

    BackHandler {
        viewModel.flushSaveAndNavigateBack(onNavigateBack)
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCustomFont(uri)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleAudioRecording()
    }

    val isAppDark = KalemtiTheme.colors.isDark
    val isDarkChrome = uiState.paperTheme.isDark || isAppDark
    val chromeColors = remember(isDarkChrome) { EditorChromeColors.forMode(isDarkChrome) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDarkChrome
            controller.isAppearanceLightNavigationBars = !isDarkChrome
        }
    }

    LaunchedEffect(paneKey) {
        viewModel.attachPaneKey(paneKey)
        com.inknote.app.ui.canvas.StylusButtonBus.activePaneKey = paneKey
    }

    val isOverlayInteractionDisabled = uiState.activeTool == DrawingTool.ERASER ||
        uiState.activeTool == DrawingTool.LASSO ||
        uiState.activeTool == DrawingTool.SHAPE ||
        uiState.activeTool == DrawingTool.TAPE ||
        uiState.selectedPenType == PenType.LASER ||
        uiState.isReadingMode
    val isTapePriorityTapAllowed = uiState.activeTool != DrawingTool.ERASER &&
        uiState.activeTool != DrawingTool.LASSO &&
        uiState.activeTool != DrawingTool.SHAPE &&
        uiState.activeTool != DrawingTool.TAPE &&
        uiState.selectedPenType != PenType.LASER
    val currentTapesForTap by rememberUpdatedState(uiState.tapes)
    val currentLayersForTap by rememberUpdatedState(uiState.layers)
    val currentTapeTapAllowed by rememberUpdatedState(isTapePriorityTapAllowed)
    val currentReadingModeForTap by rememberUpdatedState(uiState.isReadingMode)
    var rulerState by remember { mutableStateOf(VirtualRulerState()) }
    var showInNoteSearch by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAddCustomPageDialog by remember { mutableStateOf(false) }
    var editingStickyNote by remember { mutableStateOf<NoteStickyNote?>(null) }
    var revealedLockedImageId by remember { mutableStateOf<String?>(null) }
    var liveLassoTransform by remember { mutableStateOf<com.inknote.app.ui.components.LassoLiveTransform?>(null) }
    LaunchedEffect(revealedLockedImageId) {
        if (revealedLockedImageId != null) {
            kotlinx.coroutines.delay(3500L)
            revealedLockedImageId = null
        }
    }
    val settingsStore = remember(context) { SettingsDataStore(context.applicationContext) }
    val persistedToolbarPrefs by remember(settingsStore) {
        settingsStore.settingsFlow
            .map { it.toolbarDockEdge to it.toolbarCollapsed }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = ToolbarDockEdge.fromToolbarDockPosition(uiState.toolbarDockPosition) to false
    )
    var activeDockEdge by remember { mutableStateOf(persistedToolbarPrefs.first) }
    var isToolbarCollapsed by remember { mutableStateOf(persistedToolbarPrefs.second) }
    LaunchedEffect(persistedToolbarPrefs) {
        activeDockEdge = persistedToolbarPrefs.first
        isToolbarCollapsed = persistedToolbarPrefs.second
    }

    var canvasBoxWidthPx by remember { mutableStateOf(1080f) }
    var canvasBoxHeightPx by remember { mutableStateOf(1400f) }
    var toolbarWidthPx by remember { mutableStateOf(520f) }
    var toolbarHeightPx by remember { mutableStateOf(54f) }
    var isDraggingToolbarDock by remember { mutableStateOf(false) }
    var liveToolbarPos by remember { mutableStateOf(Offset.Zero) }
    var hoveredSnapEdge by remember { mutableStateOf(activeDockEdge) }
    val toolbarDragHaptic = LocalHapticFeedback.current
    val bookTurnAnim = remember { Animatable(0f) }
    val editorScope = rememberCoroutineScope()

    // Çoklu sayfa (A4 / 16:9) modunda mevcut görünür sayfa numarası (1 tabanlı)
    // distinctUntilChanged sayesinde sadece sayfa numarası değiştiğinde emit eder (zoom/pan'de 0 recomposition)
    val currentPageNumber by remember(viewModel, uiState.pageFormat, uiState.pageCount) {
        viewModel.transformFlow
            .map { tf ->
                if (!uiState.pageFormat.isBounded) 1
                else {
                    val stride = uiState.pageFormat.pageHeight + PageFormat.PAGE_GAP
                    val topWorldY = (-tf.offsetY / tf.scale).coerceAtLeast(0f)
                    ((topWorldY / stride).roundToInt() + 1).coerceIn(1, uiState.pageCount.coerceAtLeast(1))
                }
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = 1)

    fun commitBookPageTurn(targetIdx: Int, fromLiveGesture: Boolean) {
        val clamped = targetIdx.coerceIn(0, (uiState.pageCount - 1).coerceAtLeast(0))
        val currentIdx = (currentPageNumber - 1).coerceAtLeast(0)
        if (clamped == currentIdx) {
            editorScope.launch {
                bookTurnAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            }
            return
        }
        if (uiState.pageScrollDirection == PageScrollDirection.HORIZONTAL_PAGED ||
            uiState.pageScrollDirection == PageScrollDirection.HORIZONTAL_CONTINUOUS
        ) {
            val targetProgress = if (clamped > currentIdx) -1f else 1f
            if (uiState.pageTurnSoundEnabled) {
                PageTurnSoundPlayer.play()
            }
            editorScope.launch {
                bookTurnAnim.animateTo(
                    targetValue = targetProgress,
                    animationSpec = tween(
                        durationMillis = if (fromLiveGesture) 220 else 340,
                        easing = FastOutSlowInEasing
                    )
                )
                viewModel.jumpToPage(clamped)
                bookTurnAnim.snapTo(0f)
            }
        } else {
            viewModel.jumpToPage(clamped)
        }
    }

    fun navigateToPageWithEffect(targetIdx: Int) {
        commitBookPageTurn(targetIdx, fromLiveGesture = false)
    }

    var showOutlineSheet by remember { mutableStateOf(false) }
    var ocrResultText by remember { mutableStateOf<String?>(null) }
    val docScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val scanResult = com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
            scanResult?.pages?.forEach { page ->
                viewModel.insertImageFromUri(page.imageUri)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Minimal, tek satırlı Üst Bar (Açık & Koyu modda birebir yerleşim)
        EditorTopBar(
            title = uiState.noteTitle,
            audioState = uiState.audioState,
            audioRecordingsCount = uiState.audioRecordings.size,
            isSaving = uiState.isSaving,
            isExportingPdf = uiState.isExportingPdf,
            canUndo = uiState.canUndo,
            canRedo = uiState.canRedo,
            isSplitActive = isSplitActive,
            isSecondaryPane = isSecondaryPane,
            isRulerActive = rulerState.isVisible,
            isReadingMode = uiState.isReadingMode,
            hasTags = uiState.noteTags.isNotEmpty(),
            colors = chromeColors,
            onBackClick = { viewModel.flushSaveAndNavigateBack(onNavigateBack) },
            onTitleClick = viewModel::openRenameNoteDialog,
            onUndoClick = viewModel::undo,
            onRedoClick = viewModel::redo,
            onToggleRecordClick = {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    viewModel.toggleAudioRecording()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onLongPressRecordingsList = viewModel::openAudioRecordingsSheet,
            onOpenLayersClick = viewModel::openLayersSheet,
            onOpenPageSettingsClick = viewModel::openPageSettings,
            onToggleRulerClick = { rulerState = rulerState.copy(isVisible = !rulerState.isVisible) },
            onToggleReadingModeClick = viewModel::toggleReadingMode,
            onOpenOutlineClick = { showOutlineSheet = true },
            onOpenDocumentScannerClick = {
                val act = context as? Activity
                if (act != null) {
                    val scanner = com.inknote.app.recognition.DocumentScanOcrManager.createDocumentScanner()
                    scanner.getStartScanIntent(act)
                        .addOnSuccessListener { intentSender ->
                            docScannerLauncher.launch(
                                androidx.activity.result.IntentSenderRequest.Builder(intentSender).build()
                            )
                        }
                }
            },
            onRunOcrClick = {
                val targetImagePath = uiState.images.firstOrNull { it.id == uiState.selectedImageId }?.filePath
                    ?: uiState.images.lastOrNull()?.filePath
                    ?: uiState.backgroundImages.firstOrNull { it.pageIndex == (currentPageNumber - 1).coerceAtLeast(0) }?.imagePath
                    ?: uiState.backgroundImages.firstOrNull()?.imagePath
                if (targetImagePath != null) {
                    editorScope.launch {
                        val res = com.inknote.app.recognition.DocumentScanOcrManager.recognizeTextFromFile(context, targetImagePath)
                        res.onSuccess { text ->
                            ocrResultText = text.ifBlank { "Görselde okunabilir metin bulunamadı." }
                        }.onFailure {
                            ocrResultText = "OCR başlatılamadı: ${it.localizedMessage ?: "Bilinmeyen hata"}"
                        }
                    }
                } else {
                    ocrResultText = "OCR için önce nota bir fotoğraf veya PDF sayfası ekleyin."
                }
            },
            onOpenTagsClick = { showTagsDialog = true },
            onOpenSearchClick = { showInNoteSearch = true },
            onToggleSplitClick = null,
            onExportPdfClick = { showExportDialog = true },
            onExportPngClick = null,
            onExportTransparentPngClick = null
        )

        // 2. Üst barın hemen altından ekranın en altına kadar kesintisiz Tam Ekran Tuval Alanı
        // .clipToBounds() sayesinde kağıt hiçbir zaman üstteki siyah EditorTopBar'ın üzerine taşmaz!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .pointerInput(paneKey) {
                    // 1. Kalem tuşlarını yalnızca dokunulan aktif panele yönlendir
                    // 2. Çalışma Bandı (Tape) dokunmalarını alttaki metin/fotoğraf/çıkartma katmanlarından ÖNCE yakala
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val down = downEvent.changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                            com.inknote.app.ui.canvas.StylusButtonBus.activePaneKey = paneKey

                            val tapes = currentTapesForTap
                            val canTapTape = tapes.isNotEmpty() &&
                                currentTapeTapAllowed &&
                                (down.type != androidx.compose.ui.input.pointer.PointerType.Stylus || currentReadingModeForTap)
                            if (!canTapTape) continue

                            val worldDown = viewModel.transformFlow.value.screenToWorld(down.position)
                            val visibleLayerIds = currentLayersForTap.filter { it.isVisible }.mapTo(HashSet()) { it.id }
                            val hitsTape = tapes.any { t ->
                                (visibleLayerIds.isEmpty() || t.layerId in visibleLayerIds) &&
                                    t.hitTest(worldDown.x, worldDown.y)
                            }
                            if (!hitsTape) continue

                            val downId = down.id
                            val downPos = down.position
                            val slopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
                            var movedTooMuch = false
                            while (true) {
                                val nextEvent = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                if (nextEvent.changes.count { it.pressed } > 1) {
                                    movedTooMuch = true
                                    break
                                }
                                val ch = nextEvent.changes.firstOrNull { it.id == downId } ?: break
                                if ((ch.position - downPos).getDistanceSquared() > slopSq) {
                                    movedTooMuch = true
                                    break
                                }
                                if (!ch.pressed) {
                                    if (!movedTooMuch) {
                                        ch.consume()
                                        viewModel.toggleTapeAt(worldDown)
                                    }
                                    break
                                }
                            }
                        }
                    }
                }
                .onSizeChanged { size ->
                    canvasBoxWidthPx = size.width.toFloat().coerceAtLeast(1f)
                    canvasBoxHeightPx = size.height.toFloat().coerceAtLeast(1f)
                    viewModel.updateCanvasMetrics(
                        density = density,
                        widthPx = size.width.toFloat(),
                        heightPx = size.height.toFloat()
                    )
                }
        ) {
            // 2a. Çizim tuvali (Stylus yazar/siler, Parmak kaydırır/yakınlaştırır, Fosforlu alt katmanda)
            val lockedImages = remember(uiState.images) { uiState.images.filter { it.isLocked } }
            val canvasContentState = CanvasContentState(
                strokes = uiState.strokes,
                shapes = uiState.shapes,
                tapes = uiState.tapes,
                layers = uiState.layers,
                activeLayerId = uiState.activeLayerId,
                canDrawOnActiveLayer = uiState.canDrawOnActiveLayer,
                backgroundImages = uiState.backgroundImages,
                lockedImages = lockedImages,
                pageFormat = uiState.pageFormat,
                pageCount = uiState.pageCount,
                pageOverrides = uiState.pageOverrides,
                audioState = uiState.audioState,
                isAudioListenMode = uiState.isAudioListenMode,
                lassoSelection = uiState.lassoSelection,
                liveLassoTransform = liveLassoTransform,
                rulerState = rulerState,
                isReadingMode = uiState.isReadingMode,
                pageScrollDirection = uiState.pageScrollDirection,
                currentPageIndex = (currentPageNumber - 1).coerceAtLeast(0)
            )
            val canvasToolConfig = CanvasToolConfig(
                activeTool = uiState.activeTool,
                penType = uiState.selectedPenType,
                penSettings = uiState.activePenSettings,
                shapeSettings = uiState.shapeSettings,
                activeTapeColor = uiState.activeTapeColor,
                activeTapeThicknessPx = uiState.activeTapeThicknessPx,
                eraserSizePx = uiState.eraserSettings.sizePx,
                eraserMode = uiState.eraserSettings.mode,
                eraserPressureSensitive = uiState.eraserSettings.pressureSensitive,
                lassoMode = uiState.lassoSettings.mode,
                lassoShapeMode = uiState.lassoShapeMode,
                allowFingerDrawing = uiState.allowFingerDrawing,
                stylusPressureEnabled = uiState.stylusPressureEnabled,
                stylusPressureCurve = uiState.stylusPressureCurve,
                stylusPressureStrength = uiState.stylusPressureStrength,
                stylusHoverCursorEnabled = uiState.stylusHoverCursorEnabled,
                scribbleToEraseEnabled = uiState.scribbleToEraseEnabled,
                isAutoConvertEnabled = uiState.isAutoConvertEnabled
            )
            val canvasPaperConfig = CanvasPaperConfig(
                paperStyle = uiState.paperStyle,
                paperTheme = uiState.paperTheme,
                isAppDarkTheme = isAppDark,
                paperSpacing = uiState.paperSpacing,
                customLineSpacingDp = uiState.customLineSpacingDp,
                showMarginLine = uiState.showMarginLine
            )
            val latestCurrentPageNumber by rememberUpdatedState(currentPageNumber)
            val latestCommitBookPageTurn by rememberUpdatedState(::commitBookPageTurn)
            val canvasInteractions = remember(viewModel) {
                CanvasInteractions(
                    onTransformGesture = viewModel::onTransformGesture,
                    onStrokeStarted = viewModel::onStrokeStarted,
                    onStrokeCompleted = viewModel::onStrokeCompleted,
                    onScribbleErase = viewModel::eraseByScribble,
                    onShapeCompleted = viewModel::addShape,
                    onSelectShapeAt = viewModel::selectShapeAt,
                    onTapeCompleted = viewModel::addTape,
                    onToggleTapeAt = viewModel::toggleTapeAt,
                    onRevealLockedImage = { id -> revealedLockedImageId = id },
                    onEraseSegment = viewModel::eraseAlongSegment,
                    onEraseByLasso = viewModel::eraseByLasso,
                    onEraseFinished = viewModel::onEraseGestureFinished,
                    onLassoPolygonCompleted = viewModel::selectByLassoPolygon,
                    onAudioTap = viewModel::seekAudioByCanvasTap,
                    onToggleEraserShortcut = viewModel::toggleEraserShortcut,
                    onHorizontalSwipeProgress = { prog ->
                        editorScope.launch { bookTurnAnim.snapTo(prog) }
                    },
                    onHorizontalSwipeEnd = { commitDelta ->
                        if (commitDelta == 0) {
                            editorScope.launch {
                                bookTurnAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        } else {
                            latestCommitBookPageTurn(latestCurrentPageNumber - 1 + commitDelta, true)
                        }
                    }
                )
            }
            DrawingCanvas(
                content = canvasContentState,
                toolConfig = canvasToolConfig,
                paperConfig = canvasPaperConfig,
                interactions = canvasInteractions,
                transformFlow = viewModel.transformFlow,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val turnP = bookTurnAnim.value
                        if (kotlin.math.abs(turnP) > 0.002f) {
                            cameraDistance = 18f * density
                            transformOrigin = TransformOrigin(if (turnP < 0f) 0f else 1f, 0.5f)
                            rotationY = turnP * 26f
                            translationX = turnP * canvasBoxWidthPx * 0.14f
                        }
                    }
            )

            // 2b..2e + 2g-b: Transform'a bağlı overlay'ler izole alt composable'da toplanır
            EditorTransformOverlays(
                uiState = uiState,
                transformFlow = viewModel.transformFlow,
                isEraserActive = isOverlayInteractionDisabled,
                viewModel = viewModel,
                revealedLockedImageId = revealedLockedImageId,
                onDismissRevealedLock = { revealedLockedImageId = null },
                liveLassoTransform = liveLassoTransform,
                onLiveLassoTransformChanged = { liveLassoTransform = it },
                onEditStickyNote = { editingStickyNote = it },
                modifier = Modifier.fillMaxSize()
            )

            // 2f. Sanal Cetvel & İletki aracı (açı göstergeli + manyetik kenar yapışma)
            VirtualRulerOverlay(
                state = rulerState,
                isDarkTheme = isDarkChrome,
                onUpdateState = { rulerState = it },
                onClose = { rulerState = rulerState.copy(isVisible = false) },
                modifier = Modifier.fillMaxSize()
            )

            // 2g-c. Yatay Sayfa Geçişinde Canlı 3D Kitap Sayfası Çevirme Katmanı
            val turnVal = bookTurnAnim.value
            val turnTargetNum = when {
                turnVal < -0.05f -> (currentPageNumber + 1).coerceAtMost(uiState.pageCount)
                turnVal > 0.05f -> (currentPageNumber - 1).coerceAtLeast(1)
                else -> currentPageNumber
            }
            InteractiveBookPageTurnOverlay(
                signedProgress = turnVal,
                targetPageLabel = "Sayfa $turnTargetNum / ${uiState.pageCount}",
                paperColor = uiState.paperTheme.backgroundColor,
                isDarkPaper = uiState.paperTheme.isDark,
                modifier = Modifier.fillMaxSize()
            )

            // 3. 4-Kenara Yapışan (Üst / Alt / Sol / Sağ) & Küçültülebilir Yüzen Araç Çubuğu (M11)
            // (⋮⋮ tutamacından veya üzerine basılı tutup sürükleyerek 4 kenardan birine yaslayabilirsin!)
            val marginPx = 10f * density
            val bottomDockMarginPx = 16f * density
            val maxFreeX = (canvasBoxWidthPx - toolbarWidthPx - marginPx).coerceAtLeast(marginPx)
            val maxFreeY = (canvasBoxHeightPx - toolbarHeightPx - marginPx).coerceAtLeast(marginPx)
            val targetX = if (isDraggingToolbarDock) {
                liveToolbarPos.x.coerceIn(marginPx, maxFreeX)
            } else {
                when (activeDockEdge) {
                    ToolbarDockEdge.TOP, ToolbarDockEdge.BOTTOM ->
                        ((canvasBoxWidthPx - toolbarWidthPx) * 0.5f).coerceIn(marginPx, maxFreeX)
                    ToolbarDockEdge.LEFT -> marginPx
                    ToolbarDockEdge.RIGHT -> maxFreeX
                }
            }
            val targetY = if (isDraggingToolbarDock) {
                liveToolbarPos.y.coerceIn(marginPx, maxFreeY)
            } else {
                when (activeDockEdge) {
                    ToolbarDockEdge.TOP -> marginPx
                    ToolbarDockEdge.BOTTOM ->
                        (canvasBoxHeightPx - toolbarHeightPx - bottomDockMarginPx).coerceIn(marginPx, maxFreeY)
                    ToolbarDockEdge.LEFT, ToolbarDockEdge.RIGHT ->
                        ((canvasBoxHeightPx - toolbarHeightPx) * 0.5f).coerceIn(marginPx, maxFreeY)
                }
            }
            val animatedToolbarX by androidx.compose.animation.core.animateFloatAsState(
                targetValue = targetX,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                ),
                label = "toolbarSmoothX"
            )
            val animatedToolbarY by androidx.compose.animation.core.animateFloatAsState(
                targetValue = targetY,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                ),
                label = "toolbarSmoothY"
            )
            val computedX = if (isDraggingToolbarDock) targetX else animatedToolbarX
            val computedY = if (isDraggingToolbarDock) targetY else animatedToolbarY

            // Sürüklerken hedef kenarı gösteren yarı saydam yapışma önizleme kapsülü
            if (!uiState.isReadingMode) {
                ToolbarEdgeSnapPreviewOverlay(
                    visible = isDraggingToolbarDock,
                    targetEdge = hoveredSnapEdge,
                    accentColor = chromeColors.toolbarAccent,
                    isDarkChrome = isDarkChrome,
                    modifier = Modifier.fillMaxSize()
                )
            }

            var showCropDialog by remember { mutableStateOf(false) }
            val selectedImgObj = uiState.images.firstOrNull { it.id == uiState.selectedImageId && !it.isLocked }
            if (selectedImgObj != null && !uiState.isReadingMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                ) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { showCropDialog = true },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(stringResource(R.string.editor_crop_image), fontWeight = FontWeight.SemiBold)
                    }
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { viewModel.toggleLockImage(selectedImgObj.id) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(stringResource(R.string.editor_lock_image), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (showCropDialog && selectedImgObj != null) {
                com.inknote.app.ui.components.ImageCropDialog(
                    imagePath = selectedImgObj.filePath,
                    onConfirmCrop = { l, t, r, b, rot ->
                        viewModel.cropSelectedImage(l, t, r, b, rot)
                        showCropDialog = false
                    },
                    onDismiss = { showCropDialog = false }
                )
            }

            if (!uiState.isReadingMode) {
            FloatingEditorToolbar(
                activeTool = uiState.activeTool,
                selectedPenType = uiState.selectedPenType,
                penSettingsMap = uiState.penSettingsMap,
                eraserSettings = uiState.eraserSettings,
                lassoSettings = uiState.lassoSettings,
                shapeSettings = uiState.shapeSettings,
                availableFonts = uiState.availableFonts,
                selectedFont = uiState.selectedFont,
                isAutoConvertEnabled = uiState.isAutoConvertEnabled,
                useAutoFontSize = uiState.useAutoFontSize,
                manualFontSizeSp = uiState.manualFontSizeSp,
                isRecognizing = uiState.isRecognizing,
                hasConvertibleStrokes = uiState.hasConvertibleStrokes,
                recognitionModelState = uiState.recognitionModelState,
                isDarkTheme = isDarkChrome,
                hasCanvasContent = uiState.hasCanvasContent,
                colors = chromeColors,
                onSelectTool = viewModel::selectTool,
                onSelectPenType = viewModel::selectPenType,
                onUpdatePenSettings = viewModel::updatePenSettings,
                onUpdateEraserSettings = viewModel::updateEraserSettings,
                onUpdateLassoSettings = viewModel::updateLassoSettings,
                onUpdateShapeSettings = viewModel::updateShapeSettings,
                onOpenColorPickerForPen = viewModel::openColorPickerForPen,
                onOpenColorPickerForShape = viewModel::openColorPickerForShape,
                onOpenStickerSheet = viewModel::openStickerSheet,
                onInsertImage = {
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onAddStickyNote = {
                    val created = viewModel.addStickyNote()
                    if (created != null) editingStickyNote = created
                },
                onToggleAutoConvert = viewModel::toggleAutoConvertMode,
                onSetAutoFontSize = viewModel::setAutoFontSize,
                onSetManualFontSize = viewModel::setManualFontSize,
                onConvertNow = viewModel::convertAllHandwritingNow,
                onSelectFont = viewModel::selectFont,
                onImportCustomFont = {
                    fontPickerLauncher.launch(
                        arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                    )
                },
                onDownloadTurkishModel = viewModel::prepareRecognitionModel,
                onRequestClear = viewModel::requestClearCanvas,
                dockPosition = activeDockEdge.toToolbarDockPosition(),
                dockEdge = activeDockEdge,
                isCollapsed = isToolbarCollapsed,
                onToggleCollapsed = {
                    val next = !isToolbarCollapsed
                    isToolbarCollapsed = next
                    editorScope.launch { settingsStore.setToolbarCollapsed(next) }
                },
                gridSnapStrength = uiState.gridSnapStrength,
                onGridSnapStrengthChange = viewModel::setGridSnapStrength,
                isCompactMode = uiState.toolbarCompactMode,
                isDraggingFree = isDraggingToolbarDock,
                onToggleCompactMode = viewModel::toggleToolbarCompactMode,
                onDockDragStart = {
                    liveToolbarPos = Offset(computedX, computedY)
                    hoveredSnapEdge = activeDockEdge
                    isDraggingToolbarDock = true
                },
                onDockDragDelta = { delta ->
                    val nextPos = Offset(
                        x = (liveToolbarPos.x + delta.x).coerceIn(marginPx, maxFreeX),
                        y = (liveToolbarPos.y + delta.y).coerceIn(marginPx, maxFreeY)
                    )
                    liveToolbarPos = nextPos
                    val nearest = computeNearestDockEdge(
                        centerX = nextPos.x + toolbarWidthPx * 0.5f,
                        centerY = nextPos.y + toolbarHeightPx * 0.5f,
                        boxW = canvasBoxWidthPx,
                        boxH = canvasBoxHeightPx
                    )
                    if (nearest != hoveredSnapEdge) {
                        hoveredSnapEdge = nearest
                        toolbarDragHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onDockDragEnd = {
                    val snapEdge = hoveredSnapEdge
                    activeDockEdge = snapEdge
                    isDraggingToolbarDock = false
                    viewModel.setToolbarDockPosition(snapEdge.toToolbarDockPosition())
                    editorScope.launch { settingsStore.setToolbarDockEdge(snapEdge) }
                },
                onCycleDockPosition = {
                    // Tek tıkla 4 kenar arasında sırayla dön: Üst → Sağ → Alt → Sol
                    val next = when (activeDockEdge) {
                        ToolbarDockEdge.TOP -> ToolbarDockEdge.RIGHT
                        ToolbarDockEdge.RIGHT -> ToolbarDockEdge.BOTTOM
                        ToolbarDockEdge.BOTTOM -> ToolbarDockEdge.LEFT
                        ToolbarDockEdge.LEFT -> ToolbarDockEdge.TOP
                    }
                    activeDockEdge = next
                    viewModel.setToolbarDockPosition(next.toToolbarDockPosition())
                    editorScope.launch { settingsStore.setToolbarDockEdge(next) }
                },
                hiddenToolbarTools = uiState.hiddenToolbarTools,
                onToggleToolbarItem = viewModel::toggleToolbarItemVisibility,
                activeTapeColor = uiState.activeTapeColor,
                activeTapeThicknessPx = uiState.activeTapeThicknessPx,
                hasAnyTapes = uiState.tapes.isNotEmpty(),
                onSetTapeColor = viewModel::setTapeColor,
                onSetTapeThickness = viewModel::setTapeThickness,
                onRevealAllTapes = { viewModel.revealOrHideAllTapes(true) },
                onHideAllTapes = { viewModel.revealOrHideAllTapes(false) },
                modifier = Modifier
                    .offset { IntOffset(computedX.roundToInt(), computedY.roundToInt()) }
                    .widthIn(max = with(LocalDensity.current) { (canvasBoxWidthPx - marginPx * 2f).coerceAtLeast(160f).toDp() })
                    .heightIn(max = with(LocalDensity.current) { (canvasBoxHeightPx - marginPx * 2f).coerceAtLeast(160f).toDp() })
                    .onSizeChanged { sz ->
                        toolbarWidthPx = sz.width.toFloat().coerceAtLeast(48f)
                        toolbarHeightPx = sz.height.toFloat().coerceAtLeast(48f)
                    }
            )
            }

            // 3b. Model & Durum Bildirim Kapsülü
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (activeDockEdge == ToolbarDockEdge.TOP && !isToolbarCollapsed) 66.dp else 12.dp)
            ) {
                ModelStatusBanner(
                    modelState = uiState.recognitionModelState,
                    statusMessage = uiState.statusMessage,
                    onRetryDownload = viewModel::prepareRecognitionModel,
                    onDismissStatusMessage = viewModel::clearStatusMessage
                )
            }

            // 3c. Sağ Kenar Hızlı Sayfa Kaydırma Çubuğu (Samsung Notes Fast Scrubber — kaydırma/zoom sırasında otomatik görünür)
            if (uiState.pageFormat.isBounded && uiState.pageCount > 1) {
                FastPageScrubber(
                    currentPage = currentPageNumber,
                    pageCount = uiState.pageCount,
                    transformFlow = viewModel.transformFlow,
                    onScrubFraction = viewModel::scrubToPageFraction,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(
                            end = if (activeDockEdge == ToolbarDockEdge.RIGHT && !isToolbarCollapsed) 66.dp else 8.dp,
                            top = 80.dp,
                            bottom = 84.dp
                        )
                )
            }

            // 4. Sol Alt Köşe: Minimal Sayfa Göstergesi & Hızlı Sayfa Geçişi (`< 1 / 4 > +`)
            if (uiState.pageFormat.isBounded) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = chromeColors.toolbarBackground,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, chromeColors.toolbarBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                    ) {
                        if (uiState.pageCount > 1) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = currentPageNumber > 1) {
                                        navigateToPageWithEffect(currentPageNumber - 2)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Önceki Sayfa",
                                    tint = if (currentPageNumber > 1) chromeColors.toolbarContentPrimary else chromeColors.toolbarContentSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "$currentPageNumber / ${uiState.pageCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = chromeColors.toolbarContentPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = viewModel::openPageThumbnailsSheet)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                        if (uiState.pageCount > 1) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = currentPageNumber < uiState.pageCount) {
                                        navigateToPageWithEffect(currentPageNumber)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Sonraki Sayfa",
                                    tint = if (currentPageNumber < uiState.pageCount) chromeColors.toolbarContentPrimary else chromeColors.toolbarContentSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        val pageAddHaptic = LocalHapticFeedback.current
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = viewModel::addPage,
                                    onLongClick = {
                                        pageAddHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showAddCustomPageDialog = true
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Yeni Sayfa Ekle (Basılı tut: Şablon Seç)",
                                tint = chromeColors.toolbarAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 5. Sağ Alt Köşe: Yakınlaştırma Oranı + Hızlı Zoom Menüsü & Zoom Kilidi (Uzun basma: %100 sıfırla ve ortala)
            var showZoomMenu by remember { mutableStateOf(false) }
            val zoomHaptic = LocalHapticFeedback.current
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = chromeColors.toolbarBackground,
                    shadowElevation = 4.dp,
                    border = BorderStroke(
                        width = if (uiState.isZoomLocked) 1.5.dp else 1.dp,
                        color = if (uiState.isZoomLocked) chromeColors.toolbarAccent else chromeColors.toolbarBorder
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClick = { showZoomMenu = true },
                            onLongClick = {
                                zoomHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showZoomMenu = false
                                viewModel.resetZoom()
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isZoomLocked) Icons.Rounded.Lock else Icons.Rounded.CenterFocusStrong,
                            contentDescription = if (uiState.isZoomLocked) "Yakınlaştırma Kilitli" else "Yakınlaştırma Seçenekleri",
                            tint = chromeColors.toolbarAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        ZoomScalePercentText(
                            transformFlow = viewModel.transformFlow,
                            color = chromeColors.toolbarContentPrimary
                        )
                    }
                }

                DropdownMenu(
                    expanded = showZoomMenu,
                    onDismissRequest = { showZoomMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (uiState.isZoomLocked) "Yakınlaştırma Kilidini Aç" else "Yakınlaştırmayı Kilitle",
                                fontWeight = FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (uiState.isZoomLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            showZoomMenu = false
                            viewModel.toggleZoomLock()
                        }
                    )
                    HorizontalDivider()
                    listOf(100, 150, 200).forEach { pct ->
                        DropdownMenuItem(
                            text = { Text("%$pct") },
                            onClick = {
                                showZoomMenu = false
                                if (pct == 100) viewModel.resetZoom() else viewModel.setZoomPercent(pct)
                            }
                        )
                    }
                    if (uiState.pageFormat.isBounded) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_fit_page)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.FitScreen,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showZoomMenu = false
                                viewModel.fitWholePage()
                            }
                        )
                    }
                }
            }
        }

        // Not açılmadan önce tüm içerik ve tuval hazır olana kadar gösterilen yükleme ekranı
        var canvasSettled by remember(noteId) { mutableStateOf(false) }
        LaunchedEffect(uiState.isNoteLoaded, noteId) {
            if (uiState.isNoteLoaded) {
                kotlinx.coroutines.delay(90L)
                canvasSettled = true
            } else {
                canvasSettled = false
            }
        }
        AnimatedVisibility(
            visible = !uiState.isNoteLoaded || !canvasSettled,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.fillMaxSize()
        ) {
            NoteLoadingOverlay(
                isDarkTheme = isAppDark,
                noteTitle = uiState.noteTitle.takeIf { it.isNotBlank() && it != "Yeni Not" }
            )
        }
    }

    // --- Alt Paneller ve Diyaloglar ---
    if (showOutlineSheet) {
        com.inknote.app.ui.components.NoteOutlineSheet(
            items = uiState.noteOutlines,
            currentPageIndex = (currentPageNumber - 1).coerceAtLeast(0),
            onAddItem = viewModel::addOutlineItem,
            onDeleteItem = viewModel::deleteOutlineItem,
            onJumpToPage = viewModel::jumpToPage,
            onDismiss = { showOutlineSheet = false }
        )
    }

    ocrResultText?.let { extracted ->
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { ocrResultText = null },
            title = { Text(stringResource(R.string.editor_ocr_result_title)) },
            text = {
                OutlinedTextField(
                    value = extracted,
                    onValueChange = { ocrResultText = it },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.insertOcrTextBlock(extracted)
                    ocrResultText = null
                }) {
                    Text(stringResource(R.string.editor_add_to_note))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(extracted))
                        ocrResultText = null
                    }) {
                        Text(stringResource(R.string.action_copy))
                    }
                    TextButton(onClick = { ocrResultText = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        )
    }

    if (uiState.showPageThumbnailsSheet) {
        PageThumbnailsSheet(
            pageCount = uiState.pageCount,
            pageFormat = uiState.pageFormat,
            paperTheme = uiState.paperTheme,
            backgroundImages = uiState.backgroundImages,
            bookmarkedPages = uiState.bookmarkedPages,
            onToggleBookmark = viewModel::togglePageBookmark,
            onJumpToPage = viewModel::jumpToPage,
            onAddPage = viewModel::addPage,
            onDuplicatePage = viewModel::duplicatePage,
            onDeletePage = viewModel::deletePage,
            onSwapPages = viewModel::swapPages,
            onDismiss = viewModel::dismissPageThumbnailsSheet
        )
    }

    if (showInNoteSearch) {
        InNoteSearchDialog(
            textBlocks = uiState.textBlocks,
            pageFormat = uiState.pageFormat,
            onJumpToBlock = { block ->
                showInNoteSearch = false
                viewModel.jumpToWorldPoint(block.x, block.y)
            },
            onDismiss = { showInNoteSearch = false }
        )
    }

    if (showTagsDialog) {
        NoteTagsDialog(
            currentTags = uiState.noteTags,
            onAddTag = viewModel::addNoteTag,
            onRemoveTag = viewModel::removeNoteTag,
            onDismiss = { showTagsDialog = false }
        )
    }

    editingStickyNote?.let { sticky ->
        StickyNoteEditDialog(
            note = sticky,
            onSave = { newText, newColor ->
                viewModel.updateStickyNote(sticky.id, newText, newColor)
                editingStickyNote = null
            },
            onDelete = {
                viewModel.deleteStickyNote(sticky.id)
                editingStickyNote = null
            },
            onDismiss = { editingStickyNote = null }
        )
    }

    if (uiState.showPageSettingsSheet) {
        PageSettingsSheet(
            pageFormat = uiState.pageFormat,
            pageScrollDirection = uiState.pageScrollDirection,
            paperStyle = uiState.paperStyle,
            paperTheme = uiState.paperTheme,
            paperSpacing = uiState.paperSpacing,
            customSpacingDp = uiState.customLineSpacingDp,
            showMarginLine = uiState.showMarginLine,
            allowFingerDrawing = uiState.allowFingerDrawing,
            freePaperMove = uiState.freePaperMove,
            onSelectPageFormat = viewModel::selectPageFormat,
            onSelectPageScrollDirection = viewModel::setPageScrollDirection,
            onSelectPaperStyle = viewModel::selectPaperStyle,
            onSelectPaperTheme = viewModel::selectPaperTheme,
            onSelectPaperSpacing = viewModel::selectPaperSpacing,
            onChangeCustomSpacingDp = viewModel::setCustomLineSpacingDp,
            onToggleMarginLine = viewModel::toggleMarginLine,
            onToggleAllowFingerDrawing = viewModel::toggleAllowFingerDrawing,
            onToggleFreePaperMove = viewModel::toggleFreePaperMove,
            onDismiss = viewModel::dismissPageSettings
        )
    }

    if (showAddCustomPageDialog) {
        com.inknote.app.ui.components.AddCustomPageDialog(
            initialStyle = uiState.paperStyle,
            initialTheme = uiState.paperTheme,
            onConfirmAddPage = { style, theme ->
                showAddCustomPageDialog = false
                viewModel.addPageWithTemplate(style, theme)
            },
            onDismiss = { showAddCustomPageDialog = false }
        )
    }

    if (showExportDialog) {
        com.inknote.app.ui.components.ExportNoteDialog(
            initialTitle = uiState.noteTitle,
            totalPages = if (uiState.pageFormat.isBounded) uiState.pageCount else 1,
            onConfirmExport = { exportCfg ->
                showExportDialog = false
                viewModel.exportNoteAdvanced(context, exportCfg)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (uiState.showLayersSheet) {
        LayersSheet(
            layers = uiState.layers,
            activeLayerId = uiState.activeLayerId,
            onSelectLayer = viewModel::selectActiveLayer,
            onAddLayer = viewModel::addLayer,
            onToggleVisibility = viewModel::toggleLayerVisibility,
            onToggleLock = viewModel::toggleLayerLock,
            onUpdateOpacity = viewModel::updateLayerOpacity,
            onMoveUp = viewModel::moveLayerUp,
            onMoveDown = viewModel::moveLayerDown,
            onDeleteLayer = viewModel::deleteLayer,
            onDismiss = viewModel::dismissLayersSheet
        )
    }

    if (uiState.showColorPickerDialog) {
        val initialColor = if (uiState.isPickingShapeColor) {
            uiState.shapeSettings.color
        } else {
            val targetPen = uiState.colorPickerTargetPen ?: uiState.selectedPenType
            uiState.penSettingsMap[targetPen]?.color ?: uiState.selectedColor
        }
        ColorPickerDialog(
            initialColor = initialColor,
            recentCustomColors = uiState.recentCustomColors,
            onConfirm = viewModel::confirmCustomColor,
            onDismiss = viewModel::dismissColorPicker
        )
    }

    if (uiState.showStickerSheet) {
        StickerBottomSheet(
            onSelectSticker = { stickerType -> viewModel.addSticker(stickerType) },
            onSelectCustomSticker = { filePath -> viewModel.addCustomSticker(filePath) },
            onDismiss = viewModel::dismissStickerSheet
        )
    }

    if (uiState.showAudioRecordingsSheet) {
        AudioRecordingsSheet(
            recordings = uiState.audioRecordings,
            audioState = uiState.audioState,
            isAudioListenMode = uiState.isAudioListenMode,
            onTogglePlay = viewModel::togglePlayRecording,
            onSeekTo = viewModel::seekAudioTo,
            onCycleSpeed = viewModel::cycleAudioSpeed,
            onRename = viewModel::renameAudioRecording,
            onDelete = viewModel::deleteAudioRecording,
            onToggleListenMode = viewModel::toggleAudioListenMode,
            onDismiss = viewModel::dismissAudioRecordingsSheet
        )
    }

    if (uiState.showRenameNoteDialog) {
        RenameNoteDialog(
            currentTitle = uiState.noteTitle,
            onSave = viewModel::updateNoteTitle,
            onDismiss = viewModel::dismissRenameNoteDialog
        )
    }

    uiState.editingTextBlock?.let { editingBlock ->
        EditTextBlockDialog(
            block = editingBlock,
            onSave = { updatedText -> viewModel.saveEditedTextBlock(editingBlock.id, updatedText) },
            onDelete = { viewModel.deleteTextBlock(editingBlock.id) },
            onDismiss = viewModel::dismissTextBlockEditor
        )
    }

    if (uiState.showClearConfirmDialog) {
        ClearConfirmDialog(
            onConfirm = viewModel::confirmClearCanvas,
            onDismiss = viewModel::dismissClearDialog
        )
    }
}

@Composable
private fun RenameNoteDialog(
    currentTitle: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var titleText by remember(currentTitle) { mutableStateOf(currentTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_rename_note_title)) },
        text = {
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(titleText) }) {
                Text(stringResource(R.string.edit_text_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.edit_text_cancel))
            }
        }
    )
}

/**
 * Not İçi Arama Çubuğu
 */

/**
 * Not İçi Arama diyaloğu: fonta çevrilmiş metin blokları içinde anlık arama yapar
 * ve dokunulan sonuca tuvali doğrudan kaydırır.
 */
@Composable
private fun InNoteSearchDialog(
    textBlocks: List<ConvertedTextBlock>,
    pageFormat: PageFormat,
    onJumpToBlock: (ConvertedTextBlock) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query, textBlocks) {
        val q = query.trim()
        if (q.isBlank()) textBlocks
        else textBlocks.filter { it.text.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.editor_search_in_note), fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.editor_search_in_note_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (matches.isEmpty()) {
                    Text(
                        text = if (textBlocks.isEmpty()) {
                            "Bu notta henüz fonta çevrilmiş metin bloğu yok."
                        } else {
                            "\"$query\" ile eşleşen sonuç bulunamadı."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(matches, key = { it.id }) { block ->
                            val pageNum = if (pageFormat.isBounded) {
                                val stride = pageFormat.pageHeight + PageFormat.PAGE_GAP
                                ((block.y / stride).toInt() + 1).coerceAtLeast(1)
                            } else 1
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onJumpToBlock(block) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text(
                                        text = block.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Sayfa $pageNum",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

/**
 * Samsung Notes tarzı sağ kenar Hızlı Sayfa Kaydırma Çubuğu (Fast Page Scrubber):
 * Tutamacı aşağı/yukarı sürükleyerek çok sayfalı notlarda anında istenen sayfaya uçar
 * ve yanında canlı `Sayfa X / N` balonunu gösterir.
 */
@Composable
private fun FastPageScrubber(
    currentPage: Int,
    pageCount: Int,
    transformFlow: StateFlow<com.inknote.app.model.CanvasTransformState>,
    onScrubFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var trackHeightPx by remember { mutableStateOf(300f) }
    var dragFraction by remember { mutableStateOf(0f) }

    // Kaydırma veya yakınlaştırma olduğunda çubuğu göster; hareketsizlikte 1000ms sonra gizle
    LaunchedEffect(transformFlow) {
        var isInitial = true
        var lastTf: com.inknote.app.model.CanvasTransformState? = null
        transformFlow.collect { tf ->
            if (isInitial) {
                isInitial = false
                lastTf = tf
            } else if (tf != lastTf) {
                lastTf = tf
                interactionTick++
            }
        }
    }

    LaunchedEffect(interactionTick, isScrubbing) {
        if (isScrubbing) {
            isVisible = true
        } else if (interactionTick > 0) {
            isVisible = true
            kotlinx.coroutines.delay(1000L)
            isVisible = false
        }
    }

    val scrubberAlpha by animateFloatAsState(
        targetValue = if (isVisible || isScrubbing) 1f else 0f,
        animationSpec = tween(durationMillis = if (isVisible || isScrubbing) 150 else 300),
        label = "fast_page_scrubber_alpha"
    )

    if (scrubberAlpha <= 0.01f && !isScrubbing) return

    val fraction = if (isScrubbing) {
        dragFraction
    } else {
        ((currentPage - 1).toFloat() / (pageCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }

    Row(
        modifier = modifier.graphicsLayer { alpha = scrubberAlpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isScrubbing) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = "Sayfa $currentPage / $pageCount",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(pageCount) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            interactionTick++
                            val f = (offset.y / trackHeightPx).coerceIn(0f, 1f)
                            dragFraction = f
                            onScrubFraction(f)
                        },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false }
                    ) { change, _ ->
                        change.consume()
                        val f = (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                        dragFraction = f
                        onScrubFraction(f)
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            // İnce arka ray
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            )
            // Hareketli tutamaç
            val thumbH = 44.dp
            val thumbHPx = with(LocalDensity.current) { thumbH.toPx() }
            val yOffsetPx = ((trackHeightPx - thumbHPx).coerceAtLeast(0f) * fraction).roundToInt()
            Box(
                modifier = Modifier
                    .padding(top = with(LocalDensity.current) { yOffsetPx.toDp() })
                    .width(if (isScrubbing) 10.dp else 7.dp)
                    .height(thumbH)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isScrubbing) 1f else 0.72f))
            )
        }
    }
}

/**
 * Not açılmadan önce veritabanı okuma, çizim ayrıştırma ve tuval hazırlığı tamamlanana kadar
 * ekranda gösterilen akıcı yükleme animasyonu.
 */
@Composable
private fun NoteLoadingOverlay(
    isDarkTheme: Boolean,
    noteTitle: String? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "note_loading")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_alpha"
    )

    val bgColor = if (isDarkTheme) Color(0xFF14161A) else Color(0xFFF6F7FA)
    val accent = MaterialTheme.colorScheme.primary
    val textPrimary = if (isDarkTheme) Color(0xFFF1F3F7) else Color(0xFF1A1D24)
    val textSecondary = if (isDarkTheme) Color(0xFF9AA3B2) else Color(0xFF667085)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .pointerInput(Unit) {
                // Yükleme bitene kadar alttaki tuvale dokunuş geçmesini engelle
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(88.dp)
            ) {
                // Dış nefes alan halka
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(accent.copy(alpha = ringAlpha * 0.28f))
                )
                // Merkez Notera kalem ucu kartı
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0xFF1F232B) else Color.White,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.2.dp, accent.copy(alpha = ringAlpha)),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        InkTipPenIcon(
                            penType = com.inknote.app.model.PenType.FOUNTAIN,
                            inkColor = accent,
                            bodyColor = textPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!noteTitle.isNullOrBlank()) {
                    Text(
                        text = noteTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Not hazırlanıyor…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondary
                )
            }

            LinearProgressIndicator(
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                modifier = Modifier
                    .width(168.dp)
                    .height(4.dp)
                    .clip(CircleShape)
            )
        }
    }
}

/**
 * Transform akışını yalnızca overlay öğeleri mevcutken dinleyen izole katman.
 */
@Composable
private fun EditorTransformOverlays(
    uiState: DrawingUiState,
    transformFlow: StateFlow<CanvasTransformState>,
    isEraserActive: Boolean,
    viewModel: DrawingViewModel,
    revealedLockedImageId: String?,
    onDismissRevealedLock: () -> Unit,
    liveLassoTransform: com.inknote.app.ui.components.LassoLiveTransform? = null,
    onLiveLassoTransformChanged: (com.inknote.app.ui.components.LassoLiveTransform?) -> Unit = {},
    onEditStickyNote: (NoteStickyNote) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasAnyOverlay = uiState.images.isNotEmpty() ||
        uiState.stickers.isNotEmpty() ||
        (!isEraserActive && uiState.selectedShapeId != null) ||
        uiState.textBlocks.isNotEmpty() ||
        uiState.tapes.isNotEmpty() ||
        uiState.stickyNotes.isNotEmpty() ||
        uiState.lassoSelection != null

    if (!hasAnyOverlay) return

    val transform by transformFlow.collectAsStateWithLifecycle()

    Box(modifier = modifier) {
        if (uiState.images.isNotEmpty()) {
            NoteImageOverlay(
                images = uiState.images,
                layers = uiState.layers,
                transform = transform,
                selectedImageId = uiState.selectedImageId,
                isEraserActive = isEraserActive,
                onSelectImage = viewModel::selectImage,
                onMoveImage = viewModel::moveImage,
                onResizeImage = viewModel::resizeImage,
                onEdgeResizeImage = viewModel::edgeResizeImage,
                onRotateImage = viewModel::rotateImage,
                onDeleteImage = viewModel::deleteImage,
                onToggleLockImage = viewModel::toggleLockImage,
                revealedLockedImageId = revealedLockedImageId,
                onDismissRevealedLock = onDismissRevealedLock,
                liveLassoTransform = liveLassoTransform,
                lassoSelectedIds = uiState.lassoSelection?.imageIds.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )
        }

        if (uiState.stickers.isNotEmpty()) {
            StickerOverlay(
                stickers = uiState.stickers,
                layers = uiState.layers,
                transform = transform,
                selectedStickerId = uiState.selectedStickerId,
                isEraserActive = isEraserActive,
                onSelectSticker = viewModel::selectSticker,
                onMoveSticker = viewModel::moveSticker,
                onResizeSticker = viewModel::resizeSticker,
                onEdgeResizeSticker = viewModel::edgeResizeSticker,
                onRotateSticker = viewModel::rotateSticker,
                onDeleteSticker = viewModel::deleteSticker,
                onDuplicateSticker = viewModel::duplicateSticker,
                liveLassoTransform = liveLassoTransform,
                lassoSelectedIds = uiState.lassoSelection?.stickerIds.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!isEraserActive) {
            uiState.selectedShapeId?.let { shapeId ->
                uiState.shapes.firstOrNull { it.id == shapeId }?.let { selectedShape ->
                    ShapeSelectionOverlay(
                        shape = selectedShape,
                        transform = transform,
                        onMoveDelta = { dx, dy -> viewModel.moveShape(selectedShape.id, dx, dy) },
                        onResizeBounds = { cx, cy, newW, newH ->
                            viewModel.resizeShapeByCenterAndSize(selectedShape.id, cx, cy, newW, newH)
                        },
                        onRotate = { deg -> viewModel.rotateShape(selectedShape.id, deg) },
                        onDelete = { viewModel.deleteShape(selectedShape.id) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (uiState.textBlocks.isNotEmpty()) {
            ConvertedTextLayer(
                textBlocks = uiState.textBlocks,
                layers = uiState.layers,
                transform = transform,
                paperStyle = uiState.paperStyle,
                paperSpacing = uiState.paperSpacing,
                isPlayingAudio = uiState.audioState.isPlaying,
                audioPlaybackMs = uiState.audioState.playbackPositionMs,
                isAudioListenMode = uiState.isAudioListenMode,
                isEraserActive = isEraserActive,
                selectedBlockId = uiState.selectedTextBlockId,
                availableFonts = uiState.availableFonts,
                onSelectBlock = viewModel::selectTextBlock,
                onAudioTapBlock = viewModel::seekAudioToBlock,
                onEditBlock = viewModel::openTextBlockEditor,
                onMoveBlock = viewModel::moveTextBlock,
                onTransformBlock = viewModel::transformTextBlock,
                onRotateBlock = viewModel::rotateTextBlock,
                onDeleteBlock = viewModel::deleteTextBlock,
                liveLassoTransform = liveLassoTransform,
                lassoSelectedIds = uiState.lassoSelection?.textBlockIds.orEmpty(),
                modifier = Modifier.fillMaxSize()
            )
        }

        // Çalışma Bantları (Tape): hem el yazısının hem fonta çevrilmiş metinlerin ÜSTÜNDE çizilir!
        if (uiState.tapes.isNotEmpty()) {
            val layerMap = remember(uiState.layers) { uiState.layers.associateBy { it.id } }
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer()
            ) {
                withTransform({
                    translate(left = transform.offsetX, top = transform.offsetY)
                    scale(scaleX = transform.scale, scaleY = transform.scale, pivot = Offset.Zero)
                }) {
                    for (tape in uiState.tapes) {
                        val layer = layerMap[tape.layerId]
                        if (layer == null || layer.isVisible) {
                            drawStudyTape(tape, layer?.opacity ?: 1f)
                        }
                    }
                }
            }
        }

        if (uiState.stickyNotes.isNotEmpty()) {
            val isCanvasToolBlockingSticky = uiState.activeTool == DrawingTool.ERASER ||
                uiState.activeTool == DrawingTool.LASSO ||
                uiState.activeTool == DrawingTool.SHAPE ||
                uiState.activeTool == DrawingTool.TAPE ||
                uiState.selectedPenType == PenType.LASER
            StickyNotesOverlay(
                stickyNotes = uiState.stickyNotes,
                transform = transform,
                onMove = viewModel::moveStickyNote,
                onMoveFinished = viewModel::persistStickyNotes,
                onToggleCollapsed = viewModel::toggleStickyNoteCollapsed,
                onCycleColor = viewModel::cycleStickyNoteColor,
                onEdit = onEditStickyNote,
                onDelete = viewModel::deleteStickyNote,
                isInteractionDisabled = isCanvasToolBlockingSticky,
                isReadOnly = uiState.isReadingMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        uiState.lassoSelection?.let { selection ->
            LassoOverlay(
                selection = selection,
                transform = transform,
                onMove = viewModel::moveLassoSelection,
                onResizeBounds = viewModel::resizeLassoSelectionBounds,
                onRecolor = viewModel::openLassoColorPicker,
                onQuickRecolor = viewModel::quickRecolorLasso,
                onDuplicate = viewModel::duplicateLassoSelection,
                onConvertToText = viewModel::convertLassoSelectionToText,
                onDelete = viewModel::deleteLassoSelection,
                onClearSelection = viewModel::clearLassoSelection,
                onLiveTransformChanged = onLiveLassoTransformChanged,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Yalnızca tamsayı yakınlaştırma yüzdesi değiştiğinde güncellenen izole metin bileşeni.
 */
@Composable
private fun ZoomScalePercentText(
    transformFlow: StateFlow<CanvasTransformState>,
    color: Color
) {
    val zoomPercent by remember(transformFlow) {
        transformFlow
            .map { (it.scale * 100f).roundToInt() }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = (transformFlow.value.scale * 100f).roundToInt())

    Text(
        text = "%$zoomPercent",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = color
    )
}

/**
 * Sürüklenen araç çubuğunun merkezine göre en yakın ekran kenarını (Üst / Alt / Sol / Sağ)
 * normalize edilmiş kenar mesafeleriyle hesaplar.
 */
private fun computeNearestDockEdge(
    centerX: Float,
    centerY: Float,
    boxW: Float,
    boxH: Float
): ToolbarDockEdge {
    val w = boxW.coerceAtLeast(1f)
    val h = boxH.coerceAtLeast(1f)
    val dTop = (centerY / h).coerceIn(0f, 1f)
    val dBottom = ((h - centerY) / h).coerceIn(0f, 1f)
    val dLeft = (centerX / w).coerceIn(0f, 1f)
    val dRight = ((w - centerX) / w).coerceIn(0f, 1f)
    return when (minOf(dTop, dBottom, dLeft, dRight)) {
        dTop -> ToolbarDockEdge.TOP
        dBottom -> ToolbarDockEdge.BOTTOM
        dLeft -> ToolbarDockEdge.LEFT
        else -> ToolbarDockEdge.RIGHT
    }
}

/**
 * Araç çubuğu sürüklenirken bırakıldığında hangi kenara yapışacağını gösteren
 * yarı saydam, pürüzsüz kenar önizleme kapsülü (M11).
 */
@Composable
private fun ToolbarEdgeSnapPreviewOverlay(
    visible: Boolean,
    targetEdge: ToolbarDockEdge,
    accentColor: Color,
    isDarkChrome: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        ToolbarDockEdge.entries.forEach { edge ->
            val isTarget = visible && targetEdge == edge
            val alignment = when (edge) {
                ToolbarDockEdge.TOP -> Alignment.TopCenter
                ToolbarDockEdge.BOTTOM -> Alignment.BottomCenter
                ToolbarDockEdge.LEFT -> Alignment.CenterStart
                ToolbarDockEdge.RIGHT -> Alignment.CenterEnd
            }
            val isVert = edge.isVertical
            AnimatedVisibility(
                visible = isTarget,
                enter = fadeIn(tween(140)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(alignment)
                    .padding(14.dp)
            ) {
                Surface(
                    modifier = if (isVert) {
                        Modifier.width(46.dp).height(210.dp)
                    } else {
                        Modifier.width(230.dp).height(46.dp)
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = accentColor.copy(alpha = if (isDarkChrome) 0.24f else 0.16f),
                    border = BorderStroke(2.dp, accentColor.copy(alpha = 0.78f)),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = edge.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            modifier = if (isVert) {
                                Modifier.graphicsLayer {
                                    rotationZ = if (edge == ToolbarDockEdge.LEFT) -90f else 90f
                                }
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }
    }
}

