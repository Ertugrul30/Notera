package com.inknote.app.ui.screen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.inknote.app.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.entity.NotebookEntity
import com.inknote.app.data.preferences.NotebookCoverPattern
import com.inknote.app.data.preferences.NotebookCoverStyle
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.ui.components.ColorPickerDialog
import com.inknote.app.ui.components.NoteraSnackbarHost
import com.inknote.app.ui.theme.KalemtiTheme
import com.inknote.app.viewmodel.HomeNoteFilter
import com.inknote.app.viewmodel.HomeViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class HomeTab(val label: String, val icon: ImageVector) {
    HOME("Ana Sayfa", Icons.Rounded.Home),
    NOTEBOOKS("Defterlerim", Icons.Rounded.FolderCopy),
    TRASH("Çöp Kutusu", Icons.Rounded.DeleteOutline)
}

private val NotebookCoverPalette = listOf(
    "#0F172A", // Gece Laciverti
    "#1D4ED8", // Kobalt Mavi
    "#0369A1", // Okyanus
    "#047857", // Zümrüt Yeşili
    "#0F766E", // Petrol
    "#4338CA", // İndigo
    "#7E22CE", // Mürdüm
    "#9F1239", // Bordo
    "#C2410C", // Kiremit
    "#334155"  // Antrasit
)

/**
 * Duyarlı (Dikey / Yatay) Kalemti Ana Ekranı:
 * - Dikey modda altta [NavigationBar] + sağ üstte Ayarlar ikonu + 2 sütunlu not ızgarası.
 * - Yatay / Tablet modunda solda [NavigationRail] (en altta Ayarlar ikonu) + 3 sütunlu not ızgarası.
 */
