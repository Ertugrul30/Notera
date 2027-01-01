package com.inknote.app.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color

enum class AppIconCategory(val title: String) {
    SOLID("Düz Renkler"),
    SPECIAL("Özel Tasarımlar")
}

/**
 * Notera için gerçek Android `activity-alias` destekli 42 adet özelleştirilebilir uygulama simgesi
 * (23 Düz Renk + 19 Özel Tasarım: V1.1.2'deki 12 klasik simgeye ek 15 yeni düz renk + 15 yeni özel tasarım).
 */
enum class NoteraAppIcon(
    val aliasClassName: String,
    val label: String,
    val category: AppIconCategory,
    val bgStart: Color,
    val bgEnd: Color,
    val nibColor: Color,
    val accentColor: Color
) {
    // --- KLASİK DÜZ RENKLER (8) ---
    DEFAULT(
        "com.inknote.app.MainActivityDefault", "Klasik Gece", AppIconCategory.SOLID,
        Color(0xFF0F172A), Color(0xFF1E293B), Color.White, Color(0xFF38BDF8)
    ),
    WHITE(
        "com.inknote.app.MainActivityWhite", "Saf Beyaz", AppIconCategory.SOLID,
        Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFF0F172A), Color(0xFF2563EB)
    ),
    OCEAN(
        "com.inknote.app.MainActivityOcean", "Okyanus", AppIconCategory.SOLID,
        Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color.White, Color(0xFF7DD3FC)
    ),
    EMERALD(
        "com.inknote.app.MainActivityEmerald", "Zümrüt", AppIconCategory.SOLID,
        Color(0xFF059669), Color(0xFF065F46), Color.White, Color(0xFF6EE7B7)
    ),
    ROSE(
        "com.inknote.app.MainActivityRose", "Gül Pembe", AppIconCategory.SOLID,
        Color(0xFFE11D48), Color(0xFF9F1239), Color.White, Color(0xFFFBCFE8)
    ),
    VIOLET(
        "com.inknote.app.MainActivityViolet", "Mor", AppIconCategory.SOLID,
        Color(0xFF7C3AED), Color(0xFF4C1D95), Color.White, Color(0xFFDDD6FE)
    ),
    AMBER(
        "com.inknote.app.MainActivityAmber", "Kehribar", AppIconCategory.SOLID,
        Color(0xFFEA580C), Color(0xFF9A3412), Color.White, Color(0xFFFDE68A)
    ),
    GRAPHITE(
        "com.inknote.app.MainActivityGraphite", "Grafit", AppIconCategory.SOLID,
        Color(0xFF1E293B), Color(0xFF020617), Color(0xFFF8FAFC), Color(0xFF94A3B8)
    ),

    // --- 15 YENİ DÜZ RENK ---
    TEAL(
        "com.inknote.app.MainActivityTeal", "Turkuaz", AppIconCategory.SOLID,
        Color(0xFF0D9488), Color(0xFF115E59), Color.White, Color(0xFF99F6E4)
    ),
    INDIGO(
        "com.inknote.app.MainActivityIndigo", "Çivit", AppIconCategory.SOLID,
        Color(0xFF4338CA), Color(0xFF312E81), Color.White, Color(0xFFA5B4FC)
    ),
    CORAL(
        "com.inknote.app.MainActivityCoral", "Mercan", AppIconCategory.SOLID,
        Color(0xFFF43F5E), Color(0xFFBE123C), Color.White, Color(0xFFFECDD3)
    ),
    CRIMSON(
        "com.inknote.app.MainActivityCrimson", "Kızıl", AppIconCategory.SOLID,
        Color(0xFFB91C1C), Color(0xFF7F1D1D), Color.White, Color(0xFFFCA5A5)
    ),
    LAVENDER(
        "com.inknote.app.MainActivityLavender", "Lavanta", AppIconCategory.SOLID,
        Color(0xFF9333EA), Color(0xFF6B21A8), Color.White, Color(0xFFE9D5FF)
    ),
    SKY(
        "com.inknote.app.MainActivitySky", "Gökyüzü", AppIconCategory.SOLID,
        Color(0xFF0284C7), Color(0xFF075985), Color.White, Color(0xFFBAE6FD)
    ),
    MINT(
        "com.inknote.app.MainActivityMint", "Nane", AppIconCategory.SOLID,
        Color(0xFF10B981), Color(0xFF047857), Color.White, Color(0xFFA7F3D0)
    ),
    LIME(
        "com.inknote.app.MainActivityLime", "Fıstık Yeşili", AppIconCategory.SOLID,
        Color(0xFF65A30D), Color(0xFF3F6212), Color.White, Color(0xFFD9F99D)
    ),
    SUNFLOWER(
        "com.inknote.app.MainActivitySunflower", "Ayçiçeği", AppIconCategory.SOLID,
        Color(0xFFCA8A04), Color(0xFF854D0E), Color.White, Color(0xFFFEF08A)
    ),
    PEACH(
        "com.inknote.app.MainActivityPeach", "Şeftali", AppIconCategory.SOLID,
        Color(0xFFFB7185), Color(0xFFEA580C), Color.White, Color(0xFFFFEDD5)
    ),
    MOCHA(
        "com.inknote.app.MainActivityMocha", "Moka", AppIconCategory.SOLID,
        Color(0xFF78350F), Color(0xFF451A03), Color(0xFFFEF3C7), Color(0xFFFDE68A)
    ),
    COBALT(
        "com.inknote.app.MainActivityCobalt", "Kobalt", AppIconCategory.SOLID,
        Color(0xFF1E40AF), Color(0xFF172554), Color.White, Color(0xFF93C5FD)
    ),
    PLUM(
        "com.inknote.app.MainActivityPlum", "Mürdüm", AppIconCategory.SOLID,
        Color(0xFF86198F), Color(0xFF4A044E), Color.White, Color(0xFFF0ABFC)
    ),
    OLIVE(
        "com.inknote.app.MainActivityOlive", "Zeytin", AppIconCategory.SOLID,
        Color(0xFF4D7C0F), Color(0xFF365314), Color.White, Color(0xFFBEF264)
    ),
    SLATE(
        "com.inknote.app.MainActivitySlate", "Arduvaz", AppIconCategory.SOLID,
        Color(0xFF475569), Color(0xFF1E293B), Color(0xFFF8FAFC), Color(0xFFCBD5E1)
    ),

    // --- KLASİK ÖZEL TASARIMLAR (4) ---
    NEON(
        "com.inknote.app.MainActivityNeon", "Neon Siber", AppIconCategory.SPECIAL,
        Color(0xFF0F0529), Color(0xFF3B0764), Color(0xFF38BDF8), Color(0xFFF472B6)
    ),
    GOLD(
        "com.inknote.app.MainActivityGold", "Altın Lüks", AppIconCategory.SPECIAL,
        Color(0xFF1C1917), Color(0xFF44403C), Color(0xFFFACC15), Color(0xFFFEF08A)
    ),
    PASTEL(
        "com.inknote.app.MainActivityPastel", "Pastel Bulut", AppIconCategory.SPECIAL,
        Color(0xFFFBCFE8), Color(0xFFBAE6FD), Color(0xFF1E293B), Color(0xFFEC4899)
    ),
    AURORA(
        "com.inknote.app.MainActivityAurora", "Kuzey Işıkları", AppIconCategory.SPECIAL,
        Color(0xFF0F172A), Color(0xFF0D9488), Color.White, Color(0xFF34D399)
    ),

    // --- 15 YENİ ÖZEL TASARIM ---
    BLOSSOM(
        "com.inknote.app.MainActivityBlossom", "Bahar Çiçeği", AppIconCategory.SPECIAL,
        Color(0xFFFDA4AF), Color(0xFFF43F5E), Color.White, Color(0xFFFFF1F2)
    ),
    CARBON(
        "com.inknote.app.MainActivityCarbon", "Karbon Fiber", AppIconCategory.SPECIAL,
        Color(0xFF111827), Color(0xFF374151), Color(0xFFF9FAFB), Color(0xFF60A5FA)
    ),
    CYBERMINT(
        "com.inknote.app.MainActivityCybermint", "Siber Nane", AppIconCategory.SPECIAL,
        Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF5EEAD4), Color(0xFFFDE047)
    ),
    DAWN(
        "com.inknote.app.MainActivityDawn", "Şafak Vakti", AppIconCategory.SPECIAL,
        Color(0xFFFDBA74), Color(0xFFEC4899), Color.White, Color(0xFFFEF3C7)
    ),
    GLACIER(
        "com.inknote.app.MainActivityGlacier", "Buzul", AppIconCategory.SPECIAL,
        Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF7DD3FC)
    ),
    PRISM(
        "com.inknote.app.MainActivityPrism", "Prizma", AppIconCategory.SPECIAL,
        Color(0xFF312E81), Color(0xFFDB2777), Color.White, Color(0xFF38BDF8)
    ),
    RUBYNIGHT(
        "com.inknote.app.MainActivityRubynight", "Yakut Gece", AppIconCategory.SPECIAL,
        Color(0xFF1F0A14), Color(0xFF881337), Color(0xFFFDA4AF), Color(0xFFFACC15)
    ),
    STARLIGHT(
        "com.inknote.app.MainActivityStarlight", "Yıldız Işığı", AppIconCategory.SPECIAL,
        Color(0xFF0B1120), Color(0xFF1E3A8A), Color(0xFFF8FAFC), Color(0xFFFDE047)
    ),
    SUNSET(
        "com.inknote.app.MainActivitySunset", "Gün Batımı", AppIconCategory.SPECIAL,
        Color(0xFFF97316), Color(0xFFBE185D), Color(0xFFFFFBEB), Color(0xFFFDE047)
    ),
    GALAXY(
        "com.inknote.app.MainActivityGalaxy", "Galaksi", AppIconCategory.SPECIAL,
        Color(0xFF090D1F), Color(0xFF4C1D95), Color(0xFFE0E7FF), Color(0xFF38BDF8)
    ),
    SAKURA(
        "com.inknote.app.MainActivitySakura", "Sakura", AppIconCategory.SPECIAL,
        Color(0xFFFCE7F3), Color(0xFFF472B6), Color(0xFF831843), Color(0xFFBE185D)
    ),
    EMERALDGOLD(
        "com.inknote.app.MainActivityEmeraldgold", "Zümrüt Altın", AppIconCategory.SPECIAL,
        Color(0xFF022C22), Color(0xFF065F46), Color(0xFFFACC15), Color(0xFF6EE7B7)
    ),
    VOLCANO(
        "com.inknote.app.MainActivityVolcano", "Volkan", AppIconCategory.SPECIAL,
        Color(0xFF1C1917), Color(0xFF991B1B), Color(0xFFFB923C), Color(0xFFFDE047)
    ),
    ARCTIC(
        "com.inknote.app.MainActivityArctic", "Kutup Buzulu", AppIconCategory.SPECIAL,
        Color(0xFFE0F2FE), Color(0xFF0284C7), Color(0xFF0C4A6E), Color.White
    ),
    ROYAL(
        "com.inknote.app.MainActivityRoyal", "Kraliyet", AppIconCategory.SPECIAL,
        Color(0xFF1E1B4B), Color(0xFF7E22CE), Color(0xFFFDE047), Color(0xFFC4B5FD)
    )
}

object AppIconManager {

    fun applyIcon(context: Context, selected: NoteraAppIcon) {
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        // Önce yeni aktif simgeyi etkinleştir, ardından diğerlerini kapat (HyperOS/MIUI çökme koruması)
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, selected.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
        NoteraAppIcon.entries.forEach { icon ->
            if (icon != selected) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, icon.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
