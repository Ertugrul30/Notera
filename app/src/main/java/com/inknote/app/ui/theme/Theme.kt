package com.inknote.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.inknote.app.data.preferences.AppThemeMode

private const val THEME_ANIM_MS = 350

/**
 * Notera'nın sıfır-sarı, saf ve soğuk semantik renk tokenları.
 * Açık ↔ Koyu mod geçişlerinde tüm renkler 350ms yumuşak geçişle akar.
 */
@Immutable
data class KalemtiExtendedColors(
    val isDark: Boolean,
    val editorTopBar: Color,
    val editorToolbar: Color,
    val editorBorder: Color,
    val editorAccent: Color,
    val editorActiveChip: Color,
    val editorContentPrimary: Color,
    val editorContentSecondary: Color,
    val shelfHighlight: Color,
    val shelfShadow: Color,
    val success: Color,
    val recordingRed: Color
)

private val LightExtendedColors = KalemtiExtendedColors(
    isDark = false,
    editorTopBar = Color(0xFFF0F4F9),
    editorToolbar = Color(0xFAFFFFFF),
    editorBorder = Color(0xFFDDE3EA),
    editorAccent = LightPrimary,
    editorActiveChip = Color(0xFFD3E3FD),
    editorContentPrimary = Color(0xFF1F1F1F),
    editorContentSecondary = Color(0xFF444746),
    shelfHighlight = Color(0xFFDDE3EA),
    shelfShadow = Color(0x18000000),
    success = Color(0xFF146C2E),
    recordingRed = Color(0xFFD93025)
)

private val DarkExtendedColors = KalemtiExtendedColors(
    isDark = true,
    editorTopBar = Color(0xFF1E1F20),
    editorToolbar = Color(0xF8282A2C),
    editorBorder = Color(0xFF3C4043),
    editorAccent = DarkPrimary,
    editorActiveChip = Color(0xFF004A77),
    editorContentPrimary = Color(0xFFE3E3E3),
    editorContentSecondary = Color(0xFFC4C7C5),
    shelfHighlight = Color(0xFF3C4043),
    shelfShadow = Color(0x55000000),
    success = Color(0xFF6DD58C),
    recordingRed = Color(0xFFF28B82)
)

val LocalKalemtiColors = staticCompositionLocalOf { LightExtendedColors }

object KalemtiTheme {
    val colors: KalemtiExtendedColors
        @Composable get() = LocalKalemtiColors.current
}

private val PureWhiteLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

private val DeepObsidianDarkScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

@Composable
private fun animColor(target: Color): Color {
    val c by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = THEME_ANIM_MS),
        label = "themeColor"
    )
    return c
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = animColor(target.primary),
    onPrimary = animColor(target.onPrimary),
    primaryContainer = animColor(target.primaryContainer),
    onPrimaryContainer = animColor(target.onPrimaryContainer),
    secondary = animColor(target.secondary),
    onSecondary = animColor(target.onSecondary),
    secondaryContainer = animColor(target.secondaryContainer),
    onSecondaryContainer = animColor(target.onSecondaryContainer),
    background = animColor(target.background),
    onBackground = animColor(target.onBackground),
    surface = animColor(target.surface),
    onSurface = animColor(target.onSurface),
    surfaceVariant = animColor(target.surfaceVariant),
    onSurfaceVariant = animColor(target.onSurfaceVariant),
    surfaceContainerLowest = animColor(target.surfaceContainerLowest),
    surfaceContainerLow = animColor(target.surfaceContainerLow),
    surfaceContainer = animColor(target.surfaceContainer),
    surfaceContainerHigh = animColor(target.surfaceContainerHigh),
    surfaceContainerHighest = animColor(target.surfaceContainerHighest),
    outline = animColor(target.outline),
    outlineVariant = animColor(target.outlineVariant)
)

@Composable
fun InkNoteTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    accentTheme: com.inknote.app.data.preferences.AppAccentTheme =
        com.inknote.app.data.preferences.AppAccentTheme.NOTERA_BLUE,
    customAccentHex: String? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            runCatching {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrElse {
                if (useDark) DeepObsidianDarkScheme else PureWhiteLightScheme
            }
        }
        useDark -> DeepObsidianDarkScheme
        else -> PureWhiteLightScheme
    }
    val parsedCustomColor = remember(customAccentHex) {
        customAccentHex?.let { hex ->
            runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
        }
    }
    val targetScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseScheme
    } else if (parsedCustomColor != null) {
        val customPrimary = if (useDark) {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color.White, 0.25f)
        } else {
            parsedCustomColor
        }
        val customContainer = if (useDark) {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color(0xFF141821), 0.72f)
        } else {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color.White, 0.84f)
        }
        baseScheme.copy(
            primary = customPrimary,
            primaryContainer = customContainer,
            secondaryContainer = customContainer
        )
    } else if (accentTheme == com.inknote.app.data.preferences.AppAccentTheme.NOTERA_BLUE) {
        baseScheme
    } else if (useDark) {
        baseScheme.copy(
            primary = Color(accentTheme.darkPrimary),
            primaryContainer = Color(accentTheme.darkContainer),
            secondaryContainer = Color(accentTheme.darkContainer)
        )
    } else {
        baseScheme.copy(
            primary = Color(accentTheme.lightPrimary),
            primaryContainer = Color(accentTheme.lightContainer),
            secondaryContainer = Color(accentTheme.lightContainer),
            background = Color(accentTheme.lightBgTint),
            surface = Color(accentTheme.lightBgTint)
        )
    }

    val animatedScheme = animateColorScheme(targetScheme)
    val baseExt = if (useDark) DarkExtendedColors else LightExtendedColors
    val targetExt = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseExt
    } else if (parsedCustomColor != null) {
        val customPrimary = if (useDark) {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color.White, 0.25f)
        } else {
            parsedCustomColor
        }
        val customContainer = if (useDark) {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color(0xFF141821), 0.72f)
        } else {
            androidx.compose.ui.graphics.lerp(parsedCustomColor, Color.White, 0.84f)
        }
        baseExt.copy(
            editorAccent = customPrimary,
            editorActiveChip = customContainer
        )
    } else if (accentTheme == com.inknote.app.data.preferences.AppAccentTheme.NOTERA_BLUE) {
        baseExt
    } else if (useDark) {
        baseExt.copy(
            editorAccent = Color(accentTheme.darkPrimary),
            editorActiveChip = Color(accentTheme.darkContainer)
        )
    } else {
        baseExt.copy(
            editorAccent = Color(accentTheme.lightPrimary),
            editorActiveChip = Color(accentTheme.lightContainer)
        )
    }
    val animatedExt = KalemtiExtendedColors(
        isDark = useDark,
        editorTopBar = animColor(targetExt.editorTopBar),
        editorToolbar = animColor(targetExt.editorToolbar),
        editorBorder = animColor(targetExt.editorBorder),
        editorAccent = animColor(targetExt.editorAccent),
        editorActiveChip = animColor(targetExt.editorActiveChip),
        editorContentPrimary = animColor(targetExt.editorContentPrimary),
        editorContentSecondary = animColor(targetExt.editorContentSecondary),
        shelfHighlight = animColor(targetExt.shelfHighlight),
        shelfShadow = animColor(targetExt.shelfShadow),
        success = animColor(targetExt.success),
        recordingRed = animColor(targetExt.recordingRed)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalKalemtiColors provides animatedExt) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = InkNoteTypography,
            content = content
        )
    }
}
