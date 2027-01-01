package com.inknote.app.util

import android.util.Log
import kotlinx.coroutines.CancellationException

/**
 * Merkezi güvenli hata ve uyarı kayıt yardımcısı.
 * Veri, dosya, serileştirme, dışa aktarma ve OCR yollarındaki hataları kullanıcıya
 * crash üretmeden Logcat'e görünür kılar (JVM birim test ortamında da güvenle çalışır).
 */
object NoteraLogger {

    private const val PREFIX = "Notera/"

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        try {
            if (throwable != null) {
                Log.w("$PREFIX$tag", message, throwable)
            } else {
                Log.w("$PREFIX$tag", message)
            }
        } catch (_: Throwable) {
            // JVM birim testlerinde android.util.Log stub'ı fırlattığında sessizce geç.
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        try {
            if (throwable != null) {
                Log.e("$PREFIX$tag", message, throwable)
            } else {
                Log.e("$PREFIX$tag", message)
            }
        } catch (_: Throwable) {
            // JVM birim testlerinde android.util.Log stub'ı fırlattığında sessizce geç.
        }
    }

    inline fun <T> runCatchingLogged(
        tag: String,
        action: String,
        block: () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            w(tag, "$action başarısız: ${t.message ?: t.javaClass.simpleName}", t)
            Result.failure(t)
        }
    }
}

inline fun <T> runCatchingLogged(
    tag: String,
    action: String,
    block: () -> T
): Result<T> = NoteraLogger.runCatchingLogged(tag, action, block)
