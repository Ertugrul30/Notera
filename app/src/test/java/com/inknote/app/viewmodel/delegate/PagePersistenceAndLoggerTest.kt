package com.inknote.app.viewmodel.delegate

import com.inknote.app.model.PageFormat
import com.inknote.app.util.NoteraLogger
import com.inknote.app.util.runCatchingLogged
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R2 & R5: PagePersistenceDelegate (thumbnail throttling, sayfa koordinatları) ve
 * NoteraLogger.runCatchingLogged (CancellationException koruması, güvenli hata yakalama) testleri.
 */
class PagePersistenceAndLoggerTest {

    @Test
    fun thumbnailThrottleRespectsIntervalForceAndClockReset() {
        val delegate = PagePersistenceDelegate(thumbnailThrottleMs = 15_000L)

        // İlk kaydetmede her zaman üretir
        assertTrue(delegate.shouldGenerateThumbnail(forceThumbnail = false, nowMs = 20_000L))
        // 15 sn dolmadan üretmez
        assertFalse(delegate.shouldGenerateThumbnail(forceThumbnail = false, nowMs = 30_000L))
        // forceThumbnail = true ise beklemeden üretir ve sayacı günceller
        assertTrue(delegate.shouldGenerateThumbnail(forceThumbnail = true, nowMs = 30_500L))
        assertFalse(delegate.shouldGenerateThumbnail(forceThumbnail = false, nowMs = 40_000L))
        // 15 sn dolduğunda tekrar üretir
        assertTrue(delegate.shouldGenerateThumbnail(forceThumbnail = false, nowMs = 45_500L))

        // Yeni nota geçildiğinde sayaç sıfırlanınca anında üretir
        delegate.resetThumbnailClock()
        assertTrue(delegate.shouldGenerateThumbnail(forceThumbnail = false, nowMs = 46_000L))
    }

    @Test
    fun pageTopYAndClampPageIndexHandleBoundedAndInfiniteFormats() {
        val delegate = PagePersistenceDelegate()

        assertEquals(0f, delegate.pageTopY(3, PageFormat.INFINITE), 0.01f)
        assertEquals(0f, delegate.pageTopY(-2, PageFormat.A4_PORTRAIT), 0.01f)
        val expectedPage2Top = 2 * (PageFormat.A4_PORTRAIT.pageHeight + PageFormat.PAGE_GAP)
        assertEquals(expectedPage2Top, delegate.pageTopY(2, PageFormat.A4_PORTRAIT), 0.01f)

        assertEquals(0, delegate.clampPageIndex(-5, pageCount = 4))
        assertEquals(3, delegate.clampPageIndex(99, pageCount = 4))
        assertEquals(0, delegate.clampPageIndex(2, pageCount = 0))
    }

    @Test
    fun runCatchingLoggedReturnsSuccessAndCapturesNonFatalExceptionsSafelyOnJvm() {
        val ok = runCatchingLogged("TestTag", "başarılı işlem") { 42 }
        assertTrue(ok.isSuccess)
        assertEquals(42, ok.getOrNull())

        val failed = runCatchingLogged<Int>("TestTag", "hatalı işlem") {
            throw IllegalStateException("beklenen hata")
        }
        assertTrue(failed.isFailure)
        assertTrue(failed.exceptionOrNull() is IllegalStateException)

        // Doğrudan log çağrıları da JVM ortamında android.util.Log stub'ı nedeniyle crash etmemeli
        NoteraLogger.w("TestTag", "uyarı")
        NoteraLogger.e("TestTag", "hata", RuntimeException("boom"))
    }

    @Test(expected = CancellationException::class)
    fun runCatchingLoggedRethrowsCancellationException() {
        runCatchingLogged("TestTag", "iptal edilen coroutine") {
            throw CancellationException("iptal")
        }
    }
}
