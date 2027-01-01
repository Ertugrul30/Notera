package com.inknote.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import java.util.Locale
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inknote.app.data.preferences.AppSettings
import com.inknote.app.data.preferences.SettingsDataStore
import com.inknote.app.ui.canvas.StylusButtonBus
import com.inknote.app.ui.navigation.InkNoteNavHost
import com.inknote.app.ui.theme.InkNoteTheme

/**
 * Notera uygulamasının giriş noktası.
 * - Yüksek yenileme hızı (90Hz / 120Hz) ekran modunu etkinleştirir (Redmi Pad / HyperOS akıcılığı).
 * - Aktif kalem (Redmi Smart Pen / S-Pen) için `requestUnbufferedDispatch` ile VSYNC giriş gecikmesini kaldırır.
 * - Kalem fiziksel yan tuş olaylarını ham OS seviyesinde [StylusButtonBus]'a iletir.
 */
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val wrapped = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val tag = SettingsDataStore.readPersistedLanguageTag(newBase)
            if (tag.isNotBlank()) {
                val locale = Locale.forLanguageTag(tag)
                Locale.setDefault(locale)
                val config = Configuration(newBase.resources.configuration)
                config.setLocale(locale)
                config.setLayoutDirection(locale)
                newBase.createConfigurationContext(config)
            } else {
                newBase
            }
        } else {
            newBase
        }
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(
                    lightScrim = Color.TRANSPARENT,
                    darkScrim = Color.TRANSPARENT
                ),
                navigationBarStyle = SystemBarStyle.auto(
                    lightScrim = Color.TRANSPARENT,
                    darkScrim = Color.TRANSPARENT
                )
            )
        }

        enableHighRefreshRate()

        setContent {
            val settingsStore = remember { SettingsDataStore(applicationContext) }
            val appSettings by settingsStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )

            androidx.compose.runtime.LaunchedEffect(appSettings.keepScreenOn) {
                runCatching {
                    if (appSettings.keepScreenOn) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(appSettings.fullScreenMode) {
                runCatching {
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (appSettings.fullScreenMode) {
                        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            InkNoteTheme(
                themeMode = appSettings.themeMode,
                dynamicColor = appSettings.useDynamicColor,
                accentTheme = appSettings.accentTheme,
                customAccentHex = appSettings.customAccentHex
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize()
                ) {
                    InkNoteNavHost()
                    if (appSettings.showStartupAnimation) {
                        com.inknote.app.ui.components.StartupSplashOverlay(
                            style = appSettings.startupAnimationStyle
                        )
                    }
                }
            }
        }
    }

    private fun enableHighRefreshRate() {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentDisplay.mode.physicalWidth &&
                        it.physicalHeight == currentDisplay.mode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: return
            val attrs = window.attributes
            attrs.preferredDisplayModeId = bestMode.modeId
            attrs.preferredRefreshRate = bestMode.refreshRate
            window.attributes = attrs
        }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent?): Boolean {
        StylusButtonBus.onMotionEvent(ev)
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev != null) {
            // Aktif kalem girişinde Android VSYNC tamponlamasını atla (düşük gecikme)
            if (ev.actionMasked == MotionEvent.ACTION_DOWN &&
                (ev.isFromSource(InputDevice.SOURCE_STYLUS) ||
                    (ev.pointerCount > 0 && ev.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS))
            ) {
                runCatching { window.decorView.requestUnbufferedDispatch(ev) }
            }
            StylusButtonBus.onMotionEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (StylusButtonBus.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }
}
