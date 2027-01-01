package com.inknote.app.ui.screen

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inknote.app.R
import com.inknote.app.data.preferences.AppSettings
import com.inknote.app.data.preferences.AppThemeMode
import com.inknote.app.data.preferences.StylusButtonShortcut
import com.inknote.app.export.DriveBackupStatus
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperStyle
import com.inknote.app.recognition.RecognitionModelState
import com.inknote.app.ui.components.NoteraSnackbarHost
import com.inknote.app.ui.theme.KalemtiTheme
import com.inknote.app.update.AppUpdateManager
import com.inknote.app.update.AppUpdateState
import com.inknote.app.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    APPEARANCE("Görünüm ve Tema", "Tema, varsayılan sayfa", Icons.Rounded.Palette),
    STYLUS("Kalem ve Dokunma", "Stylus, avuç içi, şekil", Icons.Rounded.Draw),
    HANDWRITING("El Yazısı ve Fontlar", "Fontlar, ML Kit Türkçe", Icons.Rounded.AutoAwesome),
    BACKUP("Yedekleme ve Depolama", "Google Drive, ZIP", Icons.Rounded.CloudSync),
    ABOUT("Uygulama Hakkında", "Notera", Icons.Rounded.Info)
}

/**
 * Resmi Google Material Design 3 (Android 15 / Pixel Tablet) Ayarlar Ekranı:
 * - Geniş ekranda (>= 720dp) sol kategori listesi + sağ detay paneli (Two-Pane Master-Detail).
 * - Dar/dikey ekranda veya bölünmüş ekranda temiz tek sütunlu gruplanmış M3 kartlar.
 * - Açık ve Koyu moda tam uyumlu resmi Google M3 yüzey hiyerarşisi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val fonts by viewModel.availableFonts.collectAsStateWithLifecycle()
    val modelState by viewModel.modelState.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val driveStatus by viewModel.driveStatus.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val pendingDriveConsent by viewModel.pendingDriveConsent.collectAsStateWithLifecycle()

    val isDark = KalemtiTheme.colors.isDark
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isTwoPane = config.screenWidthDp >= 720

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.APPEARANCE) }
    var showStylusSubPage by rememberSaveable { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleDriveConsentResult(result.data)
    }

    LaunchedEffect(pendingDriveConsent) {
        val intentSender = pendingDriveConsent?.intentSender ?: return@LaunchedEffect
        viewModel.consumePendingDriveConsent()
        driveConsentLauncher.launch(
            androidx.activity.result.IntentSenderRequest.Builder(intentSender).build()
        )
    }

    val cloudBackupSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToCloudUri(uri)
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCustomFont(uri)
    }

    val localRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreLocalBackup(uri)
    }

    val pageBackground = if (isDark) Color(0xFF131314) else Color(0xFFF0F4F9)
    val cardBackground = if (isDark) Color(0xFF1E1F20) else Color.White

    Scaffold(
        containerColor = pageBackground,
        snackbarHost = { NoteraSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (showStylusSubPage) "Kalem İşlevi Ayarları" else "Ayarlar",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (showStylusSubPage) showStylusSubPage = false else onNavigateBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = pageBackground
                )
            )
        }
    ) { innerPadding ->
        if (showStylusSubPage) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StylusFunctionSettingsSection(
                        settings = settings,
                        cardBg = cardBackground,
                        onSetStylusSlotAction = viewModel::setStylusSlotAction
                    )
                }
            }
        } else if (isTwoPane) {
            // --- TABLET İKİ PANELLİ GOOGLE M3 DÜZENİ ---
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Sol Kategori Paneli (%33)
                Column(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SettingsCategory.entries.forEach { category ->
                        SettingsCategoryPill(
                            category = category,
                            selected = selectedCategory == category,
                            isDark = isDark,
                            onClick = { selectedCategory = category }
                        )
                    }
                }

                // Sağ Detay Paneli (%66)
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    label = "settingsDetailPane"
                ) { category ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                            )
                        }
                        when (category) {
                            SettingsCategory.APPEARANCE -> item {
                                AppearanceDetailContent(
                                    settings = settings,
                                    isDark = isDark,
                                    cardBg = cardBackground,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                    onSetAppLanguageTag = { tag ->
                                        viewModel.setAppLanguageTag(tag)
                                        applyAppLanguageChange(context, tag)
                                    },
                                    onSetKeepScreenOn = viewModel::setKeepScreenOn,
                                    onSetFullScreenMode = viewModel::setFullScreenMode,
                                    onSetShowStartupAnimation = viewModel::setShowStartupAnimation,
                                    onSetStartupAnimationStyle = viewModel::setStartupAnimationStyle,
                                    onSelectAppIcon = viewModel::selectAppIcon,
                                    onSetAccentTheme = viewModel::setAccentTheme,
                                    onSetCustomAccentHex = viewModel::setCustomAccentHex,
                                    onSetPaperStyle = viewModel::setDefaultPaperStyle,
                                    onSetPageFormat = viewModel::setDefaultPageFormat,
                                    onSetPageScrollDirection = viewModel::setPageScrollDirection,
                                    onSetPageTurnSound = viewModel::setPageTurnSoundEnabled
                                )
                            }
                            SettingsCategory.STYLUS -> item {
                                StylusDetailContent(
                                    settings = settings,
                                    cardBg = cardBackground,
                                    onSetAllowFinger = viewModel::setAllowFingerDrawing,
                                    onOpenStylusSubPage = { showStylusSubPage = true },
                                    onSetShapeDelay = viewModel::setShapeHoldDelayMs,
                                    onSetPressureEnabled = viewModel::setStylusPressureEnabled,
                                    onSetPressureCurve = viewModel::setStylusPressureCurve,
                                    onSetPressureStrength = viewModel::setStylusPressureStrength,
                                    onSetHoverCursorEnabled = viewModel::setStylusHoverCursorEnabled,
                                    onSetScribbleToEraseEnabled = viewModel::setScribbleToEraseEnabled
                                )
                            }
                            SettingsCategory.HANDWRITING -> item {
                                HandwritingDetailContent(
                                    settings = settings,
                                    fonts = fonts,
                                    modelState = modelState,
                                    isDark = isDark,
                                    cardBg = cardBackground,
                                    onSelectFont = viewModel::setDefaultFontName,
                                    onDeleteFont = viewModel::deleteCustomFont,
                                    onImportFont = {
                                        fontPickerLauncher.launch(
                                            arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                                        )
                                    },
                                    onSetAutoDelay = viewModel::setAutoConvertDelaySec,
                                    onCheckModel = viewModel::checkTurkishModel
                                )
                            }
                            SettingsCategory.BACKUP -> item {
                                BackupDetailContent(
                                    settings = settings,
                                    storageBytes = storageBytes,
                                    driveStatus = driveStatus,
                                    isDark = isDark,
                                    cardBg = cardBackground,
                                    onConnectDrive = viewModel::connectGoogleDrive,
                                    onDisconnectDrive = viewModel::disconnectGoogleDrive,
                                    onBackupDriveNow = viewModel::backupToGoogleDriveNow,
                                    onRestoreDrive = viewModel::restoreFromGoogleDrive,
                                    onSaveBackupToDrivePicker = {
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        cloudBackupSaveLauncher.launch("Notera_Yedek_$stamp.zip")
                                    },
                                    onSetAutoDailyBackup = viewModel::setDriveAutoDailyBackup,
                                    onExportLocalZip = { viewModel.exportLocalBackup(context) },
                                    onRestoreLocalZip = {
                                        localRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                    }
                                )
                            }
                            SettingsCategory.ABOUT -> item {
                                AboutDetailContent(
                                    settings = settings,
                                    updateState = updateState,
                                    isDark = isDark,
                                    cardBg = cardBackground,
                                    onSaveRepoAndCheck = { slug -> viewModel.checkForAppUpdate(slug) },
                                    onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
                                    onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                                    onOpenLicenses = { showLicensesDialog = true }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // --- DAR / BÖLÜNMÜŞ EKRAN TEK SÜTUNLU DÜZEN ---
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    SectionGroupHeader(SettingsCategory.APPEARANCE, isDark)
                    Spacer(Modifier.height(8.dp))
                    AppearanceDetailContent(
                        settings = settings,
                        isDark = isDark,
                        cardBg = cardBackground,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetUseDynamicColor = viewModel::setUseDynamicColor,
                        onSetAppLanguageTag = { tag ->
                            viewModel.setAppLanguageTag(tag)
                            applyAppLanguageChange(context, tag)
                        },
                        onSetKeepScreenOn = viewModel::setKeepScreenOn,
                        onSetFullScreenMode = viewModel::setFullScreenMode,
                        onSetShowStartupAnimation = viewModel::setShowStartupAnimation,
                        onSetStartupAnimationStyle = viewModel::setStartupAnimationStyle,
                        onSelectAppIcon = viewModel::selectAppIcon,
                        onSetAccentTheme = viewModel::setAccentTheme,
                        onSetCustomAccentHex = viewModel::setCustomAccentHex,
                        onSetPaperStyle = viewModel::setDefaultPaperStyle,
                        onSetPageFormat = viewModel::setDefaultPageFormat,
                        onSetPageScrollDirection = viewModel::setPageScrollDirection,
                        onSetPageTurnSound = viewModel::setPageTurnSoundEnabled
                    )
                }
                item {
                    SectionGroupHeader(SettingsCategory.STYLUS, isDark)
                    Spacer(Modifier.height(8.dp))
                    StylusDetailContent(
                        settings = settings,
                        cardBg = cardBackground,
                        onSetAllowFinger = viewModel::setAllowFingerDrawing,
                        onOpenStylusSubPage = { showStylusSubPage = true },
                        onSetShapeDelay = viewModel::setShapeHoldDelayMs,
                        onSetPressureEnabled = viewModel::setStylusPressureEnabled,
                        onSetPressureCurve = viewModel::setStylusPressureCurve,
                        onSetPressureStrength = viewModel::setStylusPressureStrength,
                        onSetHoverCursorEnabled = viewModel::setStylusHoverCursorEnabled,
                        onSetScribbleToEraseEnabled = viewModel::setScribbleToEraseEnabled
                    )
                }
                item {
                    SectionGroupHeader(SettingsCategory.HANDWRITING, isDark)
                    Spacer(Modifier.height(8.dp))
                    HandwritingDetailContent(
                        settings = settings,
                        fonts = fonts,
                        modelState = modelState,
                        isDark = isDark,
                        cardBg = cardBackground,
                        onSelectFont = viewModel::setDefaultFontName,
                        onDeleteFont = viewModel::deleteCustomFont,
                        onImportFont = {
                            fontPickerLauncher.launch(
                                arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                            )
                        },
                        onSetAutoDelay = viewModel::setAutoConvertDelaySec,
                        onCheckModel = viewModel::checkTurkishModel
                    )
                }
                item {
                    SectionGroupHeader(SettingsCategory.BACKUP, isDark)
                    Spacer(Modifier.height(8.dp))
                    BackupDetailContent(
                        settings = settings,
                        storageBytes = storageBytes,
                        driveStatus = driveStatus,
                        isDark = isDark,
                        cardBg = cardBackground,
                        onConnectDrive = viewModel::connectGoogleDrive,
                        onDisconnectDrive = viewModel::disconnectGoogleDrive,
                        onBackupDriveNow = viewModel::backupToGoogleDriveNow,
                        onRestoreDrive = viewModel::restoreFromGoogleDrive,
                        onSaveBackupToDrivePicker = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            cloudBackupSaveLauncher.launch("Notera_Yedek_$stamp.zip")
                        },
                        onSetAutoDailyBackup = viewModel::setDriveAutoDailyBackup,
                        onExportLocalZip = { viewModel.exportLocalBackup(context) },
                        onRestoreLocalZip = {
                            localRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        }
                    )
                }
                item {
                    SectionGroupHeader(SettingsCategory.ABOUT, isDark)
                    Spacer(Modifier.height(8.dp))
                    AboutDetailContent(
                        settings = settings,
                        updateState = updateState,
                        isDark = isDark,
                        cardBg = cardBackground,
                        onSaveRepoAndCheck = { slug -> viewModel.checkForAppUpdate(slug) },
                        onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
                        onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                        onOpenLicenses = { showLicensesDialog = true }
                    )
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_open_source_licenses), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "• Jetpack Compose, Material 3, Room, DataStore & Navigation (Apache 2.0)\n" +
                        "• Kotlin & Kotlinx Serialization / Coroutines (Apache 2.0)\n" +
                        "• Google ML Kit Digital Ink Recognition & Play Services Auth\n" +
                        "• OkHttp3 (Apache 2.0)\n" +
                        "• Gömülü Türkçe Fontlar: Caveat, Patrick Hand, Merriweather, Inter (SIL OFL 1.1)",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// SOL KATEGORİ KAPSÜLÜ & RENKLİ TONLU İKON ROZETLERİ
// ---------------------------------------------------------------------------

private fun categoryIconColors(category: SettingsCategory, isDark: Boolean): Pair<Color, Color> = when (category) {
    SettingsCategory.APPEARANCE -> if (isDark) Color(0xFF004A77) to Color(0xFFA8C7FA) else Color(0xFFD3E3FD) to Color(0xFF0B57D0)
    SettingsCategory.STYLUS -> if (isDark) Color(0xFF0F3A22) to Color(0xFF81C995) else Color(0xFFCEEAD6) to Color(0xFF137333)
    SettingsCategory.HANDWRITING -> if (isDark) Color(0xFF3B2D5C) to Color(0xFFD0BCFF) else Color(0xFFE8DEF8) to Color(0xFF65558F)
    SettingsCategory.BACKUP -> if (isDark) Color(0xFF004A77) to Color(0xFF7FCFFF) else Color(0xFFC2E7FF) to Color(0xFF00639B)
    SettingsCategory.ABOUT -> if (isDark) Color(0xFF2D2F31) to Color(0xFFC4C7C5) else Color(0xFFE2E7EE) to Color(0xFF444746)
}

@Composable
private fun SettingsCategoryPill(
    category: SettingsCategory,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "catPillBg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(200),
        label = "catPillTitle"
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "catPillSub"
    )
    val (badgeBg, badgeFg) = categoryIconColors(category, isDark)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Tab, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ctx = LocalContext.current
                val displaySubtitle = if (category == SettingsCategory.ABOUT) {
                    val ver = remember(ctx) { AppUpdateManager.getInstalledVersionName(ctx) }
                    "Notera $ver"
                } else {
                    category.subtitle
                }
                Text(
                    text = displaySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SectionGroupHeader(category: SettingsCategory, isDark: Boolean) {
    val (badgeBg, badgeFg) = categoryIconColors(category, isDark)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(start = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(category.icon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(16.dp))
        }
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

// ---------------------------------------------------------------------------
// 1. GÖRÜNÜM VE TEMA DETAYI
// ---------------------------------------------------------------------------

private fun applyAppLanguageChange(context: Context, tag: String) {
    val cleanTag = tag.trim()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val localeManager = context.getSystemService(LocaleManager::class.java)
        localeManager?.applicationLocales = if (cleanTag.isBlank()) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(cleanTag)
        }
    } else {
        (context as? Activity)?.recreate()
    }
}

@Composable
private fun AppearanceDetailContent(
    settings: AppSettings,
    isDark: Boolean,
    cardBg: Color,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetAppLanguageTag: (String) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetFullScreenMode: (Boolean) -> Unit,
    onSetShowStartupAnimation: (Boolean) -> Unit,
    onSetStartupAnimationStyle: (com.inknote.app.data.preferences.StartupAnimationStyle) -> Unit,
    onSelectAppIcon: (com.inknote.app.ui.theme.NoteraAppIcon) -> Unit,
    onSetAccentTheme: (com.inknote.app.data.preferences.AppAccentTheme) -> Unit,
    onSetCustomAccentHex: (String?) -> Unit,
    onSetPaperStyle: (PaperStyle) -> Unit,
    onSetPageFormat: (PageFormat) -> Unit,
    onSetPageScrollDirection: (PageScrollDirection) -> Unit,
    onSetPageTurnSound: (Boolean) -> Unit
) {
    var showIconPicker by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var showPaperDialog by remember { mutableStateOf(false) }
    var showSplashStyleDialog by remember { mutableStateOf(false) }

    val activeIcon = remember(settings.selectedAppIcon) {
        com.inknote.app.ui.theme.NoteraAppIcon.entries
            .firstOrNull { it.name == settings.selectedAppIcon }
            ?: com.inknote.app.ui.theme.NoteraAppIcon.DEFAULT
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Kart 1: Tema ve Renk (Sadeleştirilmiş Google M3)
        SettingsM3Card(title = "Tema ve Renk", cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppThemeMode.entries.forEach { mode ->
                    ThemeModeIllustrationCard(
                        mode = mode,
                        selected = settings.themeMode == mode,
                        isDark = isDark,
                        onClick = { onSetThemeMode(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            val customDotColor = remember(settings.customAccentHex) {
                settings.customAccentHex?.let {
                    runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
                }
            }
            SettingsNavRow(
                title = "Renk Teması",
                value = settings.customAccentHex ?: settings.accentTheme.label,
                leading = {
                    val accentDot = customDotColor
                        ?: if (isDark) Color(settings.accentTheme.darkPrimary) else Color(settings.accentTheme.lightPrimary)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accentDot)
                    )
                },
                onClick = { showAccentDialog = true }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            SettingsNavRow(
                title = "Uygulama Simgesi",
                value = activeIcon.label,
                leading = { NoteraAppIconPreview(icon = activeIcon, size = 32.dp) },
                onClick = { showIconPicker = true }
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                SettingsSwitchRow(
                    title = "Material You",
                    subtitle = "Duvar kağıdı renklerini arayüze uygular",
                    checked = settings.useDynamicColor,
                    onCheckedChange = onSetUseDynamicColor
                )
            }
        }

        // Kart 1b: Uygulama Dili (App Language)
        SettingsM3Card(title = stringResource(R.string.settings_app_language_title), cardBg = cardBg) {
            Text(
                text = stringResource(R.string.settings_app_language_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val languageTags = listOf("", "tr", "en")
            val languageLabels = listOf(
                stringResource(R.string.settings_language_system),
                stringResource(R.string.settings_language_turkish),
                stringResource(R.string.settings_language_english)
            )
            val activeTag = settings.appLanguageTag.lowercase(Locale.ROOT)
            val selectedLangIndex = languageTags.indexOf(activeTag).coerceAtLeast(0)
            SettingsSegmentedToggle(
                options = languageLabels,
                selectedIndex = selectedLangIndex,
                onSelect = { idx ->
                    val chosen = languageTags[idx]
                    if (chosen != activeTag) {
                        onSetAppLanguageTag(chosen)
                    }
                }
            )
        }

        // Kart 2: Varsayılan Yeni Sayfa (Kompakt)
        SettingsM3Card(title = "Varsayılan Yeni Sayfa", cardBg = cardBg) {
            SettingsNavRow(
                title = "Kağıt Şablonu",
                value = settings.defaultPaperStyle.label,
                onClick = { showPaperDialog = true }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Text(
                text = "Sayfa Formatı",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val formats = PageFormat.entries
            SettingsSegmentedToggle(
                options = formats.map { it.label },
                selectedIndex = formats.indexOf(settings.defaultPageFormat).coerceAtLeast(0),
                onSelect = { idx -> onSetPageFormat(formats[idx]) }
            )
        }

        // Kart 3: Ekran
        SettingsM3Card(title = "Ekran", cardBg = cardBg) {
            SettingsSwitchRow(
                title = "Ekranı Açık Tut",
                subtitle = "Not alırken tablet ekranı otomatik kapanmaz",
                checked = settings.keepScreenOn,
                onCheckedChange = onSetKeepScreenOn
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            SettingsSwitchRow(
                title = "Tam Ekran Gösterimi",
                subtitle = "Durum ve gezinme çubuklarını gizler",
                checked = settings.fullScreenMode,
                onCheckedChange = onSetFullScreenMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            SettingsSwitchRow(
                title = "Başlangıç Animasyonu",
                subtitle = "Uygulama açılışında 1.5 saniyelik Notera animasyonunu gösterir",
                checked = settings.showStartupAnimation,
                onCheckedChange = onSetShowStartupAnimation
            )
            if (settings.showStartupAnimation) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                SettingsNavRow(
                    title = "Animasyon Stili",
                    value = settings.startupAnimationStyle.label,
                    onClick = { showSplashStyleDialog = true }
                )
            }
        }
    }

    if (showSplashStyleDialog) {
        AlertDialog(
            onDismissRequest = { showSplashStyleDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_splash_style_title), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.inknote.app.data.preferences.StartupAnimationStyle.entries.forEach { st ->
                        val selected = settings.startupAnimationStyle == st
                        Surface(
                            shape = RoundedCornerShape(16.dp),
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
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.RadioButton) {
                                    onSetStartupAnimationStyle(st)
                                    showSplashStyleDialog = false
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = st.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = st.desc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSplashStyleDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showIconPicker) {
        AppIconPickerDialog(
            currentIconKey = settings.selectedAppIcon,
            onSaveIcon = onSelectAppIcon,
            onDismiss = { showIconPicker = false }
        )
    }

    if (showAccentDialog) {
        val currentBaseAccent = remember(settings.customAccentHex, settings.accentTheme, isDark) {
            settings.customAccentHex?.let {
                runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
            } ?: Color(if (isDark) settings.accentTheme.darkPrimary else settings.accentTheme.lightPrimary)
        }
        var pickedThemeColor by remember(showAccentDialog) { mutableStateOf(currentBaseAccent) }

        AlertDialog(
            onDismissRequest = { showAccentDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_custom_theme_title), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.inknote.app.ui.components.NoteraSpectrumColorPicker(
                        initialColor = pickedThemeColor,
                        onColorChanged = { pickedThemeColor = it },
                        spectrumHeight = 176.dp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hex = String.format("#%06X", 0xFFFFFF and pickedThemeColor.toArgb())
                        onSetCustomAccentHex(hex)
                        showAccentDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_apply), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onSetCustomAccentHex(null)
                            onSetAccentTheme(com.inknote.app.data.preferences.AppAccentTheme.NOTERA_BLUE)
                            showAccentDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.action_default))
                    }
                    TextButton(onClick = { showAccentDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }

    if (showPaperDialog) {
        AlertDialog(
            onDismissRequest = { showPaperDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_default_paper_title), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperStyle.PickerStyles.chunked(3).forEach { rowStyles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowStyles.forEach { style ->
                                PaperStyleThumbnailCard(
                                    style = style,
                                    selected = settings.defaultPaperStyle == style,
                                    onClick = {
                                        onSetPaperStyle(style)
                                        showPaperDialog = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowStyles.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaperDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    value: String,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leading != null) leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeModeIllustrationCard(
    mode: AppThemeMode,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "themeBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.5f)
        } else {
            if (isDark) Color(0xFF282A2C) else Color(0xFFF8FAFD)
        },
        animationSpec = tween(180),
        label = "themeBg"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mini UI Önizleme Kartı
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            ) {
                when (mode) {
                    AppThemeMode.LIGHT -> MiniThemeCanvas(dark = false, modifier = Modifier.fillMaxSize())
                    AppThemeMode.DARK -> MiniThemeCanvas(dark = true, modifier = Modifier.fillMaxSize())
                    AppThemeMode.SYSTEM -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            MiniThemeCanvas(dark = false, modifier = Modifier.weight(1f).fillMaxHeight())
                            MiniThemeCanvas(dark = true, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                    )
                }
            }
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniThemeCanvas(dark: Boolean, modifier: Modifier = Modifier) {
    val bg = if (dark) Color(0xFF131314) else Color(0xFFF0F4F9)
    val card = if (dark) Color(0xFF282A2C) else Color.White
    val accent = if (dark) Color(0xFFA8C7FA) else Color(0xFF0B57D0)
    val line = if (dark) Color(0xFF5F6368) else Color(0xFFC4C7C5)
    Box(
        modifier = modifier
            .background(bg)
            .padding(6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(card)
                    .padding(4.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.fillMaxWidth(0.7f).height(3.dp).clip(CircleShape).background(line))
                    Box(Modifier.fillMaxWidth(0.5f).height(3.dp).clip(CircleShape).background(line.copy(alpha = 0.6f)))
                }
            }
        }
    }
}

@Composable
private fun PaperStyleThumbnailCard(
    style: PaperStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "paperBorder"
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(0.8.dp, Color(0xFFDDE3EA), RoundedCornerShape(8.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineColor = Color(0xFFCBD5E1)
                    val step = 11.dp.toPx()
                    when (style) {
                        PaperStyle.GRID -> {
                            var x = step
                            while (x < size.width) {
                                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                                x += step
                            }
                            var y = step
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                                y += step
                            }
                        }
                        PaperStyle.LINED -> {
                            var y = step
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.2f)
                                y += step
                            }
                        }
                        PaperStyle.DOTTED -> {
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(lineColor, radius = 1.6f, center = Offset(x, y))
                                    y += step
                                }
                                x += step
                            }
                        }
                        PaperStyle.CORNELL -> {
                            val accent = Color(0xFF93C5FD)
                            drawLine(accent, Offset(0f, size.height * 0.22f), Offset(size.width, size.height * 0.22f), 1.4f)
                            drawLine(accent, Offset(size.width * 0.30f, size.height * 0.22f), Offset(size.width * 0.30f, size.height * 0.78f), 1.4f)
                            drawLine(accent, Offset(0f, size.height * 0.78f), Offset(size.width, size.height * 0.78f), 1.4f)
                        }
                        PaperStyle.WEEKLY_PLANNER -> {
                            drawLine(lineColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.2f)
                            for (i in 1..3) {
                                val y = size.height * (i / 4f)
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.2f)
                            }
                        }
                        PaperStyle.MUSIC_STAFF -> {
                            val st = size.height * 0.07f
                            for (s in 0 until 5) {
                                drawLine(lineColor, Offset(4f, size.height * 0.16f + s * st), Offset(size.width - 4f, size.height * 0.16f + s * st), 0.9f)
                                drawLine(lineColor, Offset(4f, size.height * 0.58f + s * st), Offset(size.width - 4f, size.height * 0.58f + s * st), 0.9f)
                            }
                        }
                        PaperStyle.ISOMETRIC -> {
                            var x = -size.height
                            while (x < size.width + size.height) {
                                drawLine(lineColor, Offset(x, 0f), Offset(x + size.height * 0.58f, size.height), 0.9f)
                                drawLine(lineColor, Offset(x, 0f), Offset(x - size.height * 0.58f, size.height), 0.9f)
                                x += step * 1.2f
                            }
                        }
                        PaperStyle.DAILY_PLANNER, PaperStyle.MEETING_NOTES -> {
                            drawLine(lineColor, Offset(0f, size.height * 0.24f), Offset(size.width, size.height * 0.24f), 1.5f)
                            drawLine(lineColor, Offset(size.width * 0.36f, size.height * 0.24f), Offset(size.width * 0.36f, size.height), 1.3f)
                            var y = size.height * 0.24f + step
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.9f)
                                y += step
                            }
                        }
                        PaperStyle.TWO_COLUMN -> {
                            drawLine(lineColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), 1.5f)
                            var y = step
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.9f)
                                y += step
                            }
                        }
                        PaperStyle.THREE_COLUMN -> {
                            drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.4f)
                            drawLine(lineColor, Offset(size.width * (2f / 3f), 0f), Offset(size.width * (2f / 3f), size.height), 1.4f)
                            var y = step
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.9f)
                                y += step
                            }
                        }
                        PaperStyle.CORNELL_GRID -> {
                            val hy = size.height * 0.18f
                            val sy = size.height * 0.80f
                            var x = step
                            while (x < size.width) {
                                drawLine(lineColor, Offset(x, hy), Offset(x, sy), 0.8f)
                                x += step
                            }
                            var y = hy + step
                            while (y < sy) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.8f)
                                y += step
                            }
                            drawLine(lineColor, Offset(0f, hy), Offset(size.width, hy), 1.5f)
                            drawLine(lineColor, Offset(0f, sy), Offset(size.width, sy), 1.5f)
                            drawLine(lineColor, Offset(size.width * 0.30f, hy), Offset(size.width * 0.30f, sy), 1.5f)
                        }
                        PaperStyle.ENGINEERING_GRID -> {
                            val fine = (step * 0.5f).coerceAtLeast(3.5f)
                            var x = fine; var i = 1
                            while (x < size.width) {
                                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), if (i % 4 == 0) 1.4f else 0.6f)
                                x += fine; i++
                            }
                            var y = fine; var j = 1
                            while (y < size.height) {
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), if (j % 4 == 0) 1.4f else 0.6f)
                                y += fine; j++
                            }
                        }
                        PaperStyle.BLANK -> Unit
                    }
                }
            }
            Text(
                text = style.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2. KALEM VE DOKUNMA (STYLUS) DETAYI
// ---------------------------------------------------------------------------

@Composable
private fun StylusDetailContent(
    settings: AppSettings,
    cardBg: Color,
    onSetAllowFinger: (Boolean) -> Unit,
    onOpenStylusSubPage: () -> Unit,
    onSetShapeDelay: (Int) -> Unit,
    onSetPressureEnabled: (Boolean) -> Unit,
    onSetPressureCurve: (com.inknote.app.data.preferences.StylusPressureCurve) -> Unit,
    onSetPressureStrength: (Float) -> Unit,
    onSetHoverCursorEnabled: (Boolean) -> Unit,
    onSetScribbleToEraseEnabled: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsM3Card(title = "Giriş ve Kalem Tuşları", cardBg = cardBg) {
            SettingsSwitchRow(
                title = "Parmakla Çizime İzin Ver",
                subtitle = "Kapalıyken parmak sayfayı kaydırır, yalnızca aktif kalem çizer",
                checked = settings.allowFingerDrawing,
                onCheckedChange = onSetAllowFinger
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            SettingsSwitchRow(
                title = "Kalem Ucu Sanal Göstergesi",
                subtitle = "Kalem ekrana yaklaştığında değeceği noktada gerçek uç rengi ve kalınlığını gösterir",
                checked = settings.stylusHoverCursorEnabled,
                onCheckedChange = onSetHoverCursorEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            SettingsSwitchRow(
                title = "Karalama ile Silme (Karala + Beklet)",
                subtitle = "Yazının üzerini karalayıp kalemi 0.25 sn basılı tutunca siler; hemen kaldırırsan normal çizim kalır",
                checked = settings.scribbleToEraseEnabled,
                onCheckedChange = onSetScribbleToEraseEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            SettingsNavRow(
                title = "Kalem İşlevi & Canlı Test",
                value = "Redmi Smart Pen 1s, Xiaomi Focus Pen, S Pen ve diğerleri",
                onClick = onOpenStylusSubPage
            )
        }

        // --- EVRENSEL KALEM BASINÇ HASSASİYETİ (TÜM TABLET & AKTİF KALEMLER) ---
        SettingsM3Card(title = "Basınç Hassasiyeti (Tüm Destekleyen Kalemler)", cardBg = cardBg) {
            SettingsSwitchRow(
                title = "Kalem Basıncını Kullan",
                subtitle = "Redmi Smart Pen, Xiaomi Focus Pen, S Pen, M-Pencil, USI ve Wacom kalemlerde bastırma gücüne göre çizgi kalınlığını ayarlar",
                checked = settings.stylusPressureEnabled,
                onCheckedChange = onSetPressureEnabled
            )

            if (settings.stylusPressureEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                Text(
                    text = "Basınç Tepki Eğrisi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.inknote.app.data.preferences.StylusPressureCurve.entries.forEach { curve ->
                        val selected = settings.stylusPressureCurve == curve
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.6.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.RadioButton) { onSetPressureCurve(curve) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = curve.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Text(
                    text = settings.stylusPressureCurve.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Canlı Eğri Grafiği + Şiddet Sürgüsü
                val primaryColor = MaterialTheme.colorScheme.primary
                val outlineColor = MaterialTheme.colorScheme.outlineVariant
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.65f)),
                        modifier = Modifier.size(84.dp)
                    ) {
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        ) {
                            // Referans eksen & 1:1 diyagonal
                            drawLine(
                                color = outlineColor.copy(alpha = 0.45f),
                                start = androidx.compose.ui.geometry.Offset(0f, size.height),
                                end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                                strokeWidth = 1.2f
                            )
                            val path = androidx.compose.ui.graphics.Path()
                            val steps = 28
                            for (i in 0..steps) {
                                val t = i / steps.toFloat()
                                val yNorm = settings.stylusPressureCurve.apply(t, settings.stylusPressureStrength)
                                val px = t * size.width
                                val py = (1f - yNorm) * size.height
                                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(
                                path = path,
                                color = primaryColor,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 3.dp.toPx(),
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Basınç Şiddeti",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SettingsValueBadge("%${(settings.stylusPressureStrength * 100).roundToInt()}")
                        }
                        Slider(
                            value = settings.stylusPressureStrength,
                            onValueChange = onSetPressureStrength,
                            valueRange = 0.25f..1.80f
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                // Canlı Basınç Test Alanı (Live Pressure Pad)
                LiveStylusPressureTestPad(
                    curve = settings.stylusPressureCurve,
                    strength = settings.stylusPressureStrength
                )
            }
        }

        SettingsM3Card(title = "Akıllı Şekil (Draw & Hold)", cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bekleme Süresi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SettingsValueBadge("${settings.shapeHoldDelayMs} ms")
            }
            Slider(
                value = settings.shapeHoldDelayMs.toFloat(),
                onValueChange = { onSetShapeDelay(it.roundToInt()) },
                valueRange = 250f..1200f
            )
            Text(
                text = "Çizim sonunda kalemi sabit tuttuğunuzda el çizimi otomatik düzgün şekle dönüşür.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class PressureTestSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val widthPx: Float
)

@Composable
private fun LiveStylusPressureTestPad(
    curve: com.inknote.app.data.preferences.StylusPressureCurve,
    strength: Float
) {
    val segments = remember { androidx.compose.runtime.mutableStateListOf<PressureTestSegment>() }
    var livePressure by remember { mutableStateOf(0f) }
    var detectedSource by remember { mutableStateOf("Kalemle buraya çizerek basıncı test et") }
    val latestCurve by androidx.compose.runtime.rememberUpdatedState(curve)
    val latestStrength by androidx.compose.runtime.rememberUpdatedState(strength)
    val strokeColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Canlı Basınç Test Alanı",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsValueBadge("%${(livePressure * 100).roundToInt()}")
                if (segments.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            segments.clear()
                            livePressure = 0f
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(stringResource(R.string.clear_dialog_confirm), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Canlı basınç çubuğu
        LinearProgressIndicator(
            progress = { livePressure.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = strokeColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.75f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val isStylus = down.type == PointerType.Stylus ||
                            down.type == PointerType.Eraser
                        detectedSource = if (isStylus) {
                            "Aktif Kalem (Stylus) algılandı"
                        } else {
                            "Parmak / dokunmatik (basınç için aktif kalem kullanın)"
                        }
                        var lastX = down.position.x
                        var lastY = down.position.y
                        var smoothP = if (isStylus && down.pressure.isFinite() && down.pressure > 0f) {
                            latestCurve.apply(down.pressure.coerceIn(0.01f, 1f), latestStrength)
                        } else 0.5f
                        livePressure = smoothP
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val targetP = if (isStylus && change.pressure.isFinite() && change.pressure > 0f) {
                                latestCurve.apply(change.pressure.coerceIn(0.01f, 1f), latestStrength)
                            } else 0.5f
                            smoothP = smoothP * 0.4f + targetP * 0.6f
                            livePressure = smoothP
                            val nx = change.position.x
                            val ny = change.position.y
                            val dx = nx - lastX
                            val dy = ny - lastY
                            if (dx * dx + dy * dy >= 4f) {
                                val widthPx = (2.5f + smoothP * 14f) * density
                                segments.add(PressureTestSegment(lastX, lastY, nx, ny, widthPx))
                                if (segments.size > 600) segments.removeAt(0)
                                lastX = nx
                                lastY = ny
                            }
                            change.consume()
                        }
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    segments.forEach { seg ->
                        drawLine(
                            color = strokeColor,
                            start = androidx.compose.ui.geometry.Offset(seg.x1, seg.y1),
                            end = androidx.compose.ui.geometry.Offset(seg.x2, seg.y2),
                            strokeWidth = seg.widthPx,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
                Text(
                    text = detectedSource,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. EL YAZISI VE FONTLAR DETAYI
// ---------------------------------------------------------------------------

@Composable
private fun HandwritingDetailContent(
    settings: AppSettings,
    fonts: List<AppFontOption>,
    modelState: RecognitionModelState,
    isDark: Boolean,
    cardBg: Color,
    onSelectFont: (String) -> Unit,
    onDeleteFont: (AppFontOption) -> Unit,
    onImportFont: () -> Unit,
    onSetAutoDelay: (Float) -> Unit,
    onCheckModel: () -> Unit
) {
    val itemUnselectedBg = if (isDark) Color(0xFF282A2C) else Color(0xFFF8FAFD)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsM3Card(title = "Yüklü Fontlarım", cardBg = cardBg) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fonts.forEach { font ->
                    val isSelected = settings.defaultFontName == font.name
                    val previewFamily = remember(font) { font.toFontFamily() }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else itemUnselectedBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.RadioButton) { onSelectFont(font.name) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = font.displayName,
                                    fontFamily = previewFamily,
                                    fontSize = 18.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = font.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (font.customFilePath != null) {
                                    IconButton(
                                        onClick = { onDeleteFont(font) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Fontu Sil",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onImportFont,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.filledTonalButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_add_ttf_from_device), fontWeight = FontWeight.Medium)
            }
        }

        SettingsM3Card(title = "Oto-Font Dönüştürme", cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bekleme Süresi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SettingsValueBadge(String.format(Locale.US, "%.1f sn", settings.autoConvertDelaySec))
            }
            Slider(
                value = settings.autoConvertDelaySec,
                onValueChange = onSetAutoDelay,
                valueRange = 0.8f..2.5f
            )
        }

        SettingsM3Card(title = "ML Kit Türkçe Modeli", cardBg = cardBg) {
            val readyBg = if (isDark) Color(0xFF132B1A) else Color(0xFFE6F4EA)
            val readyFg = if (isDark) Color(0xFF81C995) else Color(0xFF137333)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when (modelState) {
                    RecognitionModelState.Ready -> {
                        Surface(shape = RoundedCornerShape(14.dp), color = readyBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(readyFg))
                                Text(stringResource(R.string.settings_model_ready), style = MaterialTheme.typography.labelLarge, color = readyFg, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    RecognitionModelState.Downloading, RecognitionModelState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.settings_model_downloading), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    else -> {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
                                Text(stringResource(R.string.settings_model_not_installed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                Button(
                    onClick = onCheckModel,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Text(stringResource(R.string.settings_model_redownload))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. YEDEKLEME VE DEPOLAMA DETAYI
// ---------------------------------------------------------------------------

@Composable
private fun BackupDetailContent(
    settings: AppSettings,
    storageBytes: Long,
    driveStatus: DriveBackupStatus,
    isDark: Boolean,
    cardBg: Color,
    onConnectDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onBackupDriveNow: () -> Unit,
    onRestoreDrive: () -> Unit,
    onSaveBackupToDrivePicker: () -> Unit,
    onSetAutoDailyBackup: (Boolean) -> Unit,
    onExportLocalZip: () -> Unit,
    onRestoreLocalZip: () -> Unit
) {
    val isDriveConnected = !settings.driveAccountEmail.isNullOrBlank() || settings.driveSyncDocumentUri.isNotBlank()
    val cloudBadgeBg = if (isDark) Color(0xFF004A77) else Color(0xFFD3E3FD)
    val cloudBadgeFg = if (isDark) Color(0xFFA8C7FA) else Color(0xFF0B57D0)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Kart 1: Google Drive & Bulut Otomatik Senkronizasyon Kartı
        SettingsM3Card(cardBg = cardBg) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(cloudBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDriveConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = cloudBadgeFg,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDriveConnected) {
                            settings.driveAccountName ?: "Google Drive Senkronizasyonu Aktif"
                        } else {
                            "Google Drive & Oto-Yedekleme"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isDriveConnected) {
                            val lastStr = settings.driveLastBackupAt?.let {
                                "Son yedek: ${SimpleDateFormat("d MMM HH:mm", Locale("tr", "TR")).format(Date(it))}"
                            } ?: "Günlük otomatik yedekleme hazır"
                            if (!settings.driveAccountEmail.isNullOrBlank()) "${settings.driveAccountEmail} • $lastStr" else lastStr
                        } else {
                            "Google Drive'da yedek konumu seçin, Notera her gün otomatik senkronize etsin"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isDriveConnected) {
                Button(
                    onClick = onSaveBackupToDrivePicker,
                    enabled = driveStatus !is DriveBackupStatus.Loading,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_drive_connect), maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onRestoreLocalZip,
                    enabled = driveStatus !is DriveBackupStatus.Loading,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_drive_restore))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onBackupDriveNow,
                        enabled = driveStatus !is DriveBackupStatus.Loading,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_drive_backup_now), maxLines = 1)
                    }
                    Button(
                        onClick = onRestoreDrive,
                        enabled = driveStatus !is DriveBackupStatus.Loading,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_drive_restore_short), maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onDisconnectDrive,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_drive_disconnect))
                }
            }

            when (val st = driveStatus) {
                DriveBackupStatus.Idle -> Unit
                is DriveBackupStatus.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(st.message, style = MaterialTheme.typography.bodySmall)
                    }
                }
                is DriveBackupStatus.Success -> {
                    Text(
                        text = st.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) Color(0xFF81C995) else Color(0xFF137333),
                        fontWeight = FontWeight.Medium
                    )
                }
                is DriveBackupStatus.Error -> {
                    Text(
                        text = st.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            SettingsSwitchRow(
                title = "Otomatik Günlük Yedekleme",
                subtitle = "Wi-Fi bağlıyken günlük otomatik bulut yedekleme",
                checked = settings.driveAutoDailyBackup,
                onCheckedChange = onSetAutoDailyBackup
            )
        }

        // Kart 2: Yerel Yedekleme (.zip)
        SettingsM3Card(title = "Yerel Yedekleme (.zip)", cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExportLocalZip,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_local_backup_create), maxLines = 1)
                }
                Button(
                    onClick = onRestoreLocalZip,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_local_backup_restore), maxLines = 1)
                }
            }
        }

        // Kart 3: Depolama & Çöp Kutusu
        SettingsM3Card(title = "Depolama & Çöp Kutusu", cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Uygulama Verisi",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SettingsValueBadge("${formatStorageSize(storageBytes)} kullanılıyor")
            }

            // Görsel Depolama Çubuğu (100 MB referans ölçeği, minimum %4 görünürlük)
            val usageRatio = ((storageBytes.toFloat() / (100f * 1024f * 1024f))).coerceIn(0.04f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(usageRatio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Text(
                text = "Silinen notlar Çöp Kutusu'nda ${settings.trashRetentionDays} gün saklandıktan sonra kalıcı olarak temizlenir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 5. UYGULAMA HAKKINDA DETAYI
// ---------------------------------------------------------------------------

@Composable
private fun AboutDetailContent(
    settings: AppSettings,
    updateState: AppUpdateState,
    isDark: Boolean,
    cardBg: Color,
    onSaveRepoAndCheck: (String) -> Unit,
    onDownloadAndInstall: () -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onOpenLicenses: () -> Unit
) {
    val context = LocalContext.current
    val installedVersion = remember { AppUpdateManager.getInstalledVersionName(context) }
    var repoSlugInput by remember(settings.updateRepoSlug) { mutableStateOf(settings.updateRepoSlug) }

    val badgeBg = if (isDark) Color(0xFF004A77) else Color(0xFFD3E3FD)
    val badgeFg = if (isDark) Color(0xFFA8C7FA) else Color(0xFF0B57D0)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Kart 1: Uygulama Güncellemeleri (Tek Tıkla Resmi Kontrol — Depo Adresi Gerekmez)
        SettingsM3Card(title = "Uygulama Güncellemeleri", cardBg = cardBg) {
            Text(
                text = "Yüklü sürüm: Notera v$installedVersion",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = { onSaveRepoAndCheck(AppSettings.DEFAULT_UPDATE_REPO_SLUG) },
                enabled = updateState !is AppUpdateState.Checking && updateState !is AppUpdateState.Downloading,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                if (updateState is AppUpdateState.Checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_update_checking))
                } else {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_update_check), fontWeight = FontWeight.SemiBold)
                }
            }

            when (updateState) {
                AppUpdateState.Idle, AppUpdateState.Checking -> Unit
                is AppUpdateState.UpToDate -> {
                    val readyBg = if (isDark) Color(0xFF132B1A) else Color(0xFFE6F4EA)
                    val readyFg = if (isDark) Color(0xFF81C995) else Color(0xFF137333)
                    Surface(shape = RoundedCornerShape(14.dp), color = readyBg, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = readyFg, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Notera güncel (v${updateState.currentVersion})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = readyFg
                            )
                        }
                    }
                }
                is AppUpdateState.Available -> {
                    val rel = updateState.release
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Yeni Sürüm Hazır: v${rel.versionName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = rel.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Button(
                                onClick = onDownloadAndInstall,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                val sizeStr = if (rel.apkSizeBytes > 0L) " (${formatStorageSize(rel.apkSizeBytes)})" else ""
                                Text("İndir ve Güncelle$sizeStr", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                is AppUpdateState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("v${updateState.release.versionName} indiriliyor…", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "%${(updateState.progress * 100f).roundToInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { updateState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
                is AppUpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onDownloadAndInstall,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("v${updateState.release.versionName} Kurulumunu Başlat", fontWeight = FontWeight.SemiBold)
                    }
                }
                is AppUpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            SettingsSwitchRow(
                title = "Açılışta Otomatik Güncelleme Kontrolü",
                subtitle = "Yeni sürüm yayınlandığında ana ekranda bildirim gösterir",
                checked = settings.autoCheckUpdates,
                onCheckedChange = onSetAutoCheckUpdates
            )
        }

        // Kart 2: Uygulama Bilgisi & Lisanslar
        SettingsM3Card(cardBg = cardBg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Draw,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sürüm $installedVersion • Vektörel El Yazısı & Not İstasyonu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Button(
                onClick = onOpenLicenses,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.filledTonalButtonColors(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_open_source_licenses), fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ORTAK GOOGLE M3 BİLEŞENLERİ
// ---------------------------------------------------------------------------

@Composable
private fun SettingsM3Card(
    cardBg: Color,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsValueBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingsSegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(180),
                    label = "settingsSegBg_$index"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(180),
                    label = "settingsSegFg_$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(bgColor)
                        .clickable(role = Role.RadioButton) { onSelect(index) }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = label,
                            color = fgColor,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (index < options.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(borderColor)
                    )
                }
            }
        }
    }
}

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else String.format(Locale.US, "%.0f KB", kb)
}
