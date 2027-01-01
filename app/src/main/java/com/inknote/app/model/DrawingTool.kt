package com.inknote.app.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Aktif çizim ve çalışma aracı modları.
 */
enum class DrawingTool {
    PEN,
    ERASER,
    LASSO,
    SHAPE,
    TAPE
}

/**
 * Gelişmiş silgi çalışma modları.
 */
enum class EraserMode(val label: String) {
    STROKE("Vuruş Silgisi"),
    PRECISION("Kısmi Silgi"),
    LASSO("Kement")
}

/**
 * Silgi ayarları: boyut (`10f..100f`), silme modu, "Yalnızca Vurgu Kalemi İzlerini Sil" ve
 * Freenotes tarzı "Otomatik seçim kaldır" (Auto-Deselect) seçeneği.
 */
@androidx.compose.runtime.Immutable
data class EraserSettings(
    val sizePx: Float = 28f,
    val mode: EraserMode = EraserMode.PRECISION,
    val highlighterOnly: Boolean = false,
    val autoDeselect: Boolean = false,
    val pressureSensitive: Boolean = false
)

/**
 * Freenotes tarzı Kement (Lasso) seçim şekli (geriye dönük uyumluluk için korunur).
 */
enum class LassoMode(val label: String) {
    FREEHAND("Serbest"),
    RECTANGLE("Dikdörtgen");

    fun toShapeMode(): LassoShapeMode = when (this) {
        FREEHAND -> LassoShapeMode.FREEHAND
        RECTANGLE -> LassoShapeMode.RECTANGLE
    }
}

/**
 * Kement (Lasso) seçim şekli modu (M10).
 */
enum class LassoShapeMode(val label: String) {
    FREEHAND("Serbest Şekil"),
    RECTANGLE("Düzenli Şekil");

    fun toLassoMode(): LassoMode = when (this) {
        FREEHAND -> LassoMode.FREEHAND
        RECTANGLE -> LassoMode.RECTANGLE
    }
}

/**
 * Kement (Lasso) nesne türü filtreleri (M10).
 * Vurgu kalemi (`PenType.HIGHLIGHTER`) ile normal el yazısı birbirinden ayrı filtrelenir.
 */
@androidx.compose.runtime.Immutable
data class LassoFilter(
    val includeHandwriting: Boolean = true,
    val includeHighlighter: Boolean = true,
    val includeText: Boolean = true,
    val includeImages: Boolean = true,
    val includeTapes: Boolean = true,
    val includeShapes: Boolean = true,
    val includeStickers: Boolean = true
)

/**
 * Freenotes tarzı Kement (Lasso) ayarları: seçim modu ve nesne türü filtreleri.
 */
@androidx.compose.runtime.Immutable
data class LassoSettings(
    val mode: LassoMode = LassoMode.FREEHAND,
    val includeHandwriting: Boolean = true,
    val includeHighlighter: Boolean = true,
    val includeText: Boolean = true,
    val includeImages: Boolean = true,
    val includeTapes: Boolean = true,
    val includeShapes: Boolean = true,
    val includeStickers: Boolean = true
) {
    fun toLassoFilter(): LassoFilter = LassoFilter(
        includeHandwriting = includeHandwriting,
        includeHighlighter = includeHighlighter,
        includeText = includeText,
        includeImages = includeImages,
        includeTapes = includeTapes,
        includeShapes = includeShapes,
        includeStickers = includeStickers
    )
}

/**
 * Gelişmiş kalem çeşitleri ve her kalem tipinin varsayılan kalınlığı.
 */
enum class PenType(
    val label: String,
    val defaultWidthPx: Float
) {
    BALLPOINT("Tükenmez", defaultWidthPx = 7f),
    FOUNTAIN("Dolma Kalem", defaultWidthPx = 10f),
    FLUID("Akışkan Kalem", defaultWidthPx = 12f),
    CALLIGRAPHY("Kaligrafi", defaultWidthPx = 12f),
    TECHNICAL("Teknik Kalem", defaultWidthPx = 4.5f),
    WATERCOLOR("Sulu Boya", defaultWidthPx = 22f),
    PENCIL("Kurşun Kalem", defaultWidthPx = 9f),
    HIGHLIGHTER("Fosforlu", defaultWidthPx = 30f),
    DASHED_LINE("Çizgi Kalemi", defaultWidthPx = 6f),
    LASER("Lazer Kalem", defaultWidthPx = 8f)
}

/**
 * Çizgi Kalemi (`PenType.DASHED_LINE`) kesikli/noktalı/dalgalı/zikzak stil seçenekleri.
 */
enum class DashStyle(val label: String, val symbol: String) {
    DASHED("Kesikli", "- - -"),
    DOTTED("Noktalı", "• • •"),
    DASH_DOT("Uzun-Kısa", "— • —"),
    WAVY("Dalgalı", "~~~"),
    ZIGZAG("Zikzak", "/\\/")
}

/**
 * Lazer Kalem (`PenType.LASER`) çalışma modları.
 */
enum class LaserMode(val label: String) {
    TRAIL("İz Bırakan"),
    DOT("Nokta Lazer")
}

/**
 * Sayfa boyutu ve çalışma alanı modları.
 */
enum class PageFormat(
    val label: String,
    val pageWidth: Float,
    val pageHeight: Float
) {
    INFINITE("Sınırsız Tuval", pageWidth = 0f, pageHeight = 0f),
    A4_PORTRAIT("A4 Dikey", pageWidth = 1190f, pageHeight = 1684f),
    WIDESCREEN_16_9("16:9 Sunum", pageWidth = 1920f, pageHeight = 1080f);

    val isBounded: Boolean get() = this != INFINITE

    companion object {
        const val PAGE_GAP = 48f
    }
}

