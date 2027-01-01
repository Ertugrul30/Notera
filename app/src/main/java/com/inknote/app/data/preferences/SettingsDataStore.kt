package com.inknote.app.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.inknote.app.model.AppFontOption
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenType
import com.inknote.app.model.ToolbarDockPosition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.kalemtiSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kalemti_settings"
)

enum class AppThemeMode(val label: String) {
    LIGHT("Açık Mod"),
    DARK("Koyu Mod"),
    SYSTEM("Sistemle Eşle")
}

enum class StylusButtonShortcut(val label: String) {
    ERASER("Silgi"),
    UNDO("Geri Al"),
    LASSO("Kement Seçim")
}

/**
 * El yazısı metne dönüştürüldüğünde çizgili / kareli kağıt satırlarına
 * yapışma yoğunluğu (Yapışma Yoğunluğu: Zayıf / Standart / Güçlü).
 */
enum class GridSnapStrength(val label: String, val desc: String) {
    WEAK("Zayıf", "Yalnızca satıra çok yakın yazıları hafifçe hizalar"),
    STANDARD("Standart", "Yazı tabanını en yakın satır çizgisine doğal biçimde oturtur"),
    STRONG("Güçlü", "Satır çizgisine tam kilitler ve puntoyu satır aralığına eşitler")
}

/**
 * Yüzen araç çubuğunun yapışabileceği 4 ekran kenarı (M11).
 */
enum class ToolbarDockEdge(val label: String) {
    TOP("Üst"),
    BOTTOM("Alt"),
    LEFT("Sol"),
    RIGHT("Sağ");

    val isVertical: Boolean
        get() = this == LEFT || this == RIGHT

    fun toToolbarDockPosition(): ToolbarDockPosition = when (this) {
        TOP -> ToolbarDockPosition.TOP
        BOTTOM -> ToolbarDockPosition.BOTTOM
        LEFT -> ToolbarDockPosition.LEFT
        RIGHT -> ToolbarDockPosition.RIGHT
    }

    companion object {
        fun fromToolbarDockPosition(position: ToolbarDockPosition): ToolbarDockEdge = when (position) {
            ToolbarDockPosition.TOP -> TOP
            ToolbarDockPosition.BOTTOM -> BOTTOM
            ToolbarDockPosition.LEFT -> LEFT
            ToolbarDockPosition.RIGHT -> RIGHT
        }
    }
}

/**
 * Tüm Android tabletler ve basınç destekli aktif kalemler (Redmi Smart Pen / 1s,
 * Xiaomi Focus Pen, Samsung S Pen, Huawei M-Pencil, Lenovo, USI 2.0, Wacom EMR) için
 * evrensel basınç tepki eğrileri.
 */
enum class StylusPressureCurve(val label: String, val desc: String) {
    SOFT("Yumuşak", "Hafif dokunuşta bile kolayca kalınlaşır"),
    BALANCED("Dengeli", "Doğal 1:1 doğrusal basınç tepkisi"),
    FIRM("Sert", "İnce ve keskin yazım, güçlü bastırmada kalınlaşır"),
    CALLIGRAPHY("Kaligrafi", "S-eğrisi ile belirgin ince-kalın kontrastı");

    /**
     * Ham donanım basıncını (`0f..1f`) seçilen eğri ve şiddet çarpanıyla
     * pürüzsüz `0.05f..1.0f` aralığına dönüştürür.
     */
    fun apply(rawPressure: Float, strength: Float = 1.0f): Float {
        val p = rawPressure.coerceIn(0f, 1f)
        val curved = when (this) {
            SOFT -> Math.pow(p.toDouble(), 0.65).toFloat()
            BALANCED -> p
            FIRM -> Math.pow(p.toDouble(), 1.55).toFloat()
            CALLIGRAPHY -> {
                // Smoothstep S-eğrisi (3p^2 - 2p^3)
                val s = p * p * (3f - 2f * p)
                (s * 0.85f + p * 0.15f)
            }
        }
        // Şiddet çarpanı: 0.5 merkezinden sapmayı ölçeklendirir
        val centered = 0.5f + (curved - 0.5f) * strength.coerceIn(0.25f, 1.80f)
        return centered.coerceIn(0.05f, 1.0f)
    }
}

/**
 * Öne Çıkan Görünüm Temaları (6 adet canlı Material 3 renk paleti).
 */
enum class AppAccentTheme(
    val label: String,
    val lightPrimary: Long,
    val lightContainer: Long,
    val lightBgTint: Long,
    val darkPrimary: Long,
    val darkContainer: Long
) {
    NOTERA_BLUE("Notera Mavi", 0xFF0B57D0, 0xFFD3E3FD, 0xFFF8FAFC, 0xFFA8C7FA, 0xFF004A77),
    SAKURA_PINK("Sakura Pembe", 0xFFBE185D, 0xFFFCE7F3, 0xFFFFF5F8, 0xFFF9A8D4, 0xFF6B1038),
    MATCHA_GREEN("Matcha Yeşil", 0xFF15803D, 0xFFDCFCE7, 0xFFF5FBF6, 0xFF86EFAC, 0xFF14532D),
    GLACIER_SKY("Buzul Mavi", 0xFF0284C7, 0xFFE0F2FE, 0xFFF3F9FE, 0xFF7DD3FC, 0xFF0C4A6E),
    LAVENDER_MIST("Lavanta Mor", 0xFF7C3AED, 0xFFEDE9FE, 0xFFF9F7FF, 0xFFC4B5FD, 0xFF4C1D95),
    SUNSET_PEACH("Gün Batımı", 0xFFC2410C, 0xFFFFEDD5, 0xFFFFF8F2, 0xFFFDBA74, 0xFF7C2D12)
}

