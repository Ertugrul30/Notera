package com.inknote.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inknote.app.data.entity.NotePageEntity
import com.inknote.app.data.entity.NotebookEntity
import com.inknote.app.data.preferences.AppThemeMode
import com.inknote.app.data.preferences.NotebookCoverPattern
import com.inknote.app.data.preferences.NotebookCoverStyle
import com.inknote.app.data.preferences.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.data.serializer.NoteContentSerializer
import com.inknote.app.export.DocumentImportManager
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.update.AppUpdateManager
import com.inknote.app.update.AppUpdateState
import com.inknote.app.update.UpdateReleaseInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeNoteFilter(val label: String) {
    ALL("Tümü"),
    RECENT("Son Düzenlenenler"),
    WITH_AUDIO("Ses Kayıtlılar")
}

@Immutable
data class HomeUiState(
    val notebooks: List<NotebookEntity> = emptyList(),
    val selectedNotebookId: String? = null,
    val noteCountByNotebook: Map<String, Int> = emptyMap(),
    val notes: List<NotePageEntity> = emptyList(),
    val trashedNotes: List<NotePageEntity> = emptyList(),
    val selectedFilter: HomeNoteFilter = HomeNoteFilter.ALL,
    val searchQuery: String = "",
    val isImportingDocument: Boolean = false,
    val importStatusMessage: String? = null,
    val lockedNotebookIds: Set<String> = emptySet(),
    val notebookLockPin: String? = null,
    val selectedTag: String? = null,
    val allTags: List<String> = emptyList(),
    val tagsByNoteId: Map<String, List<String>> = emptyMap(),
    val notebookCovers: Map<String, NotebookCoverStyle> = emptyMap(),
    val totalNotesCount: Int = 0,
    val totalPagesCount: Int = 0,
    val notesEditedThisWeek: Int = 0,
    val activeDaysThisWeek: Int = 0
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = NoteRepository(appContext)
    private val settingsStore = SettingsDataStore(appContext)

    private val selectedNotebookId = MutableStateFlow<String?>(null)
    private val selectedFilter = MutableStateFlow(HomeNoteFilter.ALL)
    private val selectedTag = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isImportingDocument = MutableStateFlow(false)
    private val importStatusMessage = MutableStateFlow<String?>(null)
    private val _availableUpdate = MutableStateFlow<UpdateReleaseInfo?>(null)
    val availableUpdate: StateFlow<UpdateReleaseInfo?> = _availableUpdate
    private val _updateDownloadProgress = MutableStateFlow<Float?>(null)
    val updateDownloadProgress: StateFlow<Float?> = _updateDownloadProgress

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeNotebooks(),
        repository.observeAllNotes(),
        repository.observeTrashedNotes(),
        combine(selectedNotebookId, selectedFilter, searchQuery, selectedTag) { nb, filter, q, tag ->
            listOf(nb, filter, q, tag)
        },
        combine(isImportingDocument, importStatusMessage, settingsStore.settingsFlow) { imp, msg, st -> Triple(imp, msg, st) }
    ) { notebooks, allNotes, trashedNotes, filtersList, (importing, statusMsg, appSettings) ->
        val activeNotebookId = filtersList[0] as String?
        val filter = filtersList[1] as HomeNoteFilter
        val query = filtersList[2] as String
        val activeTag = filtersList[3] as String?

        val validNotebookId = activeNotebookId?.takeIf { id -> notebooks.any { it.id == id } }
        val countMap = allNotes.groupingBy { it.notebookId }.eachCount()
        val tagsMap = appSettings.noteTags
        val activeNoteIds = allNotes.mapTo(HashSet()) { it.id }
        val uniqueTags = tagsMap
            .filterKeys { it in activeNoteIds }
            .values
            .flatten()
            .distinct()
            .sorted()
        val validTag = activeTag?.takeIf { it in uniqueTags }

        val byNotebook = if (validNotebookId == null) {
            allNotes
        } else {
            allNotes.filter { it.notebookId == validNotebookId }
        }

        val byTag = if (validTag == null) {
            byNotebook
        } else {
            byNotebook.filter { note -> validTag in tagsMap[note.id].orEmpty() }
        }

        val byFilter = when (filter) {
            HomeNoteFilter.ALL -> byTag
            HomeNoteFilter.RECENT -> {
                val weekAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
                byTag.filter { it.updatedAt >= weekAgo }.ifEmpty { byTag.take(8) }
            }
            HomeNoteFilter.WITH_AUDIO -> byTag.filter { note ->
                !note.audioFilePath.isNullOrBlank() ||
                    (note.audioRecordingsJson.isNotBlank() && note.audioRecordingsJson != "[]")
            }
        }

        val trimmedQuery = query.trim().lowercase().removePrefix("#")
        val filteredNotes = if (trimmedQuery.isEmpty()) {
            byFilter
        } else {
            byFilter.filter { note ->
                note.title.lowercase().contains(trimmedQuery) ||
                    note.recognizedIndexText.lowercase().contains(trimmedQuery) ||
                    tagsMap[note.id].orEmpty().any { it.contains(trimmedQuery) } ||
                    NoteContentSerializer.decodeTextBlocks(note.textBlocksJson)
                        .any { block -> block.text.lowercase().contains(trimmedQuery) }
            }
        }

        val weekCutoffMs = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        val weeklyNotes = allNotes.filter { it.updatedAt >= weekCutoffMs }
        val cal = Calendar.getInstance()
        val distinctDays = weeklyNotes.map { note ->
            cal.timeInMillis = note.updatedAt
            cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        }.toSet().size
        val totalPages = allNotes.sumOf { it.pageCount.coerceAtLeast(1) }

        HomeUiState(
            notebooks = notebooks,
            selectedNotebookId = validNotebookId,
            noteCountByNotebook = countMap,
            notes = filteredNotes,
            trashedNotes = trashedNotes,
            selectedFilter = filter,
            searchQuery = query,
            isImportingDocument = importing,
            importStatusMessage = statusMsg,
            lockedNotebookIds = appSettings.lockedNotebookIds,
            notebookLockPin = appSettings.notebookLockPin,
            selectedTag = validTag,
            allTags = uniqueTags,
            tagsByNoteId = tagsMap,
            notebookCovers = appSettings.notebookCovers,
            totalNotesCount = allNotes.size,
            totalPagesCount = totalPages,
            notesEditedThisWeek = weeklyNotes.size,
            activeDaysThisWeek = distinctDays
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            runCatching {
                repository.ensureDefaultNotebook()
                val settings = settingsStore.settingsFlow.first()
                migrateLegacyNotebookPin(settings.notebookLockPin)
                repository.purgeExpiredTrash(settings.trashRetentionDays)
                if (settings.autoCheckUpdates && settings.updateRepoSlug.isNotBlank()) {
                    val res = AppUpdateManager.checkForUpdate(appContext, settings.updateRepoSlug)
                    if (res is AppUpdateState.Available &&
                        res.release.versionName != settings.dismissedUpdateVersion
                    ) {
                        _availableUpdate.value = res.release
                    }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
        _updateDownloadProgress.value = null
    }

    fun skipAvailableUpdate() {
        val version = _availableUpdate.value?.versionName ?: return
        _availableUpdate.value = null
        _updateDownloadProgress.value = null
        viewModelScope.launch {
            settingsStore.setDismissedUpdateVersion(version)
        }
    }

    fun downloadAndInstallAvailableUpdate(activityContext: android.content.Context) {
        val release = _availableUpdate.value ?: return
        val opened = AppUpdateManager.openReleaseInBrowser(activityContext, release.apkDownloadUrl)
        if (opened) {
            _availableUpdate.value = null
        } else {
            importStatusMessage.value = "Güncelleme sayfası tarayıcıda açılamadı."
        }
    }

    fun selectNotebook(notebookId: String?) {
        selectedNotebookId.value = notebookId
    }

    fun selectFilter(filter: HomeNoteFilter) {
        selectedFilter.value = filter
    }

    fun selectTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun clearImportStatusMessage() {
        importStatusMessage.value = null
    }

    fun setNotebookLockPin(pin: String) {
        viewModelScope.launch {
            val hashed = withContext(Dispatchers.Default) {
                com.inknote.app.security.PinSecurity.hashPin(pin)
            }
            settingsStore.setNotebookLockPin(hashed)
        }
    }

    /**
     * Verifies the entered notebook PIN off the main thread and upgrades legacy hashes
     * (plaintext or the old 10,000-iteration format) to the current PBKDF2 format.
     */
    suspend fun verifyNotebookPin(enteredPin: String): Boolean {
        val storedPin = settingsStore.settingsFlow.first().notebookLockPin ?: return false
        val result = withContext(Dispatchers.Default) {
            com.inknote.app.security.PinSecurity.verifyPinDetailed(enteredPin, storedPin)
        }
        if (result.matches && result.needsRehash) {
            val hashed = withContext(Dispatchers.Default) {
                com.inknote.app.security.PinSecurity.hashPin(enteredPin)
            }
            settingsStore.setNotebookLockPin(hashed)
        }
        return result.matches
    }

    private suspend fun migrateLegacyNotebookPin(storedPin: String?) {
        val legacyPin = storedPin ?: return
        if (!com.inknote.app.security.PinSecurity.isLegacyPlaintext(legacyPin)) return
        val hashed = withContext(Dispatchers.Default) {
            com.inknote.app.security.PinSecurity.hashPin(legacyPin)
        }
        settingsStore.setNotebookLockPin(hashed)
    }

    fun setNotebookLocked(notebookId: String, locked: Boolean) {
        viewModelScope.launch {
            settingsStore.setNotebookLocked(notebookId, locked)
            importStatusMessage.value = if (locked) "Defter kilitlendi." else "Defter kilidi kaldırıldı."
        }
    }

    fun updateNotebookCover(
        notebookId: String,
        pattern: NotebookCoverPattern,
        pickedImageUri: Uri? = null,
        clearImage: Boolean = false
    ) {
        viewModelScope.launch {
            val existing = uiState.value.notebookCovers[notebookId] ?: NotebookCoverStyle()
            val finalPath = when {
                clearImage -> {
                    existing.coverImagePath?.let { runCatching { File(it).delete() } }
                    null
                }
                pickedImageUri != null -> withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(appContext.filesDir, "notebook_covers").apply { mkdirs() }
                        val outFile = File(dir, "cover_${notebookId}_${System.currentTimeMillis()}.jpg")
                        appContext.contentResolver.openInputStream(pickedImageUri)?.use { input ->
                            FileOutputStream(outFile).use { output -> input.copyTo(output) }
                        }
                        existing.coverImagePath?.let { old -> if (old != outFile.absolutePath) File(old).delete() }
                        outFile.absolutePath
                    }.getOrNull()
                }
                else -> existing.coverImagePath
            }
            settingsStore.setNotebookCoverStyle(
                notebookId = notebookId,
                style = NotebookCoverStyle(
                    patternName = pattern.name,
                    coverImagePath = finalPath
                )
            )
        }
    }

    fun createNotebook(title: String, coverColorHex: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val notebook = NotebookEntity(title = clean, coverColorHex = coverColorHex)
            repository.saveNotebook(notebook)
            selectedNotebookId.value = notebook.id
        }
    }

    fun createNotebookFromStudio(
        config: com.inknote.app.ui.components.NotebookStudioConfig,
        onRequirePinSetup: (notebookId: String) -> Unit
    ) {
        val clean = config.title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val notebook = NotebookEntity(title = clean, coverColorHex = config.coverColorHex)
            repository.saveNotebook(notebook)

            // Kapak deseni & isteğe bağlı özel fotoğraf
            updateNotebookCover(
                notebookId = notebook.id,
                pattern = config.coverPattern,
                pickedImageUri = config.coverPhotoUri,
                clearImage = false
            )

            // Deftere özel parmakla çizim ve varsayılan kağıt/sayfa tercihleri
            settingsStore.setNotebookFingerDrawing(notebook.id, config.allowFingerDrawing)
            settingsStore.setDefaultPaperStyle(config.defaultPaperStyle)
            settingsStore.setDefaultPageFormat(config.defaultPageFormat)

            selectedNotebookId.value = notebook.id

            if (config.lockWithPin) {
                if (uiState.value.notebookLockPin.isNullOrBlank()) {
                    onRequirePinSetup(notebook.id)
                } else {
                    settingsStore.setNotebookLocked(notebook.id, true)
                }
            }
            importStatusMessage.value = "\"$clean\" defteri oluşturuldu."
        }
    }

    fun updateNotebook(notebook: NotebookEntity, newTitle: String, newCoverColorHex: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveNotebook(notebook.copy(title = clean, coverColorHex = newCoverColorHex))
        }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch {
            if (selectedNotebookId.value == notebookId) {
                selectedNotebookId.value = null
            }
            repository.deleteNotebook(notebookId)
        }
    }

    fun moveNoteToTrash(noteId: String) {
        viewModelScope.launch {
            repository.moveNoteToTrash(noteId)
            importStatusMessage.value = "Not Çöp Kutusuna taşındı."
        }
    }

    fun restoreNoteFromTrash(noteId: String) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(noteId)
            importStatusMessage.value = "Not geri yüklendi."
        }
    }

    fun deleteNotePermanently(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            importStatusMessage.value = "Çöp kutusu boşaltıldı."
        }
    }

    fun toggleQuickThemeMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            settingsStore.setThemeMode(if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
        }
    }

    fun createNewNote(
        pageFormat: PageFormat? = null,
        isDarkTheme: Boolean = false,
        onNoteCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val settings = settingsStore.settingsFlow.first()
            val created = repository.createNewNote(
                notebookId = selectedNotebookId.value,
                pageFormat = pageFormat ?: settings.defaultPageFormat,
                paperStyle = settings.defaultPaperStyle,
                paperTheme = PaperTheme.CLASSIC_WHITE
            )
            onNoteCreated(created.id)
        }
    }

    fun importDocument(uri: Uri, onNoteCreated: (String) -> Unit) {
        if (isImportingDocument.value) return
        viewModelScope.launch {
            isImportingDocument.value = true
            importStatusMessage.value = "Belge işleniyor…"
            val result = DocumentImportManager.importDocument(
                context = appContext,
                uri = uri,
                notebookId = selectedNotebookId.value,
                repository = repository
            )
            isImportingDocument.value = false
            result.onSuccess { createdNote ->
                importStatusMessage.value = null
                onNoteCreated(createdNote.id)
            }.onFailure { error ->
                importStatusMessage.value = error.localizedMessage ?: "Belge içe aktarılamadı."
            }
        }
    }
}