/**
 * Freenotes tarzı Sayfa Çevirme Modları (Google M3 Sayfa Ayarları):
 * - [HORIZONTAL_CONTINUOUS]: Yatay (kesintisiz) akıcı kaydırma.
 * - [HORIZONTAL_PAGED]: Yatay (sayfa sayfa) kitap çevirme efekti.
 * - [VERTICAL]: Dikey sürekli akış (varsayılan).
 * - [DOUBLE_PAGE]: Çift Sayfa (iki sayfa yan yana kitap düzeni).
 */
enum class PageScrollDirection(val label: String, val shortDesc: String) {
    HORIZONTAL_CONTINUOUS("Yatay (Kesintisiz)", "Yan yana akıcı kayar"),
    HORIZONTAL_PAGED("Yatay (Sayfa Sayfa)", "Sayfa sayfa geçer"),
    VERTICAL("Dikey", "Yukarıdan aşağıya akar"),
    DOUBLE_PAGE("Çift Sayfa", "İki sayfa yan yana");

    val isHorizontal: Boolean
        get() = this == HORIZONTAL_CONTINUOUS || this == HORIZONTAL_PAGED
}

/**
 * Yüzen araç çubuğunun yapışabileceği 4 ekran kenarı.
 */
enum class ToolbarDockPosition(val label: String) {
    TOP("Üst"),
    BOTTOM("Alt"),
    LEFT("Sol"),
    RIGHT("Sağ");

    val isVertical: Boolean get() = this == LEFT || this == RIGHT
}

/**
 * Dinamik olarak Canvas üzerine çizilen çözünürlükten bağımsız kağıt stilleri.
 */
enum class PaperStyle(val label: String) {
    BLANK("Boş"),
    LINED("Çizgili"),
    GRID("Kareli"),
    DOTTED("Noktalı"),
    CORNELL("Cornell"),
    WEEKLY_PLANNER("Haftalık"),
    MUSIC_STAFF("Müzik"),
    ISOMETRIC("İzometrik"),
    DAILY_PLANNER("Günlük Plan"),
    MEETING_NOTES("Toplantı"),
    TWO_COLUMN("2 Sütun"),
    THREE_COLUMN("3 Sütun"),
    CORNELL_GRID("Cornell Kareli"),
    ENGINEERING_GRID("Milimetrik");

    companion object {
        /**
         * Arayüz seçicilerinde gösterilen sadeleştirilmiş ve birbirinden tamamen farklı 8 temel kağıt stili.
         * Eski notlarla geriye dönük uyumluluk için tüm enum değerleri korunur.
         */
        val PickerStyles: List<PaperStyle> = listOf(
            BLANK,
            LINED,
            GRID,
            DOTTED,
            CORNELL,
            WEEKLY_PLANNER,
            MUSIC_STAFF,
            ISOMETRIC
        )
    }
}

/**
 * Kağıt renk temaları.
 */
enum class PaperTheme(
    val label: String,
    val backgroundColor: Color,
    val lineColor: Color,
    val marginLineColor: Color,
    val isDark: Boolean
) {
    CLASSIC_WHITE(
        label = "Beyaz",
        backgroundColor = Color(0xFFFFFFFF),
        lineColor = Color(0xFFDDE2EA),
        marginLineColor = Color(0xFFFCA5A5),
        isDark = false
    ),
    WARM_CREAM(
        label = "Krem",
        backgroundColor = Color(0xFFFAF3E0),
        lineColor = Color(0xFFE5DAC1),
        marginLineColor = Color(0xFFE8A598),
        isDark = false
    ),
    DARK_PAPER(
        label = "Siyah",
        backgroundColor = Color(0xFF000000),
        lineColor = Color(0xFF2C2E33),
        marginLineColor = Color(0xFF475569),
        isDark = true
    )
}

/**
 * Kağıt çizgi / kare / nokta aralığı seçenekleri.
 */
enum class PaperSpacing(
    val label: String,
    val spacingDp: Dp
) {
    NARROW("Dar", 24.dp),
    MEDIUM("Orta", 32.dp),
    WIDE("Geniş", 40.dp)
}

/**
 * Yazı kalemleri için hızlı renk paleti.
 */
enum class PenColorOption(
    val label: String,
    val color: Color
) {
    BLACK("Siyah", Color(0xFF1C1B1F)),
    WHITE("Beyaz", Color(0xFFF3F3F3)),
    NAVY("Lacivert", Color(0xFF1A3A6E)),
    RED("Kırmızı", Color(0xFFC62828)),
    GREEN("Yeşil", Color(0xFF2E7D32)),
    PURPLE("Mor", Color(0xFF6A1B9A))
}

/**
 * Fosforlu kalem için canlı yarı saydam vurgulayıcı renk paleti.
 */
enum class HighlighterColorOption(
    val label: String,
    val color: Color
) {
    YELLOW("Sarı", Color(0xFFFFEB3B)),
    GREEN("Yeşil", Color(0xFF81C784)),
    PINK("Pembe", Color(0xFFF48FB1)),
    BLUE("Mavi", Color(0xFF64B5F6)),
    ORANGE("Turuncu", Color(0xFFFFB74D))
}

/**
 * Lazer kalem için neon parlak renk paleti.
 */
enum class LaserColorOption(
    val label: String,
    val color: Color
) {
    RED("Neon Kırmızı", Color(0xFFFF1744)),
    GREEN("Neon Yeşil", Color(0xFF00E676)),
    BLUE("Neon Mavi", Color(0xFF2979FF)),
    PURPLE("Neon Mor", Color(0xFFD500F9)),
    YELLOW("Neon Sarı", Color(0xFFFFEA00))
}