@Composable
fun HomeScreen(
    onOpenNote: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscapeOrTablet = config.screenWidthDp >= 600
    val gridColumns = if (isLandscapeOrTablet) 3 else 2

    var activeTab by remember { mutableStateOf(HomeTab.HOME) }
    var fabExpanded by remember { mutableStateOf(false) }
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<NotebookEntity?>(null) }
    var deletingNotebook by remember { mutableStateOf<NotebookEntity?>(null) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var unlockedNotebookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pinDialogMode by remember { mutableStateOf<String?>(null) } // "CREATE" | "UNLOCK"
    var pinPendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requireNotebookUnlock(notebookId: String?, action: () -> Unit) {
        if (notebookId == null || notebookId !in uiState.lockedNotebookIds || notebookId in unlockedNotebookIds) {
            action()
        } else {
            pinPendingAction = {
                unlockedNotebookIds = unlockedNotebookIds + notebookId
                action()
            }
            pinDialogMode = "UNLOCK"
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.importStatusMessage) {
        val msg = uiState.importStatusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearImportStatusMessage()
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importDocument(uri, onOpenNote)
        }
    }

    fun launchDocumentImport() {
        documentPickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "text/plain"
            )
        )
    }

    val greeting = remember { computeGreeting() }
    val todayTurkishDate = remember { formatTurkishDate() }
    val isDarkTheme = KalemtiTheme.colors.isDark

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { NoteraSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isLandscapeOrTablet) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    HomeTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab; fabExpanded = false },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (activeTab != HomeTab.TRASH) {
                ExpandableHomeFab(
                    expanded = fabExpanded,
                    onToggle = { fabExpanded = !fabExpanded },
                    onNewBlankNote = {
                        fabExpanded = false
                        viewModel.createNewNote(isDarkTheme = isDarkTheme, onNoteCreated = onOpenNote)
                    },
                    onImportDocument = {
                        fabExpanded = false
                        launchDocumentImport()
                    },
                    onNewNotebook = {
                        fabExpanded = false
                        showCreateNotebookDialog = true
                    }
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Yatay / Tablet Modu: Resmi Google Material 3 NavigationRail
            if (isLandscapeOrTablet) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HomeTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab; fabExpanded = false },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    NavigationRailItem(
                        selected = false,
                        onClick = { viewModel.toggleQuickThemeMode(isDarkTheme) },
                        icon = {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkTheme) "Açık Moda Geç" else "Koyu Moda Geç"
                            )
                        },
                        label = { Text(if (isDarkTheme) "Açık" else "Koyu") }
                    )
                    NavigationRailItem(
                        selected = false,
                        onClick = onOpenSettings,
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = "Ayarlar") },
                        label = { Text(stringResource(R.string.home_settings)) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Ana İçerik Alanı
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (activeTab) {
                    HomeTab.HOME -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // 1. Google Keep / Drive tarzı Üst Arama Kapsülü + Hızlı İçe Aktar / Tema / Ayarlar
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier.statusBarsPadding(),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    GoogleTopSearchPillBar(
                                        query = uiState.searchQuery,
                                        isImporting = uiState.isImportingDocument,
                                        isDarkTheme = isDarkTheme,
                                        showRightSystemIcons = !isLandscapeOrTablet,
                                        onQueryChange = viewModel::updateSearchQuery,
                                        onImportClick = ::launchDocumentImport,
                                        onToggleTheme = { viewModel.toggleQuickThemeMode(isDarkTheme) },
                                        onOpenSettings = onOpenSettings
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column {
                                            Text(
                                                text = greeting,
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Text(
                                                text = todayTurkishDate,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HomeNoteFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = uiState.selectedFilter == filter && uiState.selectedTag == null,
                                                onClick = {
                                                    viewModel.selectTag(null)
                                                    viewModel.selectFilter(filter)
                                                },
                                                label = { Text(filter.label) }
                                            )
                                        }
                                        uiState.allTags.forEach { tag ->
                                            FilterChip(
                                                selected = uiState.selectedTag == tag,
                                                onClick = { viewModel.selectTag(tag) },
                                                label = { Text("#$tag") }
                                            )
                                        }
                                    }
                                }
                            }

                            // 2b. Çalışma Özeti İstatistik Şeridi
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                StudyStatsStrip(
                                    totalNotes = uiState.totalNotesCount,
                                    totalPages = uiState.totalPagesCount,
                                    weeklyNotes = uiState.notesEditedThisWeek,
                                    activeDays = uiState.activeDaysThisWeek
                                )
                            }

                            // 3. Defterlerim Rafı (Ahşap/Yüzey Raf Çizgili Yatay Raf)
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                NotebookShelfSection(
                                    notebooks = uiState.notebooks,
                                    selectedNotebookId = uiState.selectedNotebookId,
                                    noteCountByNotebook = uiState.noteCountByNotebook,
                                    lockedNotebookIds = uiState.lockedNotebookIds,
                                    notebookCovers = uiState.notebookCovers,
                                    onSelectNotebook = { targetId ->
                                        requireNotebookUnlock(targetId) {
                                            viewModel.selectNotebook(targetId)
                                        }
                                    },
                                    onLongPressNotebook = { editingNotebook = it },
                                    onAddNotebookClick = { showCreateNotebookDialog = true }
                                )
                            }

                            // 4. Son Notlar Başlığı
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sectionTitle = uiState.notebooks
                                        .firstOrNull { it.id == uiState.selectedNotebookId }
                                        ?.title
                                        ?.let { "$it Notları" }
                                        ?: "Son Notlar"
                                    Text(
                                        text = sectionTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${uiState.notes.size} not",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (uiState.notes.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    EmptyStateCard(
                                        title = "Henüz not yok",
                                        subtitle = "Sağ alttaki + butonuna dokunarak yeni not oluşturabilir veya PDF/Office belgesi içe aktarabilirsin."
                                    )
                                }
                            } else {
                                items(uiState.notes, key = { it.id }) { note ->
                                    NoteGridCard(
                                        note = note,
                                        tags = uiState.tagsByNoteId[note.id].orEmpty(),
                                        onClick = {
                                            requireNotebookUnlock(note.notebookId) {
                                                onOpenNote(note.id)
                                            }
                                        },
                                        onMoveToTrash = { viewModel.moveNoteToTrash(note.id) }
                                    )
                                }
                            }
                        }
                    }

                    HomeTab.NOTEBOOKS -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (isLandscapeOrTablet) 4 else 2),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Defterlerim",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!isLandscapeOrTablet) {
                                        IconButton(onClick = onOpenSettings) {
                                            Icon(Icons.Rounded.Settings, contentDescription = "Ayarlar")
                                        }
                                    }
                                }
                            }
                            items(uiState.notebooks, key = { it.id }) { nb ->
                                RealisticNotebookCard(
                                    notebook = nb,
                                    noteCount = uiState.noteCountByNotebook[nb.id] ?: 0,
                                    isSelected = nb.id == uiState.selectedNotebookId,
                                    isLocked = nb.id in uiState.lockedNotebookIds,
                                    coverStyle = uiState.notebookCovers[nb.id] ?: NotebookCoverStyle(),
                                    onClick = {
                                        requireNotebookUnlock(nb.id) {
                                            viewModel.selectNotebook(nb.id)
                                            activeTab = HomeTab.HOME
                                        }
                                    },
                                    onLongClick = { editingNotebook = nb },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    HomeTab.TRASH -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Çöp Kutusu",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Silinen notlar 30 gün sonra otomatik temizlenir.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (uiState.trashedNotes.isNotEmpty()) {
                                        OutlinedButton(onClick = { showEmptyTrashDialog = true }) {
                                            Text(stringResource(R.string.home_trash_empty_action))
                                        }
                                    }
                                }
                            }

                            if (uiState.trashedNotes.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    EmptyStateCard(
                                        title = "Çöp kutusu boş",
                                        subtitle = "Sildiğiniz notlar burada 30 gün boyunca güvenle saklanır."
                                    )
                                }
                            } else {
                                items(uiState.trashedNotes, key = { it.id }) { note ->
                                    TrashedNoteCard(
                                        note = note,
                                        onRestore = { viewModel.restoreNoteFromTrash(note.id) },
                                        onDeleteForever = { viewModel.deleteNotePermanently(note.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Diyaloglar ---
    if (showCreateNotebookDialog) {
        com.inknote.app.ui.components.NotebookCreatorStudioDialog(
            onDismiss = { showCreateNotebookDialog = false },
            onCreate = { config ->
                showCreateNotebookDialog = false
                viewModel.createNotebookFromStudio(
                    config = config,
                    onRequirePinSetup = { createdId ->
                        pinPendingAction = { viewModel.setNotebookLocked(createdId, true) }
                        pinDialogMode = "CREATE"
                    }
                )
            }
        )
    }

    editingNotebook?.let { nb ->
        val isNbLocked = nb.id in uiState.lockedNotebookIds
        val currentCover = uiState.notebookCovers[nb.id] ?: NotebookCoverStyle()
        NotebookEditorDialog(
            title = "Defteri Düzenle",
            initialName = nb.title,
            initialColorHex = nb.coverColorHex,
            initialPattern = currentCover.pattern,
            hasCoverPhoto = !currentCover.coverImagePath.isNullOrBlank(),
            isLocked = isNbLocked,
            onToggleLock = {
                editingNotebook = null
                if (isNbLocked) {
                    pinPendingAction = { viewModel.setNotebookLocked(nb.id, false) }
                    pinDialogMode = "UNLOCK"
                } else if (uiState.notebookLockPin.isNullOrBlank()) {
                    pinPendingAction = { viewModel.setNotebookLocked(nb.id, true) }
                    pinDialogMode = "CREATE"
                } else {
                    viewModel.setNotebookLocked(nb.id, true)
                }
            },
            onDismiss = { editingNotebook = null },
            onDelete = {
                editingNotebook = null
                deletingNotebook = nb
            },
            onConfirm = { name, hex ->
                viewModel.updateNotebook(nb, name, hex)
                editingNotebook = null
            },
            onConfirmCoverStyle = { pattern, pickedUri, clearPhoto ->
                viewModel.updateNotebookCover(nb.id, pattern, pickedUri, clearPhoto)
            }
        )
    }

    pinDialogMode?.let { mode ->
        NotebookPinDialog(
            isCreateMode = mode == "CREATE",
            onVerifyPin = { enteredPin -> viewModel.verifyNotebookPin(enteredPin) },
            onPinConfirmed = { enteredPin ->
                if (mode == "CREATE") {
                    viewModel.setNotebookLockPin(enteredPin)
                }
                val action = pinPendingAction
                pinDialogMode = null
                pinPendingAction = null
                action?.invoke()
            },
            onDismiss = {
                pinDialogMode = null
                pinPendingAction = null
            }
        )
    }

    deletingNotebook?.let { nb ->
        AlertDialog(
            onDismissRequest = { deletingNotebook = null },
            title = { Text(stringResource(R.string.notebook_delete_title)) },
            text = { Text("\"${nb.title}\" defteri ve içindeki tüm notlar kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteNotebook(nb.id)
                    deletingNotebook = null
                }) { Text(stringResource(R.string.edit_text_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotebook = null }) { Text(stringResource(R.string.clear_dialog_cancel)) }
            }
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text(stringResource(R.string.home_trash_empty_title)) },
            text = { Text(stringResource(R.string.home_trash_empty_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.emptyTrash()
                    showEmptyTrashDialog = false
                }) { Text(stringResource(R.string.home_delete_permanently), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) { Text(stringResource(R.string.clear_dialog_cancel)) }
            }
        )
    }

    availableUpdate?.let { release ->
        val cleanNotes = remember(release.releaseNotes) {
            release.releaseNotes
                .lines()
                .map { it.trim() }
                .filter { line ->
                    line.isNotBlank() &&
                        !line.startsWith("![") &&
                        !line.startsWith("<img") &&
                        !line.startsWith("---")
                }
                .map { line ->
                    val stripped = line
                        .replace(Regex("^#{1,6}\\s*"), "")
                        .replace("**", "")
                        .replace("__", "")
                        .replace("`", "")
                        .trim()
                    when {
                        stripped.startsWith("- ") -> "• ${stripped.removePrefix("- ").trim()}"
                        stripped.startsWith("* ") -> "• ${stripped.removePrefix("* ").trim()}"
                        else -> stripped
                    }
                }
                .joinToString("\n")
                .ifBlank { "Yeni özellikler, güvenlik ve performans iyileştirmeleri." }
        }
        val sizeMbText = if (release.apkSizeBytes > 0L) {
            String.format(java.util.Locale("tr", "TR"), "%.1f MB", release.apkSizeBytes / (1024f * 1024f))
        } else null

        AlertDialog(
            onDismissRequest = { if (updateProgress == null) viewModel.dismissUpdateDialog() },
            shape = RoundedCornerShape(28.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Yeni Güncelleme Hazır",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = buildString {
                                append("v${release.versionName}")
                                if (sizeMbText != null) append("  •  $sizeMbText")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = cleanNotes,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(20.dp),
                    onClick = { viewModel.downloadAndInstallAvailableUpdate(context) }
                ) {
                    Text(stringResource(R.string.home_update_download), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = viewModel::skipAvailableUpdate) {
                        Text(stringResource(R.string.action_skip), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = viewModel::dismissUpdateDialog) {
                        Text(stringResource(R.string.action_later))
                    }
                }
            }
        )
    }
}

/**
 * Google Keep / Google Drive tarzı tek satırlı, yuvarlatılmış (`28.dp`) Material 3 arama kapsülü:
 * Sol: Arama ikonu | Orta: "Notlarda ara" | Sağ: Temizle, Belge İçe Aktar, Açık/Koyu Mod, Ayarlar.
 */
@Composable
private fun GoogleTopSearchPillBar(
    query: String,
    isImporting: Boolean,
    isDarkTheme: Boolean,
    showRightSystemIcons: Boolean,
    onQueryChange: (String) -> Unit,
    onImportClick: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val pillBg = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = pillBg,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Notlarda ara",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Temizle")
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )

            // Hızlı Belge İçe Aktar (PDF/Office)
            IconButton(onClick = onImportClick, enabled = !isImporting) {
                if (isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = "PDF / Office İçe Aktar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showRightSystemIcons) {
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Açık Moda Geç" else "Koyu Moda Geç",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Ayarlar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyStatsStrip(
    totalNotes: Int,
    totalPages: Int,
    weeklyNotes: Int,
    activeDays: Int
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudyStatItem(value = "$totalNotes", label = "Toplam Not", modifier = Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
            StudyStatItem(value = "$totalPages", label = "Toplam Sayfa", modifier = Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
            StudyStatItem(value = "$weeklyNotes", label = "Bu Hafta", modifier = Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
            StudyStatItem(value = "$activeDays/7", label = "Aktif Gün", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StudyStatItem(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NotebookShelfSection(
    notebooks: List<NotebookEntity>,
    selectedNotebookId: String?,
    noteCountByNotebook: Map<String, Int>,
    lockedNotebookIds: Set<String> = emptySet(),
    notebookCovers: Map<String, NotebookCoverStyle> = emptyMap(),
    onSelectNotebook: (String?) -> Unit,
    onLongPressNotebook: (NotebookEntity) -> Unit,
    onAddNotebookClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Defterlerim",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (selectedNotebookId != null) {
                TextButton(onClick = { onSelectNotebook(null) }) {
                    Text(stringResource(R.string.action_show_all))
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(notebooks, key = { it.id }) { nb ->
                RealisticNotebookCard(
                    notebook = nb,
                    noteCount = noteCountByNotebook[nb.id] ?: 0,
                    isSelected = nb.id == selectedNotebookId,
                    isLocked = nb.id in lockedNotebookIds,
                    coverStyle = notebookCovers[nb.id] ?: NotebookCoverStyle(),
                    onClick = {
                        onSelectNotebook(if (nb.id == selectedNotebookId) null else nb.id)
                    },
                    onLongClick = { onLongPressNotebook(nb) },
                    modifier = Modifier.width(120.dp)
                )
            }

            item(key = "add_nb") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .width(104.dp)
                        .height(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onAddNotebookClick)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "Yeni Defter",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Yeni Defter",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // İnce ahşap/yüzey raf çizgisi ve yumuşak alt gölge
        val shelfHighlight = KalemtiTheme.colors.shelfHighlight
        val shelfShadow = KalemtiTheme.colors.shelfShadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(shelfHighlight, shelfShadow)))
        )
    }
}

/**
 * Sol cilt sırtı (spine), sağ elastik kapak lastiği ve dokulu kapak rengiyle gerçekçi defter kartı.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RealisticNotebookCard(
    notebook: NotebookEntity,
    noteCount: Int,
    isSelected: Boolean,
    isLocked: Boolean = false,
    coverStyle: NotebookCoverStyle = NotebookCoverStyle(),
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverColor = remember(notebook.coverColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(notebook.coverColorHex)) }
            .getOrDefault(Color(0xFF1B2A4A))
    }
    val coverBitmap = remember(coverStyle.coverImagePath) {
        coverStyle.coverImagePath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                    var sample = 1
                    while ((opts.outWidth / sample) > 512 || (opts.outHeight / sample) > 512) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(
                        f.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )?.asImageBitmap()
                }.getOrNull()
            } else null
        }
    }
    val spineColor = remember(coverColor) {
        Color(
            red = (coverColor.red * 0.72f).coerceIn(0f, 1f),
            green = (coverColor.green * 0.72f).coerceIn(0f, 1f),
            blue = (coverColor.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    Box(
        modifier = modifier
            .height(148.dp)
            .shadow(if (isSelected) 8.dp else 4.dp, RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 5.dp, bottomStart = 5.dp))
            .clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 5.dp, bottomStart = 5.dp))
            .background(coverColor)
            .then(
                if (isSelected) {
                    Modifier.border(
                        2.5.dp,
                        MaterialTheme.colorScheme.secondary,
                        RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 5.dp, bottomStart = 5.dp)
                    )
                } else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        // Özel Kapak Fotoğrafı veya Vektörel Kapak Deseni
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = notebook.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )
        } else if (coverStyle.pattern != NotebookCoverPattern.SOLID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val patternCol = Color.White.copy(alpha = 0.14f)
                when (coverStyle.pattern) {
                    NotebookCoverPattern.SOLID -> Unit
                    NotebookCoverPattern.DIAGONAL -> {
                        val step = 14.dp.toPx()
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(patternCol, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1.6f)
                            x += step
                        }
                    }
                    NotebookCoverPattern.DOTS -> {
                        val step = 14.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            var x = step
                            while (x < size.width) {
                                drawCircle(patternCol, radius = 2.2f, center = Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    NotebookCoverPattern.GEOMETRIC -> {
                        val step = 22.dp.toPx()
                        var y = 0f
                        while (y < size.height + step) {
                            var x = 0f
                            while (x < size.width + step) {
                                drawLine(patternCol, Offset(x, y), Offset(x + step, y + step), 1.4f)
                                drawLine(patternCol, Offset(x + step, y), Offset(x, y + step), 1.4f)
                                x += step
                            }
                            y += step
                        }
                    }
                    NotebookCoverPattern.WAVES -> {
                        val step = 18.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            drawCircle(
                                color = patternCol,
                                radius = size.width * 0.65f,
                                center = Offset(size.width * 0.85f, y),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f)
                            )
                            y += step
                        }
                    }
                    NotebookCoverPattern.LINEN -> {
                        val step = 8.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            drawLine(patternCol.copy(alpha = 0.09f), Offset(x, 0f), Offset(x, size.height), 1.1f)
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(patternCol.copy(alpha = 0.09f), Offset(0f, y), Offset(size.width, y), 1.1f)
                            y += step
                        }
                    }
                    NotebookCoverPattern.MINIMAL_FRAME -> {
                        val p = 14.dp.toPx()
                        drawRoundRect(
                            color = patternCol.copy(alpha = 0.30f),
                            topLeft = Offset(p + 8.dp.toPx(), p),
                            size = androidx.compose.ui.geometry.Size(size.width - p * 2 - 8.dp.toPx(), size.height - p * 2),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8f)
                        )
                    }
                    NotebookCoverPattern.ACADEMIC_BAND -> {
                        drawRect(
                            color = Color.White.copy(alpha = 0.16f),
                            topLeft = Offset(0f, size.height * 0.56f),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.18f)
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.30f),
                            start = Offset(0f, size.height * 0.56f),
                            end = Offset(size.width, size.height * 0.56f),
                            strokeWidth = 2f
                        )
                    }
                    NotebookCoverPattern.MOSAIC -> {
                        val step = 18.dp.toPx()
                        var row = 0
                        var y = 0f
                        while (y < size.height) {
                            var col = 0
                            var x = 0f
                            while (x < size.width) {
                                if ((row + col) % 2 == 0) {
                                    drawRect(
                                        color = patternCol.copy(alpha = 0.10f),
                                        topLeft = Offset(x, y),
                                        size = androidx.compose.ui.geometry.Size(step, step)
                                    )
                                }
                                x += step; col++
                            }
                            y += step; row++
                        }
                    }
                    NotebookCoverPattern.STARLIGHT -> {
                        val pts = listOf(
                            0.28f to 0.22f, 0.74f to 0.18f, 0.58f to 0.38f,
                            0.82f to 0.52f, 0.36f to 0.64f, 0.68f to 0.78f, 0.44f to 0.85f
                        )
                        pts.forEachIndexed { i, (fx, fy) ->
                            val r = if (i % 2 == 0) 3.2f else 2.0f
                            drawCircle(Color.White.copy(alpha = 0.32f), radius = r, center = Offset(size.width * fx, size.height * fy))
                        }
                    }
                }
            }
        }

        // Sol cilt sırtı (spine) + ince dikiş çizgisi
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(14.dp)
                .background(spineColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 15.dp)
                .fillMaxHeight()
                .width(1.dp)
                .background(Color.White.copy(alpha = 0.16f))
        )

        // Sağ elastik kapak lastiği (elastic band)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .fillMaxHeight()
                .width(5.dp)
                .background(Color.Black.copy(alpha = 0.28f))
        )

        // Defter başlığı ve not sayısı
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = notebook.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFBF9F5),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.24f)
                ) {
                    Text(
                        text = "$noteCount sayfa",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFEFE9DD),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (isLocked) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.35f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Kilitli Defter",
                            tint = Color(0xFFFFE082),
                            modifier = Modifier
                                .padding(4.dp)
                                .size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Daha önce dikey (360x480) kaydedilmiş yatay PDF / 16:9 küçük önizlemelerin altındaki
 * boş beyaz dolguyu alttan yukarıya tarayarak tespit eder ve yalnızca yatay slayt
 * içeriğini temiz bir yatay [Bitmap] olarak kırpar.
 */
private fun extractLandscapeSlideIfPadded(bitmap: Bitmap): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0 || w > h) return bitmap

    val sampleStepX = (w / 24).coerceAtLeast(1)
    val rowPixels = IntArray(w)
    var lastContentRow = h - 1
    while (lastContentRow >= 0) {
        bitmap.getPixels(rowPixels, 0, w, 0, lastContentRow, w, 1)
        var isUniformNearWhite = true
        var x = 0
        while (x < w) {
            val px = rowPixels[x]
            val a = (px ushr 24) and 0xFF
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val isNearWhite = a < 16 || (r >= 242 && g >= 242 && b >= 240)
            if (!isNearWhite) {
                isUniformNearWhite = false
                break
            }
            x += sampleStepX
        }
        if (!isUniformNearWhite) break
        lastContentRow--
    }

    val contentHeight = (lastContentRow + 1).coerceAtLeast(1)
    val emptyBottomFraction = (h - contentHeight).toFloat() / h.toFloat()
    if (emptyBottomFraction >= 0.32f && w > contentHeight * 1.12f) {
        val cropHeight = contentHeight.coerceIn(1, h)
        val cropped = Bitmap.createBitmap(bitmap, 0, 0, w, cropHeight)
        if (cropped !== bitmap) {
            bitmap.recycle()
        }
        return cropped
    }
    return bitmap
}

@Composable
private fun NoteGridCard(
    note: NotePageEntity,
    tags: List<String> = emptyList(),
    onClick: () -> Unit,
    onMoveToTrash: () -> Unit
) {
    val hasAudio = !note.audioFilePath.isNullOrBlank() ||
        (note.audioRecordingsJson.isNotBlank() && note.audioRecordingsJson != "[]")
    val hasImages = note.imagesJson.isNotBlank() && note.imagesJson != "[]"
    val hasPdfBg = note.backgroundImagesJson.isNotBlank() && note.backgroundImagesJson != "[]"
    val shouldCheckLandscapeCrop = hasPdfBg || note.pageFormat == PageFormat.WIDESCREEN_16_9.name

    val thumbBitmap = remember(note.thumbnailPath, note.updatedAt) {
        note.thumbnailPath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                    var sample = 1
                    while ((opts.outWidth / sample) > 512 || (opts.outHeight / sample) > 512) {
                        sample *= 2
                    }
                    val decoded = BitmapFactory.decodeFile(
                        f.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    ) ?: return@runCatching null
                    val finalBitmap = if (shouldCheckLandscapeCrop) {
                        extractLandscapeSlideIfPadded(decoded)
                    } else {
                        decoded
                    }
                    finalBitmap.asImageBitmap()
                }.getOrNull()
            } else null
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (KalemtiTheme.colors.isDark) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (KalemtiTheme.colors.isDark) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column {
            // Kağıt önizlemesi (Thumbnail veya dinamik vektörel kağıt stili — sayfa oranı korunur)
            val isDark = KalemtiTheme.colors.isDark
            val isLandscapeThumb = thumbBitmap != null && thumbBitmap.width > thumbBitmap.height
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            isLandscapeThumb -> MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (isDark) 0.45f else 0.55f
                            )
                            isDark -> Color(0xFF1A1C20)
                            else -> Color(0xFFF1F3F6)
                        }
                    )
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    )
            ) {
                if (thumbBitmap != null) {
                    if (isLandscapeThumb) {
                        val slideAspectRatio = remember(thumbBitmap) {
                            (thumbBitmap.width.toFloat() / thumbBitmap.height.coerceAtLeast(1).toFloat())
                                .coerceIn(1.01f, 3.0f)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDark) 0.75f else 0.9f
                                )
                            ),
                            shadowElevation = if (isDark) 2.dp else 3.dp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .aspectRatio(slideAspectRatio)
                        ) {
                            Image(
                                bitmap = thumbBitmap,
                                contentDescription = note.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = note.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                    }
                } else {
                    MiniPaperPreview(
                        paperStyle = runCatching { PaperStyle.valueOf(note.paperStyle) }.getOrDefault(PaperStyle.BLANK),
                        paperTheme = runCatching { PaperTheme.valueOf(note.paperTheme) }.getOrDefault(PaperTheme.WARM_CREAM),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // İçerik Rozetleri (Ses kaydı, Görsel, PDF/Belge)
                if (hasAudio || hasImages || hasPdfBg) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (hasAudio) NoteBadge(Icons.Rounded.Mic)
                        if (hasImages) NoteBadge(Icons.Rounded.Image)
                        if (hasPdfBg) NoteBadge(Icons.Rounded.PictureAsPdf)
                    }
                }
            }

            // Başlık, Son Düzenleme Zamanı ve Çöp Kutusuna Taşı
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatShortDate(note.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tags.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            tags.take(2).forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                IconButton(onClick = onMoveToTrash, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Çöp Kutusuna Taşı",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteBadge(icon: ImageVector) {
    Surface(
        shape = CircleShape,
        color = Color(0xCC1B2A4A),
        modifier = Modifier.size(22.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun MiniPaperPreview(
    paperStyle: PaperStyle,
    paperTheme: PaperTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(paperTheme.backgroundColor)) {
        val step = 18.dp.toPx()
        val lineCol = paperTheme.lineColor
        when (paperStyle) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                var y = step
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
            PaperStyle.GRID -> {
                var x = step
                while (x < size.width) {
                    drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
            PaperStyle.DOTTED -> {
                var y = step
                while (y < size.height) {
                    var x = step
                    while (x < size.width) {
                        drawCircle(lineCol, radius = 1.4f, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            PaperStyle.CORNELL -> {
                val marginCol = paperTheme.marginLineColor
                var y = size.height * 0.22f
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                drawLine(marginCol, Offset(0f, size.height * 0.20f), Offset(size.width, size.height * 0.20f), 1.4f)
                drawLine(marginCol, Offset(size.width * 0.28f, size.height * 0.20f), Offset(size.width * 0.28f, size.height * 0.80f), 1.4f)
                drawLine(marginCol, Offset(0f, size.height * 0.80f), Offset(size.width, size.height * 0.80f), 1.4f)
            }
            PaperStyle.WEEKLY_PLANNER -> {
                val marginCol = paperTheme.marginLineColor
                drawLine(marginCol, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.2f)
                for (i in 1..3) {
                    val y = size.height * (i / 4f)
                    drawLine(marginCol, Offset(0f, y), Offset(size.width, y), 1.2f)
                }
            }
            PaperStyle.MUSIC_STAFF -> {
                val st = 4.dp.toPx()
                var g = 14.dp.toPx()
                while (g + st * 4f < size.height) {
                    for (s in 0 until 5) {
                        drawLine(lineCol, Offset(8f, g + s * st), Offset(size.width - 8f, g + s * st), 0.9f)
                    }
                    g += st * 8.5f
                }
            }
            PaperStyle.ISOMETRIC -> {
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(lineCol, Offset(x, 0f), Offset(x + size.height * 0.58f, size.height), 0.9f)
                    drawLine(lineCol, Offset(x, 0f), Offset(x - size.height * 0.58f, size.height), 0.9f)
                    x += step * 1.15f
                }
            }
            PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES -> {
                drawLine(lineCol, Offset(0f, size.height * 0.20f), Offset(size.width, size.height * 0.20f), 1.6f)
                drawLine(lineCol, Offset(size.width * 0.35f, size.height * 0.20f), Offset(size.width * 0.35f, size.height), 1.4f)
                var y = size.height * 0.20f + step
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            PaperStyle.TWO_COLUMN -> {
                drawLine(lineCol, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.6f)
                var y = step
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            PaperStyle.THREE_COLUMN -> {
                drawLine(lineCol, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.5f)
                drawLine(lineCol, Offset(size.width * (2f / 3f), 0f), Offset(size.width * (2f / 3f), size.height), 1.5f)
                var y = step
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            PaperStyle.CORNELL_GRID -> {
                val hy = size.height * 0.16f
                val sy = size.height * 0.80f
                var x = step
                while (x < size.width) {
                    drawLine(lineCol, Offset(x, hy), Offset(x, sy), 0.85f)
                    x += step
                }
                var y = hy + step
                while (y < sy) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), 0.85f)
                    y += step
                }
                drawLine(paperTheme.marginLineColor, Offset(0f, hy), Offset(size.width, hy), 1.5f)
                drawLine(paperTheme.marginLineColor, Offset(0f, sy), Offset(size.width, sy), 1.5f)
                drawLine(paperTheme.marginLineColor, Offset(size.width * 0.28f, hy), Offset(size.width * 0.28f, sy), 1.5f)
            }
            PaperStyle.ENGINEERING_GRID -> {
                val fine = (step * 0.5f).coerceAtLeast(4f)
                var x = fine
                var i = 1
                while (x < size.width) {
                    drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), if (i % 4 == 0) 1.5f else 0.7f)
                    x += fine; i++
                }
                var y = fine
                var j = 1
                while (y < size.height) {
                    drawLine(lineCol, Offset(0f, y), Offset(size.width, y), if (j % 4 == 0) 1.5f else 0.7f)
                    y += fine; j++
                }
            }
        }
    }
}

@Composable
private fun TrashedNoteCard(
    note: NotePageEntity,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Silindi: ${formatShortDate(note.deletedAt ?: note.updatedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onRestore) {
                    Icon(
                        Icons.Rounded.RestoreFromTrash,
                        contentDescription = "Geri Yükle",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDeleteForever) {
                    Icon(
                        Icons.Rounded.DeleteForever,
                        contentDescription = "Kalıcı Sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandableHomeFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onNewBlankNote: () -> Unit,
    onImportDocument: () -> Unit,
    onNewNotebook: () -> Unit
) {
    val isDark = KalemtiTheme.colors.isDark
    val actionBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val actionContent = MaterialTheme.colorScheme.onSurface
    val actionIconTint = MaterialTheme.colorScheme.primary

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExtendedFloatingActionButton(
                    onClick = onNewNotebook,
                    icon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = actionIconTint) },
                    text = { Text(stringResource(R.string.home_new_notebook), color = actionContent) },
                    containerColor = actionBg,
                    contentColor = actionContent
                )
                ExtendedFloatingActionButton(
                    onClick = onImportDocument,
                    icon = { Icon(Icons.Rounded.Description, contentDescription = null, tint = actionIconTint) },
                    text = { Text(stringResource(R.string.home_import_document), color = actionContent) },
                    containerColor = actionBg,
                    contentColor = actionContent
                )
                ExtendedFloatingActionButton(
                    onClick = onNewBlankNote,
                    icon = { Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = null, tint = actionIconTint) },
                    text = { Text(stringResource(R.string.home_new_blank_note), color = actionContent) },
                    containerColor = actionBg,
                    contentColor = actionContent
                )
            }
        }

        FloatingActionButton(
            onClick = onToggle,
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = "Yeni Ekle"
            )
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotebookEditorDialog(
    title: String,
    initialName: String,
    initialColorHex: String,
    initialPattern: NotebookCoverPattern = NotebookCoverPattern.SOLID,
    hasCoverPhoto: Boolean = false,
    isLocked: Boolean = false,
    onToggleLock: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (String, String) -> Unit,
    onConfirmCoverStyle: ((NotebookCoverPattern, Uri?, Boolean) -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedHex by remember { mutableStateOf(initialColorHex) }
    var selectedPattern by remember { mutableStateOf(initialPattern) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var clearPhoto by remember { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }

    val coverPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            clearPhoto = false
        }
    }

    val selectedColorObj = remember(selectedHex) {
        runCatching { Color(android.graphics.Color.parseColor(selectedHex)) }.getOrDefault(Color(0xFF0F172A))
    }
    val isCustomSelected = remember(selectedHex) {
        NotebookCoverPalette.none { it.equals(selectedHex, ignoreCase = true) }
    }
    val rainbowBrush = remember {
        Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.notebook_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.notebook_cover_color), style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = selectedHex.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NotebookCoverPalette.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        val selected = hex.equals(selectedHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                                .clickable { selectedHex = hex }
                        )
                    }

                    // Özel Renk Seçici (+) Butonu
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(2.2.dp, rainbowBrush, CircleShape)
                            .clickable { showCustomColorPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isCustomSelected) selectedColorObj else MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Özel Kapak Rengi Seç",
                                tint = if (isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (onConfirmCoverStyle != null) {
                    Text(stringResource(R.string.home_notebook_cover_pattern), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NotebookCoverPattern.entries.forEach { pat ->
                            FilterChip(
                                selected = selectedPattern == pat,
                                onClick = { selectedPattern = pat },
                                label = { Text(pat.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                coverPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (pickedPhotoUri != null || (hasCoverPhoto && !clearPhoto)) "Fotoğrafı Değiştir" else "Kapak Fotoğrafı",
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        }
                        if (pickedPhotoUri != null || (hasCoverPhoto && !clearPhoto)) {
                            TextButton(
                                onClick = {
                                    pickedPhotoUri = null
                                    clearPhoto = true
                                }
                            ) {
                                Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (onToggleLock != null) {
                    OutlinedButton(
                        onClick = onToggleLock,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isLocked) "Defter Kilidini Kaldır" else "Defteri PIN ile Kilitle")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmCoverStyle?.invoke(selectedPattern, pickedPhotoUri, clearPhoto)
                    onConfirm(name, selectedHex)
                },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.edit_text_save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.edit_text_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
            }
        }
    )

    if (showCustomColorPicker) {
        ColorPickerDialog(
            initialColor = selectedColorObj,
            recentCustomColors = emptyList(),
            onConfirm = { picked ->
                val rgb = picked.toArgb() and 0x00FFFFFF
                selectedHex = String.format(Locale.US, "#%06X", rgb)
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false }
        )
    }
}

private fun computeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi çalışmalar"
        else -> "İyi akşamlar"
    }
}

private fun formatTurkishDate(): String {
    val fmt = SimpleDateFormat("EEEE, d MMMM", Locale("tr", "TR"))
    val raw = fmt.format(Date())
    return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("tr", "TR")) else it.toString() }
}

private fun formatShortDate(ms: Long): String {
    return SimpleDateFormat("d MMM, HH:mm", Locale("tr", "TR")).format(Date(ms))
}

@Composable
private fun NotebookPinDialog(
    isCreateMode: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    onPinConfirmed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isCreateMode) "4 Haneli PIN Oluştur" else "Kilitli Defter",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isCreateMode) {
                        "Özel defterlerinizi korumak için 4 haneli sayısal bir PIN belirleyin."
                    } else {
                        "Devam etmek için 4 haneli defter PIN'inizi girin."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        pinInput = digits
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.home_pin_label)) },
                    singleLine = true,
                    enabled = !isVerifying,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    isError = errorText != null,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = pinInput.length == 4 && !isVerifying,
                onClick = {
                    if (isCreateMode) {
                        onPinConfirmed(pinInput)
                    } else {
                        isVerifying = true
                        errorText = null
                        scope.launch {
                            val verified = onVerifyPin(pinInput)
                            isVerifying = false
                            if (verified) {
                                onPinConfirmed(pinInput)
                            } else {
                                errorText = "PIN hatalı, tekrar deneyin."
                                pinInput = ""
                            }
                        }
                    }
                }
            ) {
                Text(
                    if (isVerifying) "Doğrulanıyor..."
                    else if (isCreateMode) "PIN'i Kaydet"
                    else "Kilidi Aç"
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isVerifying, onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}
