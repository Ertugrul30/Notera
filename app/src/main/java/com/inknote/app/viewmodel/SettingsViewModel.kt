package com.inknote.app.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inknote.app.data.preferences.AppSettings
import com.inknote.app.data.preferences.AppThemeMode
import com.inknote.app.data.preferences.SettingsDataStore
import com.inknote.app.data.preferences.StylusButtonShortcut
import com.inknote.app.data.repository.NoteRepository
import com.inknote.app.export.BackupManager
import com.inknote.app.export.DriveAuthOutcome
import com.inknote.app.export.DriveAutoBackupWorker
import com.inknote.app.export.DriveBackupStatus
import com.inknote.app.export.GoogleDriveBackupManager
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.CustomFontStorage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperStyle
import com.inknote.app.recognition.HandwritingRecognitionManager
import com.inknote.app.recognition.RecognitionModelState
import com.inknote.app.update.AppUpdateManager
import com.inknote.app.update.AppUpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsStore = SettingsDataStore(appContext)
    private val repository = NoteRepository(appContext)
    private val recognitionManager = HandwritingRecognitionManager()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppSettings()
    )

    val modelState: StateFlow<RecognitionModelState> = recognitionManager.modelState

    private val _availableFonts = MutableStateFlow(AppFontOption.BuiltInFonts)
    val availableFonts: StateFlow<List<AppFontOption>> = _availableFonts.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _driveStatus = MutableStateFlow<DriveBackupStatus>(DriveBackupStatus.Idle)
    val driveStatus: StateFlow<DriveBackupStatus> = _driveStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _pendingDriveConsent = MutableStateFlow<PendingIntent?>(null)
    val pendingDriveConsent: StateFlow<PendingIntent?> = _pendingDriveConsent.asStateFlow()

    init {
        refreshFonts()
        refreshStorageUsage()
        checkTurkishModel()
    }

    fun refreshFonts() {
        viewModelScope.launch {
            val custom = withContext(Dispatchers.IO) { CustomFontStorage.loadSavedCustomFonts(appContext) }
            _availableFonts.value = (AppFontOption.BuiltInFonts + custom).distinctBy { it.name }
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = repository.calculateTotalStorageBytes()
        }
    }

    fun checkTurkishModel() {
        viewModelScope.launch {
            recognitionManager.ensureModelReady()
        }
    }

    fun clearStatusBanner() { _statusBanner.value = null }
    fun clearDriveStatus() { _driveStatus.value = DriveBackupStatus.Idle }

    // --- 1. Görünüm ve Tema ---
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }
    fun setUseDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsStore.setUseDynamicColor(enabled) }
    fun setAppLanguageTag(tag: String) {
        val cleanTag = tag.trim()
        SettingsDataStore.writePersistedLanguageTagSync(appContext, cleanTag)
        viewModelScope.launch { settingsStore.setAppLanguageTag(cleanTag) }
    }
    fun setDefaultPaperStyle(style: PaperStyle) = viewModelScope.launch { settingsStore.setDefaultPaperStyle(style) }
    fun setDefaultPageFormat(format: PageFormat) = viewModelScope.launch { settingsStore.setDefaultPageFormat(format) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { settingsStore.setKeepScreenOn(enabled) }
    fun setFullScreenMode(enabled: Boolean) = viewModelScope.launch { settingsStore.setFullScreenMode(enabled) }
    fun setShowStartupAnimation(enabled: Boolean) = viewModelScope.launch { settingsStore.setShowStartupAnimation(enabled) }
    fun setStartupAnimationStyle(style: com.inknote.app.data.preferences.StartupAnimationStyle) =
        viewModelScope.launch { settingsStore.setStartupAnimationStyle(style) }
    fun setAccentTheme(theme: com.inknote.app.data.preferences.AppAccentTheme) = viewModelScope.launch {
        settingsStore.setAccentTheme(theme)
    }
    fun setCustomAccentHex(hex: String?) = viewModelScope.launch {
        settingsStore.setCustomAccentHex(hex)
    }
    fun selectAppIcon(icon: com.inknote.app.ui.theme.NoteraAppIcon) = viewModelScope.launch {
        settingsStore.setSelectedAppIcon(icon.name)
        com.inknote.app.ui.theme.AppIconManager.applyIcon(appContext, icon)
        _statusBanner.value = "Uygulama simgesi '${icon.label}' olarak güncellendi (ana ekranda birkaç saniye içinde yenilenir)."
    }
    fun setStylusSlotAction(
        slot: com.inknote.app.data.preferences.StylusFunctionSlot,
        action: com.inknote.app.data.preferences.StylusAction
    ) = viewModelScope.launch {
        settingsStore.setStylusSlotAction(slot, action)
    }
    fun setStylusPressureEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsStore.setStylusPressureEnabled(enabled) }
    fun setStylusPressureCurve(curve: com.inknote.app.data.preferences.StylusPressureCurve) =
        viewModelScope.launch { settingsStore.setStylusPressureCurve(curve) }
    fun setStylusPressureStrength(strength: Float) =
        viewModelScope.launch { settingsStore.setStylusPressureStrength(strength) }
    fun setStylusHoverCursorEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsStore.setStylusHoverCursorEnabled(enabled) }
    fun setScribbleToEraseEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsStore.setScribbleToEraseEnabled(enabled) }
    fun setPageScrollDirection(direction: PageScrollDirection) = viewModelScope.launch { settingsStore.setPageScrollDirection(direction) }
    fun setPageTurnSoundEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.setPageTurnSoundEnabled(enabled) }

    // --- 5. Uygulama İçi Güncelleme (GitHub Releases) ---
    fun setUpdateRepoSlug(slug: String) = viewModelScope.launch {
        settingsStore.setUpdateRepoSlug(slug)
        _updateState.value = AppUpdateState.Idle
    }

    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setAutoCheckUpdates(enabled)
    }

    fun checkForAppUpdate(overrideSlug: String? = null) {
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Checking
            _updateState.value = AppUpdateManager.checkForUpdate(
                appContext,
                AppSettings.DEFAULT_UPDATE_REPO_SLUG
            )
        }
    }

    fun downloadAndInstallUpdate(activityContext: Context) {
        val current = _updateState.value
        if (current is AppUpdateState.ReadyToInstall) {
            val started = AppUpdateManager.installDownloadedApk(activityContext, current.apkFile)
            if (!started) {
                _statusBanner.value = "Lütfen Notera için uygulama yükleme iznini açıp tekrar 'Kur' butonuna dokunun."
            }
            return
        }
        val release = when (current) {
            is AppUpdateState.Available -> current.release
            else -> return
        }
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(release, 0f)
            val result = AppUpdateManager.downloadUpdateApk(appContext, release) { progress ->
                _updateState.value = AppUpdateState.Downloading(release, progress)
            }
            result.onSuccess { apkFile ->
                _updateState.value = AppUpdateState.ReadyToInstall(release, apkFile)
                val started = AppUpdateManager.installDownloadedApk(activityContext, apkFile)
                if (!started) {
                    _statusBanner.value = "Güncelleme indirildi! Kurulum iznini verip 'Güncellemeyi Kur' butonuna dokunun."
                }
            }.onFailure { err ->
                _updateState.value = AppUpdateState.Available(release)
                _statusBanner.value = "Güncelleme indirilemedi: ${err.localizedMessage ?: "Bağlantı hatası"}"
            }
        }
    }

    // --- 2. Kalem ve Dokunma ---
    fun setAllowFingerDrawing(allow: Boolean) = viewModelScope.launch { settingsStore.setAllowFingerDrawing(allow) }
    fun setStylusButtonShortcut(shortcut: StylusButtonShortcut) = viewModelScope.launch { settingsStore.setStylusButtonShortcut(shortcut) }
    fun setShapeHoldDelayMs(ms: Int) = viewModelScope.launch { settingsStore.setShapeHoldDelayMs(ms) }

    // --- 3. El Yazısı ve Fontlar ---
    fun setDefaultFontName(name: String) = viewModelScope.launch { settingsStore.setDefaultFontName(name) }
    fun setAutoConvertDelaySec(sec: Float) = viewModelScope.launch { settingsStore.setAutoConvertDelaySec(sec) }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { CustomFontStorage.importFontFromUri(appContext, uri) }
            result.onSuccess { font ->
                refreshFonts()
                settingsStore.setDefaultFontName(font.name)
                _statusBanner.value = "\"${font.displayName}\" fontu eklendi."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Font eklenemedi."
            }
        }
    }

    fun deleteCustomFont(font: AppFontOption) {
        val path = font.customFilePath ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { File(path).delete() } }
            refreshFonts()
            if (settings.value.defaultFontName == font.name) {
                settingsStore.setDefaultFontName(AppFontOption.BuiltInFonts.first().name)
            }
            _statusBanner.value = "\"${font.displayName}\" silindi."
        }
    }

    // --- 4. Google Drive & Otomatik Yedekleme (Modern Identity AuthorizationClient + WorkManager) ---
    fun connectGoogleDrive() {
        if (_driveStatus.value is DriveBackupStatus.Loading) return
        viewModelScope.launch {
            _driveStatus.value = DriveBackupStatus.Loading("Google Drive bağlantısı başlatılıyor…")
            when (val outcome = GoogleDriveBackupManager.requestAuthorization(appContext)) {
                is DriveAuthOutcome.NeedsConsent -> {
                    _driveStatus.value = DriveBackupStatus.Idle
                    _pendingDriveConsent.value = outcome.pendingIntent
                }
                is DriveAuthOutcome.Authorized -> {
                    completeDriveConnection(outcome.accessToken)
                }
                is DriveAuthOutcome.Failed -> {
                    _driveStatus.value = DriveBackupStatus.Error(outcome.message)
                }
            }
        }
    }

    fun consumePendingDriveConsent() {
        _pendingDriveConsent.value = null
    }

    fun handleDriveConsentResult(data: Intent?) {
        viewModelScope.launch {
            _driveStatus.value = DriveBackupStatus.Loading("Google hesabı doğrulanıyor…")
            GoogleDriveBackupManager.extractAccessTokenFromIntent(appContext, data)
                .onSuccess { token -> completeDriveConnection(token) }
                .onFailure { err ->
                    _driveStatus.value = DriveBackupStatus.Error(
                        err.localizedMessage ?: "Google Drive bağlantısı tamamlanamadı."
                    )
                }
        }
    }

    private suspend fun completeDriveConnection(accessToken: String) {
        val profile = GoogleDriveBackupManager.fetchUserProfile(accessToken)
        settingsStore.setDriveAccount(profile.displayName, profile.email)
        settingsStore.setDriveAutoDailyBackup(true)
        DriveAutoBackupWorker.syncSchedule(appContext, enabled = true)
        _driveStatus.value = DriveBackupStatus.Success(
            "Google Drive bağlandı (${profile.email}) • Günlük otomatik yedekleme aktif!"
        )
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            settingsStore.setDriveAccount(null, null)
            settingsStore.setDriveSyncDocumentUri(null)
            settingsStore.setDriveAutoDailyBackup(false)
            DriveAutoBackupWorker.syncSchedule(appContext, enabled = false)
            _driveStatus.value = DriveBackupStatus.Success("Google Drive senkronizasyonu kapatıldı.")
        }
    }

    fun setDriveAutoDailyBackup(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setDriveAutoDailyBackup(enabled)
        val hasTarget = settings.value.driveSyncDocumentUri.isNotBlank() ||
            !settings.value.driveAccountEmail.isNullOrBlank()
        DriveAutoBackupWorker.syncSchedule(appContext, enabled = enabled && hasTarget)
    }

    fun backupToGoogleDriveNow() {
        if (_driveStatus.value is DriveBackupStatus.Loading) return
        viewModelScope.launch {
            _driveStatus.value = DriveBackupStatus.Loading("Tam yedek Google Drive'a senkronize ediliyor…")
            val syncUriStr = settings.value.driveSyncDocumentUri
            val result = if (syncUriStr.isNotBlank()) {
                DriveAutoBackupWorker.syncBackupToDocumentUri(appContext, Uri.parse(syncUriStr))
            } else {
                GoogleDriveBackupManager.uploadBackupToDrive(appContext)
            }
            result
                .onSuccess { timestamp ->
                    settingsStore.setDriveLastBackupAt(timestamp)
                    _driveStatus.value = DriveBackupStatus.Success("Google Drive yedeklemesi tamamlandı!")
                }
                .onFailure { err ->
                    _driveStatus.value = DriveBackupStatus.Error(
                        err.localizedMessage ?: "Google Drive yedeklemesi başarısız oldu."
                    )
                }
        }
    }

    fun restoreFromGoogleDrive() {
        if (_driveStatus.value is DriveBackupStatus.Loading) return
        viewModelScope.launch {
            _driveStatus.value = DriveBackupStatus.Loading("Google Drive yedeği geri yükleniyor…")
            val syncUriStr = settings.value.driveSyncDocumentUri
            val result = if (syncUriStr.isNotBlank()) {
                BackupManager.restoreFromBackupZip(appContext, Uri.parse(syncUriStr))
            } else {
                GoogleDriveBackupManager.restoreBackupFromDrive(appContext)
            }
            result
                .onSuccess {
                    refreshFonts()
                    refreshStorageUsage()
                    _driveStatus.value = DriveBackupStatus.Success("Google Drive yedeği başarıyla geri yüklendi!")
                }
                .onFailure { err ->
                    _driveStatus.value = DriveBackupStatus.Error(
                        err.localizedMessage ?: "Google Drive geri yükleme başarısız oldu."
                    )
                }
        }
    }

    fun exportBackupToCloudUri(targetUri: Uri) {
        if (_driveStatus.value is DriveBackupStatus.Loading) return
        viewModelScope.launch {
            _driveStatus.value = DriveBackupStatus.Loading("Google Drive bağlantısı kuruluyor ve yedekleniyor…")
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    targetUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            DriveAutoBackupWorker.syncBackupToDocumentUri(appContext, targetUri)
                .onSuccess { now ->
                    settingsStore.setDriveSyncDocumentUri(targetUri.toString())
                    settingsStore.setDriveLastBackupAt(now)
                    settingsStore.setDriveAutoDailyBackup(true)
                    DriveAutoBackupWorker.syncSchedule(appContext, enabled = true)
                    _driveStatus.value = DriveBackupStatus.Success(
                        "Google Drive bağlandı ve yedeklendi! Günlük otomatik senkronizasyon aktif."
                    )
                }
                .onFailure { err ->
                    _driveStatus.value = DriveBackupStatus.Error(
                        err.localizedMessage ?: "Yedek seçilen konuma yazılamadı."
                    )
                }
        }
    }

    fun exportLocalBackup(activityContext: Context) {
        viewModelScope.launch {
            _statusBanner.value = "Yerel .zip yedeği hazırlanıyor…"
            BackupManager.exportFullBackupZip(appContext)
                .onSuccess { zip ->
                    _statusBanner.value = "Yedek oluşturuldu: ${zip.name}"
                    BackupManager.shareBackupZip(activityContext, zip)
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Yerel yedekleme başarısız oldu."
                }
        }
    }

    fun restoreLocalBackup(uri: Uri) {
        viewModelScope.launch {
            _statusBanner.value = "Yerel yedek geri yükleniyor…"
            BackupManager.restoreFromBackupZip(appContext, uri)
                .onSuccess {
                    refreshFonts()
                    refreshStorageUsage()
                    _statusBanner.value = "Yerel yedek başarıyla geri yüklendi!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Yerel yedek geri yüklenemedi."
                }
        }
    }

    fun setTrashRetentionDays(days: Int) = viewModelScope.launch {
        settingsStore.setTrashRetentionDays(days)
    }

    override fun onCleared() {
        super.onCleared()
        recognitionManager.close()
    }
}