/**
 * Kalem fiziksel tuşlarına atanabilen 8 farklı eylem.
 */
enum class StylusAction(val label: String) {
    NONE("Kapalı"),
    TOGGLE_ERASER("Silgi ↔ Kalem"),
    UNDO("Geri Al"),
    REDO("Yinele"),
    LASSO("Kement Seçim"),
    HIGHLIGHTER("Fosforlu Kalem"),
    LASER("Lazer İşaretçi"),
    NEXT_COLOR("Sonraki Renk")
}

/**
 * Marka ve kalem modeline göre özelleştirilebilen fiziksel kalem işlev yuvaları.
 */
enum class StylusFunctionSlot(
    val groupTitle: String,
    val label: String,
    val defaultAction: StylusAction
) {
    REDMI_PRIMARY("Redmi Smart Pen / Redmi Smart Pen 1s", "Ana Düğme (Tek Dokunuş)", StylusAction.TOGGLE_ERASER),
    REDMI_SECONDARY("Redmi Smart Pen / Redmi Smart Pen 1s", "Yan Düğme (Tek Dokunuş)", StylusAction.UNDO),
    XIAOMI_FOCUS_PRIMARY("Xiaomi Focus Pen / Focus Stylus Pro", "Ana Düğme (Tek Dokunuş)", StylusAction.TOGGLE_ERASER),
    XIAOMI_FOCUS_SECONDARY("Xiaomi Focus Pen / Focus Stylus Pro", "Yan Düğme (Tek Dokunuş)", StylusAction.LASER),
    XIAOMI_FOCUS_SLIDE("Xiaomi Focus Pen / Focus Stylus Pro", "Yukarı / Aşağı Kaydır", StylusAction.NEXT_COLOR),
    SPEN_SINGLE("Samsung S Pen / Lenovo / vivo Kalem", "Düğme (Tek Tıklama)", StylusAction.TOGGLE_ERASER),
    SPEN_LONG_PRESS("Samsung S Pen / Lenovo / vivo Kalem", "Düğme (Uzun Basma)", StylusAction.LASSO),
    DOUBLE_TAP("Huawei / Honor / OPPO / Xiaomi Kalem", "Kalem (Çift Dokunuş)", StylusAction.TOGGLE_ERASER)
}

enum class NotebookCoverPattern(val label: String) {
    SOLID("Düz"),
    DIAGONAL("Çizgili"),
    DOTS("Noktalı"),
    GEOMETRIC("Geometrik"),
    WAVES("Dalgalı"),
    LINEN("Keten Doku"),
    MINIMAL_FRAME("Minimal Çerçeve"),
    ACADEMIC_BAND("Akademik Şerit"),
    MOSAIC("Mozaik"),
    STARLIGHT("Yıldızlı Gece")
}

@Immutable
@Serializable
data class NotebookCoverStyle(
    val patternName: String = NotebookCoverPattern.SOLID.name,
    val coverImagePath: String? = null
) {
    val pattern: NotebookCoverPattern
        get() = runCatching { NotebookCoverPattern.valueOf(patternName) }.getOrDefault(NotebookCoverPattern.SOLID)
}

@Immutable
@Serializable
data class NoteStickyNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val x: Float = 240f,
    val y: Float = 260f,
    val colorHex: String = "#FFF9C4",
    val isCollapsed: Boolean = false
) {
    companion object {
        val PaletteHexes = listOf(
            "#FFF9C4", // Sarı
            "#C8E6C9", // Nane Yeşili
            "#BBDEFB", // Buz Mavisi
            "#E1BEE7", // Lavanta
            "#FFCCBC"  // Şeftali
        )
    }
}

@Immutable
@Serializable
data class FavoritePenPreset(
    val id: String = UUID.randomUUID().toString(),
    val penTypeName: String,
    val colorArgb: Int,
    val strokeWidth: Float
) {
    val penType: PenType
        get() = runCatching { PenType.valueOf(penTypeName) }.getOrDefault(PenType.BALLPOINT)

    val color: Color
        get() = Color(colorArgb)

    companion object {
        fun defaults(): List<FavoritePenPreset> = listOf(
            FavoritePenPreset("fav_fountain_navy", PenType.FOUNTAIN.name, Color(0xFF1A3A6E).toArgb(), 7f),
            FavoritePenPreset("fav_ballpoint_red", PenType.BALLPOINT.name, Color(0xFFC62828).toArgb(), 5f),
            FavoritePenPreset("fav_highlighter_yellow", PenType.HIGHLIGHTER.name, Color(0xFFFFEB3B).toArgb(), 26f)
        )
    }
}

