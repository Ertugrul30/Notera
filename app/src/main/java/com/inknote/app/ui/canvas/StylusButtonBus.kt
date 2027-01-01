package com.inknote.app.ui.canvas

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aktif kalemlerden (Samsung S Pen, Redmi Smart Pen, Redmi Smart Pen 1s, Xiaomi Focus Pen,
 * Huawei/Lenovo/OPPO/vivo) gelen fiziksel tuş ve dokunma hareketleri.
 */
enum class StylusGestureEvent(val displayName: String) {
    PRIMARY_CLICK("Ana Düğme (Tek Tık)"),
    SECONDARY_CLICK("Yan Düğme (Tek Tık)"),
    LONG_PRESS("Düğme (Uzun Basma)"),
    DOUBLE_TAP("Kalem (Çift Dokunuş)"),
    SLIDE_UP("Yukarı Kaydır"),
    SLIDE_DOWN("Aşağı Kaydır")
}

/**
 * Freenotes tarzı geniş kapsamlı aktif kalem fiziksel tuş yakalayıcısı:
 * - Ham `MotionEvent`: `BUTTON_STYLUS_PRIMARY`, `BUTTON_STYLUS_SECONDARY`, `BUTTON_SECONDARY`,
 *   `BUTTON_TERTIARY`, `ACTION_SCROLL` (Focus Pen kaydırma) ve `TOOL_TYPE_ERASER` geçişi.
 * - Ham `KeyEvent`: `KEYCODE_STYLUS_BUTTON_*` (312–315), ayrıca Xiaomi HyperOS / Redmi Smart Pen 1s
 *   kalemlerinin Bluetooth/HID üzerinden gönderdiği `KEYCODE_PAGE_UP` (92), `KEYCODE_PAGE_DOWN` (93),
 *   `KEYCODE_F1`–`KEYCODE_F12` ve `KEYCODE_DPAD_UP/DOWN` (kalem cihazından geliyorsa) tuşları.
 * - Ayarlar ekranındaki canlı "Kalem Tuşu Testi" için son algılanan sinyali [lastDetectedSignal] olarak yayınlar.
 */
object StylusButtonBus {

    /** Bölünmüş ekran ve çoklu sekmede kalem tuşu olaylarını yalnızca aktif panele yönlendirir. */
    @Volatile
    var activePaneKey: String? = null

    private const val DEBOUNCE_MS = 220L
    private const val LONG_PRESS_MS = 420L
    private const val DOUBLE_TAP_WINDOW_MS = 380L

    private const val KEYCODE_STYLUS_PRIMARY = 312
    private const val KEYCODE_STYLUS_SECONDARY = 313
    private const val KEYCODE_STYLUS_TERTIARY = 314
    private const val KEYCODE_STYLUS_TAIL = 315

    private val PRIMARY_MASK = MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY
    private val SECONDARY_MASK = MotionEvent.BUTTON_STYLUS_SECONDARY or MotionEvent.BUTTON_TERTIARY

    private val _gestureEvents = MutableSharedFlow<StylusGestureEvent>(extraBufferCapacity = 8)
    val gestureEvents: SharedFlow<StylusGestureEvent> = _gestureEvents.asSharedFlow()

    private val _lastDetectedSignal = MutableStateFlow("Henüz kalem tuşuna basılmadı — test etmek için kalem tuşuna basın")
    val lastDetectedSignal: StateFlow<String> = _lastDetectedSignal.asStateFlow()

    @Volatile private var primaryDownAtMs = 0L
    @Volatile private var primaryLongFired = false
    @Volatile private var wasSecondaryDown = false
    @Volatile private var wasEraserTool = false
    @Volatile private var lastPrimaryReleaseMs = 0L
    @Volatile private var lastEmitMs = 0L

    fun onMotionEvent(ev: MotionEvent?) {
        if (ev == null) return
        if (!isStylusMotionEvent(ev)) return

        val now = System.currentTimeMillis()
        val action = ev.actionMasked

        // Xiaomi Focus Pen / Stylus kaydırma (scroll) hareketi
        if (action == MotionEvent.ACTION_SCROLL) {
            val vScroll = ev.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (vScroll > 0.2f) {
                emitDebounced(StylusGestureEvent.SLIDE_UP, "Stylus Kaydırma (Yukarı)")
                return
            } else if (vScroll < -0.2f) {
                emitDebounced(StylusGestureEvent.SLIDE_DOWN, "Stylus Kaydırma (Aşağı)")
                return
            }
        }

        // Bazı kalemler (S Pen / Redmi Smart Pen) yan tuş basılıyken doğrudan TOOL_TYPE_ERASER gönderir
        val isEraserNow = ev.pointerCount > 0 && ev.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
        if (isEraserNow && !wasEraserTool && (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_DOWN)) {
            emitDebounced(StylusGestureEvent.PRIMARY_CLICK, "Kalem Silgi Tuşu (TOOL_TYPE_ERASER)")
        }
        wasEraserTool = isEraserNow

        val primaryNow = when (action) {
            MotionEvent.ACTION_BUTTON_PRESS ->
                (ev.actionButton and PRIMARY_MASK) != 0 || (ev.buttonState and PRIMARY_MASK) != 0
            MotionEvent.ACTION_BUTTON_RELEASE, MotionEvent.ACTION_CANCEL -> false
            else -> (ev.buttonState and PRIMARY_MASK) != 0
        }

        val secondaryNow = when (action) {
            MotionEvent.ACTION_BUTTON_PRESS ->
                (ev.actionButton and SECONDARY_MASK) != 0 || (ev.buttonState and SECONDARY_MASK) != 0
            MotionEvent.ACTION_BUTTON_RELEASE, MotionEvent.ACTION_CANCEL -> false
            else -> (ev.buttonState and SECONDARY_MASK) != 0
        }

        if (primaryNow) {
            if (primaryDownAtMs == 0L) {
                primaryDownAtMs = now
                primaryLongFired = false
            } else if (!primaryLongFired && (now - primaryDownAtMs) >= LONG_PRESS_MS) {
                primaryLongFired = true
                emitDebounced(StylusGestureEvent.LONG_PRESS, "Ana Düğme Uzun Basma (MotionEvent)")
            }
        } else if (primaryDownAtMs != 0L) {
            val heldMs = now - primaryDownAtMs
            val alreadyLong = primaryLongFired
            primaryDownAtMs = 0L
            primaryLongFired = false
            if (!alreadyLong && heldMs < LONG_PRESS_MS) {
                if (now - lastPrimaryReleaseMs <= DOUBLE_TAP_WINDOW_MS) {
                    lastPrimaryReleaseMs = 0L
                    emitDebounced(StylusGestureEvent.DOUBLE_TAP, "Ana Düğme Çift Dokunuş")
                } else {
                    lastPrimaryReleaseMs = now
                    emitDebounced(StylusGestureEvent.PRIMARY_CLICK, "Ana Düğme Tek Tık (BUTTON_STYLUS_PRIMARY)")
                }
            }
        }

        if (secondaryNow && !wasSecondaryDown) {
            emitDebounced(StylusGestureEvent.SECONDARY_CLICK, "Yan Düğme Tek Tık (BUTTON_STYLUS_SECONDARY)")
        }
        wasSecondaryDown = secondaryNow
    }

    fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val code = event.keyCode
        val now = System.currentTimeMillis()
        val dev = event.device
        val fromStylusOrPenDevice = dev != null && (
            dev.supportsSource(InputDevice.SOURCE_STYLUS) ||
                dev.name.contains("pen", ignoreCase = true) ||
                dev.name.contains("stylus", ignoreCase = true) ||
                dev.name.contains("xiaomi", ignoreCase = true) ||
                dev.name.contains("redmi", ignoreCase = true)
            )

        return when {
            code == KEYCODE_STYLUS_PRIMARY ||
                (code == KeyEvent.KEYCODE_PAGE_DOWN && fromStylusOrPenDevice) ||
                (code == KeyEvent.KEYCODE_F1 && fromStylusOrPenDevice) -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    if (event.repeatCount == 0) {
                        primaryDownAtMs = now
                        primaryLongFired = false
                    } else if (!primaryLongFired && primaryDownAtMs != 0L && (now - primaryDownAtMs) >= LONG_PRESS_MS) {
                        primaryLongFired = true
                        emitDebounced(StylusGestureEvent.LONG_PRESS, "Ana Düğme Uzun Basma (KeyCode=$code)")
                    }
                } else if (event.action == KeyEvent.ACTION_UP) {
                    val alreadyLong = primaryLongFired
                    primaryDownAtMs = 0L
                    primaryLongFired = false
                    if (!alreadyLong) {
                        if (now - lastPrimaryReleaseMs <= DOUBLE_TAP_WINDOW_MS) {
                            lastPrimaryReleaseMs = 0L
                            emitDebounced(StylusGestureEvent.DOUBLE_TAP, "Çift Dokunuş (KeyCode=$code)")
                        } else {
                            lastPrimaryReleaseMs = now
                            emitDebounced(StylusGestureEvent.PRIMARY_CLICK, "Ana Düğme (KeyCode=$code)")
                        }
                    }
                }
                true
            }
            code == KEYCODE_STYLUS_SECONDARY ||
                code == KEYCODE_STYLUS_TERTIARY ||
                code == KEYCODE_STYLUS_TAIL ||
                (code == KeyEvent.KEYCODE_PAGE_UP && fromStylusOrPenDevice) ||
                (code == KeyEvent.KEYCODE_F2 && fromStylusOrPenDevice) -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    emitDebounced(StylusGestureEvent.SECONDARY_CLICK, "Yan Düğme (KeyCode=$code)")
                }
                true
            }
            // Harici Bluetooth kalemlerde PAGE_UP / PAGE_DOWN fallback (klavye açık değilken)
            code == KeyEvent.KEYCODE_PAGE_DOWN && (dev == null || !dev.isVirtual) -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    emitDebounced(StylusGestureEvent.PRIMARY_CLICK, "Kalem Ana Tuşu (PAGE_DOWN)")
                }
                true
            }
            code == KeyEvent.KEYCODE_PAGE_UP && (dev == null || !dev.isVirtual) -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    emitDebounced(StylusGestureEvent.SECONDARY_CLICK, "Kalem Yan Tuşu (PAGE_UP)")
                }
                true
            }
            else -> false
        }
    }

    private fun isStylusMotionEvent(ev: MotionEvent): Boolean {
        val count = ev.pointerCount
        for (i in 0 until count) {
            val tt = ev.getToolType(i)
            if (tt == MotionEvent.TOOL_TYPE_STYLUS || tt == MotionEvent.TOOL_TYPE_ERASER) {
                return true
            }
        }
        return false
    }

    private fun emitDebounced(event: StylusGestureEvent, rawDetail: String) {
        val now = System.currentTimeMillis()
        if (now - lastEmitMs >= DEBOUNCE_MS) {
            lastEmitMs = now
            _lastDetectedSignal.value = "Algılandı: ${event.displayName} • ($rawDetail)"
            _gestureEvents.tryEmit(event)
        }
    }
}
