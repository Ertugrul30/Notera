package com.inknote.app.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// RESMİ GOOGLE MATERIAL DESIGN 3 — AÇIK MOD (GOOGLE WORKSPACE LIGHT)
// =========================================================================
val LightBackground = Color(0xFFFFFFFF)              // Saf beyaz zemin
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)  // Yüzen araç çubuğu & not kartları
val LightSurfaceContainerLow = Color(0xFFF8FAFD)     // Hafif mavi-gri alt yüzey
val LightSurfaceContainer = Color(0xFFF0F4F9)        // Google arama çubuğu, üst bar, NavigationRail/Bar
val LightSurfaceContainerHigh = Color(0xFFE9EEF6)    // Yükselmiş menüler, popover, FAB alt butonları
val LightSurfaceContainerHighest = Color(0xFFDDE3EA) // Switch kapalı track & kontrol zemini

val LightPrimary = Color(0xFF0B57D0)                 // Resmi Google Blue
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD3E3FD)        // Google aktif pill / seçili çip
val LightOnPrimaryContainer = Color(0xFF041E49)

val LightSecondary = Color(0xFF00639B)               // Google Workspace ikincil mavi
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFC2E7FF)
val LightOnSecondaryContainer = Color(0xFF001D35)

val LightTertiary = Color(0xFF146C2E)                // Google Green (onay / başarı)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFC4EED0)
val LightOnTertiaryContainer = Color(0xFF072711)

val LightOnBackground = Color(0xFF1F1F1F)            // Google birincil koyu metin
val LightOnSurface = Color(0xFF1F1F1F)
val LightOnSurfaceVariant = Color(0xFF444746)        // Google ikincil ikon & metin
val LightOutline = Color(0xFF747775)                 // Switch düğmesi & belirgin çerçeve
val LightOutlineVariant = Color(0xFFDDE3EA)          // İnce Google kart kenarlığı / ayırıcı
val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightOnErrorContainer = Color(0xFF410E0B)

// =========================================================================
// RESMİ GOOGLE MATERIAL DESIGN 3 — KOYU MOD (GOOGLE WORKSPACE DARK)
// =========================================================================
val DarkBackground = Color(0xFF131314)               // Google resmi koyu zemin (saf siyah değil)
val DarkSurface = Color(0xFF131314)
val DarkSurfaceContainerLowest = Color(0xFF0E0E0E)
val DarkSurfaceContainerLow = Color(0xFF1B1B1D)
val DarkSurfaceContainer = Color(0xFF1E1F20)         // Google Dark üst bar, NavigationRail/Bar, not kartları
val DarkSurfaceContainerHigh = Color(0xFF282A2C)     // Yüzen araç çubuğu, arama çubuğu, popover, Snackbar
val DarkSurfaceContainerHighest = Color(0xFF333537)  // Switch kapalı track & kontrol zemini

val DarkPrimary = Color(0xFFA8C7FA)                  // Resmi Google Dark Blue
val DarkOnPrimary = Color(0xFF062E6F)
val DarkPrimaryContainer = Color(0xFF004A77)         // Google Dark aktif pill / seçili çip
val DarkOnPrimaryContainer = Color(0xFFC2E7FF)

val DarkSecondary = Color(0xFF7FCFFF)
val DarkOnSecondary = Color(0xFF003355)
val DarkSecondaryContainer = Color(0xFF004A77)
val DarkOnSecondaryContainer = Color(0xFFC2E7FF)

val DarkTertiary = Color(0xFF6DD58C)                 // Google Dark Green (onay / başarı)
val DarkOnTertiary = Color(0xFF0A3818)
val DarkTertiaryContainer = Color(0xFF0F5223)
val DarkOnTertiaryContainer = Color(0xFFC4EED0)

val DarkOnBackground = Color(0xFFE3E3E3)             // Google kırık beyaz metin
val DarkOnSurface = Color(0xFFE3E3E3)
val DarkOnSurfaceVariant = Color(0xFFC4C7C5)         // Google ikincil ikon & metin
val DarkOutline = Color(0xFF8E918F)                  // Switch düğmesi & belirgin çerçeve
val DarkOutlineVariant = Color(0xFF3C4043)           // İnce Google Dark kart kenarlığı
val DarkError = Color(0xFFF2B8B5)
val DarkOnError = Color(0xFF601410)
val DarkErrorContainer = Color(0xFF8C1D18)
val DarkOnErrorContainer = Color(0xFFF9DEDC)

// Geriye dönük uyumluluk sabitleri
val PaperCream = Color(0xFFFFFFFF)
val ToolbarSurface = LightSurfaceContainerLowest
val ToolbarBorder = LightOutlineVariant
val InkPrimary = LightPrimary
val InkOnPrimary = LightOnPrimary
val InkPrimaryContainer = LightPrimaryContainer
val InkOnPrimaryContainer = LightOnPrimaryContainer
val InkSecondary = LightSecondary
val InkOnSecondary = LightOnSecondary
val InkSecondaryContainer = LightSecondaryContainer
val InkOnSecondaryContainer = LightOnSecondaryContainer
val InkSurface = LightBackground
val InkOnSurface = LightOnSurface
val InkOnSurfaceVariant = LightOnSurfaceVariant
val InkOutline = LightOutline
val InkError = LightError