/**
 * Uygulamanın tüm kalıcı kullanıcı tercihleri (Preferences DataStore).
 */
@Immutable
@Serializable
data class PageTemplateOverride(
    val paperStyleName: String,
    val paperThemeName: String
)

/**
 * Notera açılış (splash) animasyonu stilleri (~1.5 sn, Google M3).
 */
enum class StartupAnimationStyle(val label: String, val desc: String) {
    SIGNATURE_INK("Mürekkep İmzası", "Kalem ucu rozeti ve akıcı kaligrafi dalgası"),
    PAPER_BLOOM("Açılan Defter", "Yelpaze gibi açılan katmanlı M3 yaprakları"),
    BLUEPRINT_NIB("Vektör Çizim", "Kareli kağıt zemini üzerinde kendini çizen kalem ucu"),
    INK_DROP("Mürekkep Damlası", "Merkeze düşen damla ve Material You halkaları")
}

@Immutable
@Serializable
data class NoteOutlineItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val title: String = ""
)

@Immutable
data class AppSettings(
    // 1. Görünüm ve Tema
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val appLanguageTag: String = "",
    val defaultPaperStyle: PaperStyle = PaperStyle.GRID,
    val defaultPageFormat: PageFormat = PageFormat.A4_PORTRAIT,
    // 2. Kalem ve Dokunma (Stylus)
    val allowFingerDrawing: Boolean = false,
    val stylusButtonShortcut: StylusButtonShortcut = StylusButtonShortcut.ERASER,
    val shapeHoldDelayMs: Int = 500,
    val stylusPressureEnabled: Boolean = true,
    val stylusPressureCurve: StylusPressureCurve = StylusPressureCurve.BALANCED,
    val stylusPressureStrength: Float = 1.0f,
    val stylusHoverCursorEnabled: Boolean = true,
    val scribbleToEraseEnabled: Boolean = true,
    // 3. El Yazısı ve Fontlar
    val defaultFontName: String = AppFontOption.BuiltInFonts.first().name,
    val autoConvertDelaySec: Float = 1.2f,
    val gridSnapStrength: GridSnapStrength = GridSnapStrength.STANDARD,
    // 4. Yedekleme ve Depolama
    val driveAccountName: String? = null,
    val driveAccountEmail: String? = null,
    val driveLastBackupAt: Long? = null,
    val driveAutoDailyBackup: Boolean = false,
    val driveSyncDocumentUri: String = "",
    val trashRetentionDays: Int = 30,
    // 5. Favori Kalemler, Yer İmleri & Defter Kilidi
    val favoritePens: List<FavoritePenPreset> = FavoritePenPreset.defaults(),
    val lockedNotebookIds: Set<String> = emptySet(),
    val notebookLockPin: String? = null,
    val noteBookmarks: Map<String, Set<Int>> = emptyMap(),
    val noteStickyNotes: Map<String, List<NoteStickyNote>> = emptyMap(),
    val noteTags: Map<String, List<String>> = emptyMap(),
    val noteOutlines: Map<String, List<NoteOutlineItem>> = emptyMap(),
    val notePageOverrides: Map<String, Map<Int, PageTemplateOverride>> = emptyMap(),
    val notebookCovers: Map<String, NotebookCoverStyle> = emptyMap(),
    val toolbarDockPosition: ToolbarDockPosition = ToolbarDockPosition.TOP,
    val toolbarDockEdge: ToolbarDockEdge = ToolbarDockEdge.TOP,
    val toolbarCollapsed: Boolean = false,
    val toolbarCompactMode: Boolean = false,
    val toolbarPosXFrac: Float = -1f, // -1f = varsayılan üst-orta
    val toolbarPosYFrac: Float = -1f,
    val hiddenToolbarTools: Set<String> = emptySet(),
    val pageScrollDirection: PageScrollDirection = PageScrollDirection.VERTICAL,
    val pageTurnSoundEnabled: Boolean = true,
    // 6. Uygulama İçi Güncelleme (GitHub Releases)
    val updateRepoSlug: String = DEFAULT_UPDATE_REPO_SLUG,
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateVersion: String = "",
    // 7. Deftere Özel Parmakla Çizim Tercihleri (notebookId -> allowFingerDrawing)
    val notebookFingerDrawingOverrides: Map<String, Boolean> = emptyMap(),
    // 8. Görünüm Modları, Öne Çıkan Temalar, Uygulama Simgesi & Gelişmiş Kalem İşlevleri
    val keepScreenOn: Boolean = false,
    val fullScreenMode: Boolean = false,
    val showStartupAnimation: Boolean = true,
    val startupAnimationStyle: StartupAnimationStyle = StartupAnimationStyle.SIGNATURE_INK,
    val accentTheme: AppAccentTheme = AppAccentTheme.NOTERA_BLUE,
    val customAccentHex: String? = null,
    val selectedAppIcon: String = "DEFAULT",
    val stylusSlotActions: Map<String, StylusAction> = StylusFunctionSlot.entries.associate { it.name to it.defaultAction }
) {
    companion object {
        const val DEFAULT_UPDATE_REPO_SLUG = "Ertugrul30/Notera"
    }
}

/**
 * Preferences DataStore üzerinden tüm uygulama ayarlarını kalıcı olarak okuyan ve kaydeden yönetici.
 */
class SettingsDataStore(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.kalemtiSettingsDataStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
        val DEFAULT_PAPER_STYLE = stringPreferencesKey("default_paper_style")
        val DEFAULT_PAGE_FORMAT = stringPreferencesKey("default_page_format")
        val ALLOW_FINGER_DRAWING = booleanPreferencesKey("allow_finger_drawing")
        val STYLUS_SHORTCUT = stringPreferencesKey("stylus_button_shortcut")
        val SHAPE_HOLD_MS = intPreferencesKey("shape_hold_delay_ms")
        val STYLUS_PRESSURE_ENABLED = booleanPreferencesKey("stylus_pressure_enabled")
        val STYLUS_PRESSURE_CURVE = stringPreferencesKey("stylus_pressure_curve")
        val STYLUS_PRESSURE_STRENGTH = floatPreferencesKey("stylus_pressure_strength")
        val DEFAULT_FONT_NAME = stringPreferencesKey("default_font_name")
        val AUTO_CONVERT_SEC = floatPreferencesKey("auto_convert_delay_sec")
        val GRID_SNAP_STRENGTH = stringPreferencesKey("grid_snap_strength")
        val DRIVE_ACCOUNT_NAME = stringPreferencesKey("drive_account_name")
        val DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("drive_account_email")
        val DRIVE_LAST_BACKUP_AT = longPreferencesKey("drive_last_backup_at")
        val DRIVE_AUTO_DAILY = booleanPreferencesKey("drive_auto_daily_backup")
        val DRIVE_SYNC_DOCUMENT_URI = stringPreferencesKey("drive_sync_document_uri")
        val TRASH_RETENTION_DAYS = intPreferencesKey("trash_retention_days")
        val FAVORITE_PENS_JSON = stringPreferencesKey("favorite_pens_json")
        val LOCKED_NOTEBOOKS_JSON = stringPreferencesKey("locked_notebooks_json")
        val NOTEBOOK_LOCK_PIN = stringPreferencesKey("notebook_lock_pin")
        val NOTE_BOOKMARKS_JSON = stringPreferencesKey("note_bookmarks_json")
        val NOTE_STICKY_NOTES_JSON = stringPreferencesKey("note_sticky_notes_json")
        val NOTE_TAGS_JSON = stringPreferencesKey("note_tags_json")
        val NOTE_PAGE_OVERRIDES_JSON = stringPreferencesKey("note_page_overrides_json")
        val NOTEBOOK_COVERS_JSON = stringPreferencesKey("notebook_covers_json")
        val TOOLBAR_DOCK_POSITION = stringPreferencesKey("toolbar_dock_position")
        val TOOLBAR_DOCK_EDGE = stringPreferencesKey("toolbar_dock_edge")
        val TOOLBAR_COLLAPSED = booleanPreferencesKey("toolbar_collapsed")
        val TOOLBAR_COMPACT_MODE = booleanPreferencesKey("toolbar_compact_mode")
        val TOOLBAR_POS_X_FRAC = floatPreferencesKey("toolbar_pos_x_frac")
        val TOOLBAR_POS_Y_FRAC = floatPreferencesKey("toolbar_pos_y_frac")
        val PAGE_SCROLL_DIRECTION = stringPreferencesKey("page_scroll_direction")
        val PAGE_TURN_SOUND = booleanPreferencesKey("page_turn_sound_enabled")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val NOTEBOOK_FINGER_DRAWING_JSON = stringPreferencesKey("notebook_finger_drawing_json")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val FULL_SCREEN_MODE = booleanPreferencesKey("full_screen_mode")
        val SHOW_STARTUP_ANIMATION = booleanPreferencesKey("show_startup_animation")
        val STARTUP_ANIMATION_STYLE = stringPreferencesKey("startup_animation_style")
        val HIDDEN_TOOLBAR_TOOLS = stringSetPreferencesKey("hidden_toolbar_tools")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val SELECTED_APP_ICON = stringPreferencesKey("selected_app_icon")
        val STYLUS_SLOT_ACTIONS_JSON = stringPreferencesKey("stylus_slot_actions_json")
        val STYLUS_HOVER_CURSOR_ENABLED = booleanPreferencesKey("stylus_hover_cursor_enabled")
        val SCRIBBLE_TO_ERASE_ENABLED = booleanPreferencesKey("scribble_to_erase_enabled")
        val NOTE_OUTLINES_JSON = stringPreferencesKey("note_outlines_json")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            runCatching {
                val favs = prefs[Keys.FAVORITE_PENS_JSON]
                    ?.let { runCatching { json.decodeFromString<List<FavoritePenPreset>>(it) }.getOrNull() }
                    ?: FavoritePenPreset.defaults()
                val lockedIds = prefs[Keys.LOCKED_NOTEBOOKS_JSON]
                    ?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull() }
                    ?: emptySet()
                val bookmarks = prefs[Keys.NOTE_BOOKMARKS_JSON]
                    ?.let { runCatching { json.decodeFromString<Map<String, Set<Int>>>(it) }.getOrNull() }
                    ?: emptyMap()
                val stickyMap = prefs[Keys.NOTE_STICKY_NOTES_JSON]
                    ?.let { runCatching { json.decodeFromString<Map<String, List<NoteStickyNote>>>(it) }.getOrNull() }
                    ?: emptyMap()
                val tagsMap = prefs[Keys.NOTE_TAGS_JSON]
                    ?.let { runCatching { json.decodeFromString<Map<String, List<String>>>(it) }.getOrNull() }
                    ?: emptyMap()
                val pageOverridesMap = prefs[Keys.NOTE_PAGE_OVERRIDES_JSON]
                    ?.let { runCatching { json.decodeFromString<Map<String, Map<Int, PageTemplateOverride>>>(it) }.getOrNull() }
                    ?: emptyMap()
                val coversMap = prefs[Keys.NOTEBOOK_COVERS_JSON]
                    ?.let { runCatching { json.decodeFromString<Map<String, NotebookCoverStyle>>(it) }.getOrNull() }
                    ?: emptyMap()
                AppSettings(
                    themeMode = prefs[Keys.THEME_MODE]
                        ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                        ?: AppThemeMode.SYSTEM,
                    useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                    appLanguageTag = prefs[Keys.APP_LANGUAGE_TAG] ?: "",
                    defaultPaperStyle = prefs[Keys.DEFAULT_PAPER_STYLE]
                        ?.let { runCatching { PaperStyle.valueOf(it) }.getOrNull() }
                        ?: PaperStyle.GRID,
                    defaultPageFormat = prefs[Keys.DEFAULT_PAGE_FORMAT]
                        ?.let { runCatching { PageFormat.valueOf(it) }.getOrNull() }
                        ?: PageFormat.A4_PORTRAIT,
                    allowFingerDrawing = prefs[Keys.ALLOW_FINGER_DRAWING] ?: false,
                    stylusButtonShortcut = prefs[Keys.STYLUS_SHORTCUT]
                        ?.let { runCatching { StylusButtonShortcut.valueOf(it) }.getOrNull() }
                        ?: StylusButtonShortcut.ERASER,
                    shapeHoldDelayMs = (prefs[Keys.SHAPE_HOLD_MS] ?: 500).coerceIn(250, 1200),
                    stylusPressureEnabled = prefs[Keys.STYLUS_PRESSURE_ENABLED] ?: true,
                    stylusPressureCurve = prefs[Keys.STYLUS_PRESSURE_CURVE]?.let { raw ->
                        StylusPressureCurve.entries.firstOrNull { it.name == raw }
                    } ?: StylusPressureCurve.BALANCED,
                    stylusPressureStrength = (prefs[Keys.STYLUS_PRESSURE_STRENGTH] ?: 1.0f).coerceIn(0.25f, 1.80f),
                    stylusHoverCursorEnabled = prefs[Keys.STYLUS_HOVER_CURSOR_ENABLED] ?: true,
                    scribbleToEraseEnabled = prefs[Keys.SCRIBBLE_TO_ERASE_ENABLED] ?: true,
                    defaultFontName = prefs[Keys.DEFAULT_FONT_NAME] ?: AppFontOption.BuiltInFonts.first().name,
                    autoConvertDelaySec = (prefs[Keys.AUTO_CONVERT_SEC] ?: 1.2f).coerceIn(0.8f, 2.5f),
                    gridSnapStrength = prefs[Keys.GRID_SNAP_STRENGTH]?.let { raw ->
                        GridSnapStrength.entries.firstOrNull { it.name == raw }
                    } ?: GridSnapStrength.STANDARD,
                    driveAccountName = prefs[Keys.DRIVE_ACCOUNT_NAME],
                    driveAccountEmail = prefs[Keys.DRIVE_ACCOUNT_EMAIL],
                    driveLastBackupAt = prefs[Keys.DRIVE_LAST_BACKUP_AT],
                    driveAutoDailyBackup = prefs[Keys.DRIVE_AUTO_DAILY] ?: false,
                    driveSyncDocumentUri = prefs[Keys.DRIVE_SYNC_DOCUMENT_URI] ?: "",
                    trashRetentionDays = (prefs[Keys.TRASH_RETENTION_DAYS] ?: 30).coerceIn(7, 90),
                    favoritePens = favs,
                    lockedNotebookIds = lockedIds,
                    notebookLockPin = prefs[Keys.NOTEBOOK_LOCK_PIN],
                    noteBookmarks = bookmarks,
                    noteStickyNotes = stickyMap,
                    noteTags = tagsMap,
                    noteOutlines = prefs[Keys.NOTE_OUTLINES_JSON]
                        ?.let { runCatching { json.decodeFromString<Map<String, List<NoteOutlineItem>>>(it) }.getOrNull() }
                        ?: emptyMap(),
                    notePageOverrides = pageOverridesMap,
                    notebookCovers = coversMap,
                    toolbarDockPosition = prefs[Keys.TOOLBAR_DOCK_POSITION]
                        ?.let { runCatching { ToolbarDockPosition.valueOf(it) }.getOrNull() }
                        ?: ToolbarDockPosition.TOP,
                    toolbarDockEdge = prefs[Keys.TOOLBAR_DOCK_EDGE]
                        ?.let { runCatching { ToolbarDockEdge.valueOf(it) }.getOrNull() }
                        ?: prefs[Keys.TOOLBAR_DOCK_POSITION]
                            ?.let { runCatching { ToolbarDockEdge.valueOf(it) }.getOrNull() }
                        ?: ToolbarDockEdge.TOP,
                    toolbarCollapsed = prefs[Keys.TOOLBAR_COLLAPSED] ?: false,
                    toolbarCompactMode = prefs[Keys.TOOLBAR_COMPACT_MODE] ?: false,
                    toolbarPosXFrac = prefs[Keys.TOOLBAR_POS_X_FRAC] ?: -1f,
                    toolbarPosYFrac = prefs[Keys.TOOLBAR_POS_Y_FRAC] ?: -1f,
                    pageScrollDirection = prefs[Keys.PAGE_SCROLL_DIRECTION]?.let { raw ->
                        PageScrollDirection.entries.firstOrNull { it.name == raw }
                    } ?: PageScrollDirection.VERTICAL,
                    pageTurnSoundEnabled = prefs[Keys.PAGE_TURN_SOUND] ?: true,
                    updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG]
                        ?.takeIf { it.isNotBlank() }
                        ?: AppSettings.DEFAULT_UPDATE_REPO_SLUG,
                    autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                    dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION] ?: "",
                    notebookFingerDrawingOverrides = prefs[Keys.NOTEBOOK_FINGER_DRAWING_JSON]
                        ?.let { raw -> runCatching { json.decodeFromString<Map<String, Boolean>>(raw) }.getOrNull() }
                        ?: emptyMap(),
                    keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
                    fullScreenMode = prefs[Keys.FULL_SCREEN_MODE] ?: false,
                    showStartupAnimation = prefs[Keys.SHOW_STARTUP_ANIMATION] ?: true,
                    startupAnimationStyle = prefs[Keys.STARTUP_ANIMATION_STYLE]?.let { raw ->
                        StartupAnimationStyle.entries.firstOrNull { it.name == raw }
                    } ?: StartupAnimationStyle.SIGNATURE_INK,
                    hiddenToolbarTools = prefs[Keys.HIDDEN_TOOLBAR_TOOLS] ?: emptySet(),
                    accentTheme = prefs[Keys.ACCENT_THEME]
                        ?.let { runCatching { AppAccentTheme.valueOf(it) }.getOrNull() }
                        ?: AppAccentTheme.NOTERA_BLUE,
                    customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX]?.takeIf { it.isNotBlank() },
                    selectedAppIcon = prefs[Keys.SELECTED_APP_ICON] ?: "DEFAULT",
                    stylusSlotActions = run {
                        val defaults = StylusFunctionSlot.entries.associate { it.name to it.defaultAction }
                        val stored = prefs[Keys.STYLUS_SLOT_ACTIONS_JSON]
                            ?.let { raw -> runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull() }
                            ?.mapNotNull { (k, v) ->
                                runCatching { k to StylusAction.valueOf(v) }.getOrNull()
                            }
                            ?.toMap()
                            .orEmpty()
                        defaults + stored
                    }
                )
            }.getOrElse { AppSettings() }
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAppLanguageTag(tag: String) {
        val cleanTag = tag.trim()
        writePersistedLanguageTagSync(appContext, cleanTag)
        dataStore.edit { it[Keys.APP_LANGUAGE_TAG] = cleanTag }
    }

    suspend fun setDefaultPaperStyle(style: PaperStyle) {
        dataStore.edit { it[Keys.DEFAULT_PAPER_STYLE] = style.name }
    }

    suspend fun setDefaultPageFormat(format: PageFormat) {
        dataStore.edit { it[Keys.DEFAULT_PAGE_FORMAT] = format.name }
    }

    suspend fun setAllowFingerDrawing(allow: Boolean) {
        dataStore.edit { it[Keys.ALLOW_FINGER_DRAWING] = allow }
    }

    suspend fun setStylusButtonShortcut(shortcut: StylusButtonShortcut) {
        dataStore.edit { it[Keys.STYLUS_SHORTCUT] = shortcut.name }
    }

    suspend fun setShapeHoldDelayMs(delayMs: Int) {
        dataStore.edit { it[Keys.SHAPE_HOLD_MS] = delayMs.coerceIn(250, 1200) }
    }

    suspend fun setStylusPressureEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.STYLUS_PRESSURE_ENABLED] = enabled }
    }

    suspend fun setStylusPressureCurve(curve: StylusPressureCurve) {
        dataStore.edit { it[Keys.STYLUS_PRESSURE_CURVE] = curve.name }
    }

    suspend fun setStylusPressureStrength(strength: Float) {
        dataStore.edit { it[Keys.STYLUS_PRESSURE_STRENGTH] = strength.coerceIn(0.25f, 1.80f) }
    }

    suspend fun setStylusHoverCursorEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.STYLUS_HOVER_CURSOR_ENABLED] = enabled }
    }

    suspend fun setScribbleToEraseEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SCRIBBLE_TO_ERASE_ENABLED] = enabled }
    }

    suspend fun setNoteOutlines(noteId: String, items: List<NoteOutlineItem>) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTE_OUTLINES_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, List<NoteOutlineItem>>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            if (items.isEmpty()) current.remove(noteId) else current[noteId] = items
            prefs[Keys.NOTE_OUTLINES_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setDefaultFontName(fontName: String) {
        dataStore.edit { it[Keys.DEFAULT_FONT_NAME] = fontName }
    }

    suspend fun setAutoConvertDelaySec(seconds: Float) {
        dataStore.edit { it[Keys.AUTO_CONVERT_SEC] = seconds.coerceIn(0.8f, 2.5f) }
    }

    suspend fun setGridSnapStrength(strength: GridSnapStrength) {
        dataStore.edit { it[Keys.GRID_SNAP_STRENGTH] = strength.name }
    }

    suspend fun setDriveAccount(name: String?, email: String?) {
        dataStore.edit { prefs ->
            if (name != null) prefs[Keys.DRIVE_ACCOUNT_NAME] = name else prefs.remove(Keys.DRIVE_ACCOUNT_NAME)
            if (email != null) prefs[Keys.DRIVE_ACCOUNT_EMAIL] = email else prefs.remove(Keys.DRIVE_ACCOUNT_EMAIL)
        }
    }

    suspend fun setDriveLastBackupAt(timestampMs: Long) {
        dataStore.edit { it[Keys.DRIVE_LAST_BACKUP_AT] = timestampMs }
    }

    suspend fun setDriveSyncDocumentUri(uriString: String?) {
        dataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) prefs.remove(Keys.DRIVE_SYNC_DOCUMENT_URI)
            else prefs[Keys.DRIVE_SYNC_DOCUMENT_URI] = uriString
        }
    }

    suspend fun setDriveAutoDailyBackup(enabled: Boolean) {
        dataStore.edit { it[Keys.DRIVE_AUTO_DAILY] = enabled }
    }

    suspend fun setTrashRetentionDays(days: Int) {
        dataStore.edit { it[Keys.TRASH_RETENTION_DAYS] = days.coerceIn(7, 90) }
    }

    suspend fun setFavoritePens(presets: List<FavoritePenPreset>) {
        dataStore.edit { it[Keys.FAVORITE_PENS_JSON] = json.encodeToString(presets.take(6)) }
    }

    suspend fun setNotebookLockPin(pin: String?) {
        dataStore.edit { prefs ->
            if (pin.isNullOrBlank()) prefs.remove(Keys.NOTEBOOK_LOCK_PIN)
            else prefs[Keys.NOTEBOOK_LOCK_PIN] = pin
        }
    }

    suspend fun setNotebookLocked(notebookId: String, locked: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_NOTEBOOKS_JSON]
                ?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull() }
                ?: emptySet()
            val updated = if (locked) current + notebookId else current - notebookId
            prefs[Keys.LOCKED_NOTEBOOKS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun togglePageBookmark(noteId: String, pageIndex: Int) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTE_BOOKMARKS_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, Set<Int>>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            val pages = current[noteId]?.toMutableSet() ?: mutableSetOf()
            if (pageIndex in pages) pages.remove(pageIndex) else pages.add(pageIndex)
            if (pages.isEmpty()) current.remove(noteId) else current[noteId] = pages
            prefs[Keys.NOTE_BOOKMARKS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setNoteStickyNotes(noteId: String, notes: List<NoteStickyNote>) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTE_STICKY_NOTES_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, List<NoteStickyNote>>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            if (notes.isEmpty()) current.remove(noteId) else current[noteId] = notes
            prefs[Keys.NOTE_STICKY_NOTES_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setNoteTags(noteId: String, tags: List<String>) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTE_TAGS_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, List<String>>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            val cleaned = tags.map { it.trim().removePrefix("#").lowercase() }.filter { it.isNotBlank() }.distinct()
            if (cleaned.isEmpty()) current.remove(noteId) else current[noteId] = cleaned
            prefs[Keys.NOTE_TAGS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setNotePageOverride(noteId: String, pageIndex: Int, style: PaperStyle, theme: PaperTheme) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTE_PAGE_OVERRIDES_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, Map<Int, PageTemplateOverride>>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            val noteMap = current[noteId]?.toMutableMap() ?: mutableMapOf()
            noteMap[pageIndex] = PageTemplateOverride(style.name, theme.name)
            current[noteId] = noteMap
            prefs[Keys.NOTE_PAGE_OVERRIDES_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setNotebookCoverStyle(notebookId: String, style: NotebookCoverStyle) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTEBOOK_COVERS_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, NotebookCoverStyle>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            if (style.pattern == NotebookCoverPattern.SOLID && style.coverImagePath.isNullOrBlank()) {
                current.remove(notebookId)
            } else {
                current[notebookId] = style
            }
            prefs[Keys.NOTEBOOK_COVERS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setToolbarDockPosition(position: ToolbarDockPosition) {
        dataStore.edit {
            it[Keys.TOOLBAR_DOCK_POSITION] = position.name
            it[Keys.TOOLBAR_DOCK_EDGE] = ToolbarDockEdge.fromToolbarDockPosition(position).name
        }
    }

    suspend fun setToolbarDockEdge(edge: ToolbarDockEdge) {
        dataStore.edit {
            it[Keys.TOOLBAR_DOCK_EDGE] = edge.name
            it[Keys.TOOLBAR_DOCK_POSITION] = edge.toToolbarDockPosition().name
        }
    }

    suspend fun setToolbarCollapsed(collapsed: Boolean) {
        dataStore.edit { it[Keys.TOOLBAR_COLLAPSED] = collapsed }
    }

    suspend fun setToolbarCompactMode(compact: Boolean) {
        dataStore.edit { it[Keys.TOOLBAR_COMPACT_MODE] = compact }
    }

    suspend fun setToolbarPositionFractions(xFrac: Float, yFrac: Float) {
        dataStore.edit {
            it[Keys.TOOLBAR_POS_X_FRAC] = xFrac.coerceIn(0f, 1f)
            it[Keys.TOOLBAR_POS_Y_FRAC] = yFrac.coerceIn(0f, 1f)
        }
    }

    suspend fun setPageScrollDirection(direction: PageScrollDirection) {
        dataStore.edit { it[Keys.PAGE_SCROLL_DIRECTION] = direction.name }
    }

    suspend fun setPageTurnSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PAGE_TURN_SOUND] = enabled }
    }

    suspend fun setUpdateRepoSlug(slug: String) {
        dataStore.edit { it[Keys.UPDATE_REPO_SLUG] = slug.trim().removePrefix("https://github.com/").trim('/') }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setDismissedUpdateVersion(version: String) {
        dataStore.edit { it[Keys.DISMISSED_UPDATE_VERSION] = version.trim() }
    }

    suspend fun setNotebookFingerDrawing(notebookId: String, allow: Boolean) {
        if (notebookId.isBlank()) {
            setAllowFingerDrawing(allow)
            return
        }
        dataStore.edit { prefs ->
            val current = prefs[Keys.NOTEBOOK_FINGER_DRAWING_JSON]
                ?.let { raw -> runCatching { json.decodeFromString<Map<String, Boolean>>(raw) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            current[notebookId] = allow
            prefs[Keys.NOTEBOOK_FINGER_DRAWING_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setFullScreenMode(enabled: Boolean) {
        dataStore.edit { it[Keys.FULL_SCREEN_MODE] = enabled }
    }

    suspend fun setShowStartupAnimation(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_STARTUP_ANIMATION] = enabled }
    }

    suspend fun setStartupAnimationStyle(style: StartupAnimationStyle) {
        dataStore.edit { it[Keys.STARTUP_ANIMATION_STYLE] = style.name }
    }

    suspend fun setHiddenToolbarTools(hidden: Set<String>) {
        dataStore.edit { it[Keys.HIDDEN_TOOLBAR_TOOLS] = hidden }
    }

    suspend fun setAccentTheme(theme: AppAccentTheme) {
        dataStore.edit {
            it[Keys.ACCENT_THEME] = theme.name
            it.remove(Keys.CUSTOM_ACCENT_HEX)
        }
    }

    suspend fun setCustomAccentHex(hex: String?) {
        dataStore.edit {
            if (hex.isNullOrBlank()) {
                it.remove(Keys.CUSTOM_ACCENT_HEX)
            } else {
                it[Keys.CUSTOM_ACCENT_HEX] = hex
            }
        }
    }

    suspend fun setSelectedAppIcon(iconKey: String) {
        dataStore.edit { it[Keys.SELECTED_APP_ICON] = iconKey }
    }

    suspend fun setStylusSlotAction(slot: StylusFunctionSlot, action: StylusAction) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.STYLUS_SLOT_ACTIONS_JSON]
                ?.let { raw -> runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            current[slot.name] = action.name
            prefs[Keys.STYLUS_SLOT_ACTIONS_JSON] = json.encodeToString(current)
        }
    }

    companion object {
        const val LOCALE_PREFS_NAME = "notera_locale_prefs"
        const val KEY_APP_LANGUAGE_TAG = "app_language_tag"

        fun readPersistedLanguageTag(context: Context): String {
            return context.getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_APP_LANGUAGE_TAG, "")
                .orEmpty()
        }

        fun writePersistedLanguageTagSync(context: Context, tag: String) {
            context.getSharedPreferences(LOCALE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_APP_LANGUAGE_TAG, tag.trim())
                .commit()
        }
    }
}
