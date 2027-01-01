package com.inknote.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.StickerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * PDF / PNG dışa aktarma, tuval önbellekleme ve küçük önizleme (thumbnail) üretimi için
 * gömülü 3D Fluent çıkartmaları, programatik vektörel çıkartmaları (Yapışkan Notlar,
 * Eğitim rozetleri, Hava Durumu) ve kullanıcı özel PNG çıkartmalarını çizer.
 */
object StickerVectorRenderer {

    private const val VECTOR_CACHE_DIR = "builtin_vector_stickers"
    private const val VECTOR_CACHE_VERSION = "v1"
    private const val RENDER_EXPORT_PX = 512

    private val previewCache = LruCache<StickerType, ImageBitmap>(32)

    fun drawNoteStickerOnPdf(
        context: Context,
        canvas: AndroidCanvas,
        sticker: NoteSticker,
        layerOpacity: Float = 1f
    ) {
        val alphaInt = (layerOpacity.coerceIn(0f, 1f) * 255).toInt()
        if (alphaInt <= 0) return

        val dst = RectF(
            -sticker.width * 0.5f,
            -sticker.height * 0.5f,
            sticker.width * 0.5f,
            sticker.height * 0.5f
        )

        if (sticker.customImagePath.isNullOrBlank() && sticker.type.isVector) {
            canvas.save()
            canvas.translate(sticker.centerX, sticker.centerY)
            if (sticker.rotationDegrees != 0f) {
                canvas.rotate(sticker.rotationDegrees)
            }
            drawVectorSticker(canvas, sticker.type, dst, alphaInt)
            canvas.restore()
            return
        }

        val bmp = if (!sticker.customImagePath.isNullOrBlank()) {
            val f = File(sticker.customImagePath)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
        } else {
            StickerAssetCache.loadBitmap(context, sticker.type.assetFile)
        } ?: return

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }
        canvas.save()
        canvas.translate(sticker.centerX, sticker.centerY)
        if (sticker.rotationDegrees != 0f) {
            canvas.rotate(sticker.rotationDegrees)
        }
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }

    /**
     * Alt paneldeki (StickerBottomSheet) 120 FPS önizlemeler için bellek önbellekli ImageBitmap üretir.
     */
    fun renderVectorPreview(type: StickerType, sizePx: Int = 224): ImageBitmap {
        previewCache.get(type)?.let { return it }
        val bmp = renderVectorBitmap(type, sizePx)
        return bmp.asImageBitmap().also { img ->
            previewCache.put(type, img)
        }
    }

    /**
     * Tuvalde mevcut `StickerOverlay` ve dışa aktarım boru hattıyla %100 uyumlu çalışması için
     * vektörel çıkartmayı yüksek çözünürlüklü (512×512) şeffaf PNG olarak bir kez önbelleğe yazar.
     */
    suspend fun ensureVectorStickerFile(context: Context, type: StickerType): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.applicationContext.filesDir, VECTOR_CACHE_DIR).apply { mkdirs() }
            val outFile = File(dir, "${VECTOR_CACHE_VERSION}_${type.name.lowercase()}.png")
            if (outFile.exists() && outFile.length() > 0L) {
                return@withContext outFile
            }
            val bmp = renderVectorBitmap(type, RENDER_EXPORT_PX)
            try {
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } finally {
                bmp.recycle()
            }
            outFile
        }

    fun renderVectorBitmap(type: StickerType, sizePx: Int = RENDER_EXPORT_PX): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        drawVectorSticker(
            canvas = canvas,
            type = type,
            bounds = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            alpha = 255
        )
        return bmp
    }

    /**
     * Tüm programatik vektörel çıkartmaları (Yapışkan Notlar, Eğitim rozetleri, Hava Durumu)
     * verilen `bounds` içine orantılı ve keskin biçimde çizer.
     */
    fun drawVectorSticker(
        canvas: AndroidCanvas,
        type: StickerType,
        bounds: RectF,
        alpha: Int = 255
    ) {
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 1f || h <= 1f) return

        val layerSave = if (alpha < 255) {
            canvas.saveLayerAlpha(bounds, alpha)
        } else {
            canvas.save()
        }
        canvas.translate(bounds.left, bounds.top)

        when (type) {
            // --- Yapışkan Notlar ---
            StickerType.STICKY_YELLOW_FOLD -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFFFF59D.toInt(),
                bottomColor = 0xFFFFEB3B.toInt(),
                foldColor = 0xFFFBC02D.toInt(),
                hasFold = true
            )
            StickerType.STICKY_PINK_TAPE -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFFCE4EC.toInt(),
                bottomColor = 0xFFF8BBD0.toInt(),
                foldColor = 0xFFF48FB1.toInt(),
                hasTopTape = true,
                tapeColor = 0xB8FFFFFF.toInt()
            )
            StickerType.STICKY_MINT_PIN -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFE0F2F1.toInt(),
                bottomColor = 0xFFB2DFDB.toInt(),
                foldColor = 0xFF80CBC4.toInt(),
                hasPin = true,
                pinColor = 0xFFE53935.toInt()
            )
            StickerType.STICKY_BLUE_LINED -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFE3F2FD.toInt(),
                bottomColor = 0xFFBBDEFB.toInt(),
                foldColor = 0xFF90CAF9.toInt(),
                hasTopTape = true,
                tapeColor = 0xB8E1F5FE.toInt(),
                hasLines = true
            )
            StickerType.STICKY_LAVENDER_CHECK -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFF3E5F5.toInt(),
                bottomColor = 0xFFE1BEE7.toInt(),
                foldColor = 0xFFCE93D8.toInt(),
                hasFold = true,
                hasChecklist = true
            )
            StickerType.STICKY_PEACH_TAPE -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFFFEBE3.toInt(),
                bottomColor = 0xFFFFCCBC.toInt(),
                foldColor = 0xFFFFAB91.toInt(),
                hasCornerTapes = true
            )
            StickerType.STICKY_CREAM_GRID -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFFFFDE7.toInt(),
                bottomColor = 0xFFFFF3C4.toInt(),
                foldColor = 0xFFFFE082.toInt(),
                hasPin = true,
                pinColor = 0xFF1E88E5.toInt(),
                hasGrid = true
            )
            StickerType.STICKY_CORAL_FLAG -> drawBookmarkFlagSticky(
                canvas, w, h,
                topColor = 0xFFFF8A80.toInt(),
                bottomColor = 0xFFFF5252.toInt()
            )
            StickerType.STICKY_TEAL_STRIP -> drawHorizontalStripSticky(
                canvas, w, h,
                topColor = 0xFFB2DFDB.toInt(),
                bottomColor = 0xFF80CBC4.toInt()
            )
            StickerType.STICKY_LEMON_STAR -> drawStickyPostIt(
                canvas, w, h,
                topColor = 0xFFFFF9C4.toInt(),
                bottomColor = 0xFFFFF176.toInt(),
                foldColor = 0xFFFDD835.toInt(),
                hasFold = true,
                hasStarAccent = true
            )

            // --- Eğitim Vektör Rozetleri ---
            StickerType.EDU_FORMULA -> drawEduFormulaBadge(canvas, w, h)
            StickerType.EDU_CHECKLIST -> drawEduChecklistCard(canvas, w, h)
            StickerType.EDU_FLAG -> drawEduFlag(canvas, w, h)
            StickerType.EDU_IMPORTANT_BADGE -> drawEduRibbonStamp(
                canvas, w, h,
                label = "ÖNEMLİ",
                bgStart = 0xFFEC407A.toInt(),
                bgEnd = 0xFFC2185B.toInt(),
                accent = 0xFFFFD54F.toInt()
            )
            StickerType.EDU_EXAM_BADGE -> drawEduExamStamp(canvas, w, h)
            StickerType.EDU_TIP_BADGE -> drawEduTipPill(canvas, w, h)

            // --- Hava Durumu Vektör İkonları ---
            StickerType.WEATHER_CLOUDY -> drawWeatherCloudy(canvas, w, h)
            StickerType.WEATHER_PARTLY_SUNNY -> drawWeatherPartlySunny(canvas, w, h)
            StickerType.WEATHER_RAINY -> drawWeatherRainy(canvas, w, h)
            StickerType.WEATHER_SNOWY -> drawWeatherSnowy(canvas, w, h)

            else -> Unit
        }

        canvas.restoreToCount(layerSave)
    }

    // =========================================================================
    // Yapışkan Not Çizicileri
    // =========================================================================

    private fun drawStickyPostIt(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        topColor: Int,
        bottomColor: Int,
        foldColor: Int,
        hasFold: Boolean = false,
        hasTopTape: Boolean = false,
        tapeColor: Int = 0xB8FFFFFF.toInt(),
        hasCornerTapes: Boolean = false,
        hasPin: Boolean = false,
        pinColor: Int = 0xFFE53935.toInt(),
        hasLines: Boolean = false,
        hasChecklist: Boolean = false,
        hasGrid: Boolean = false,
        hasStarAccent: Boolean = false
    ) {
        val padX = w * 0.10f
        val padTop = if (hasPin || hasTopTape) h * 0.15f else h * 0.11f
        val padBottom = h * 0.10f
        val left = padX
        val top = padTop
        val right = w - padX
        val bottom = h - padBottom
        val corner = w * 0.035f
        val foldSize = (right - left) * 0.20f

        // 1. Yumuşak kağıt gölgesi
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x260F172A
            style = Paint.Style.FILL
        }
        val shadowPath = buildPaperPath(
            left + w * 0.015f,
            top + h * 0.025f,
            right + w * 0.015f,
            bottom + h * 0.025f,
            corner,
            if (hasFold) foldSize else 0f
        )
        canvas.drawPath(shadowPath, shadowPaint)

        // 2. Ana yapışkan kağıt gövdesi (hafif dikey gradyan)
        val paperPath = buildPaperPath(left, top, right, bottom, corner, if (hasFold) foldSize else 0f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, bottom,
                topColor, bottomColor,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(paperPath, fillPaint)

        // Üst kenarda hafif yapışkan şerit tonu
        val headerTint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x12000000
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.clipPath(paperPath)
        canvas.drawRect(left, top, right, top + (bottom - top) * 0.14f, headerTint)

        // İsteğe bağlı çizgili desen
        if (hasLines) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x331565C0
                strokeWidth = w * 0.007f
            }
            val startY = top + (bottom - top) * 0.28f
            val step = (bottom - top) * 0.145f
            for (i in 0 until 4) {
                val y = startY + i * step
                canvas.drawLine(left + w * 0.08f, y, right - w * 0.08f, y, linePaint)
            }
        }

        // İsteğe bağlı kareli desen
        if (hasGrid) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x268D6E63
                strokeWidth = w * 0.005f
            }
            val cell = (right - left) / 7f
            var x = left + cell
            while (x < right) {
                canvas.drawLine(x, top + (bottom - top) * 0.14f, x, bottom, gridPaint)
                x += cell
            }
            var y = top + (bottom - top) * 0.14f + cell
            while (y < bottom) {
                canvas.drawLine(left, y, right, y, gridPaint)
                y += cell
            }
        }

        // İsteğe bağlı kontrol listesi satırları
        if (hasChecklist) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x886A1B9A.toInt()
                style = Paint.Style.STROKE
                strokeWidth = w * 0.012f
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x556A1B9A
                strokeWidth = w * 0.010f
                strokeCap = Paint.Cap.ROUND
            }
            val boxSize = w * 0.07f
            val startY = top + (bottom - top) * 0.27f
            val step = (bottom - top) * 0.18f
            for (i in 0 until 3) {
                val cy = startY + i * step
                val bx = left + w * 0.09f
                val rect = RectF(bx, cy - boxSize * 0.5f, bx + boxSize, cy + boxSize * 0.5f)
                canvas.drawRoundRect(rect, boxSize * 0.22f, boxSize * 0.22f, boxPaint)
                canvas.drawLine(bx + boxSize * 1.45f, cy, right - w * 0.12f, cy, linePaint)
            }
        }

        // İsteğe bağlı köşe yıldız rozeti
        if (hasStarAccent) {
            drawStarShape(
                canvas = canvas,
                cx = right - w * 0.13f,
                cy = top + h * 0.13f,
                outerR = w * 0.075f,
                innerR = w * 0.034f,
                fillColor = 0xFFFFA000.toInt()
            )
        }
        canvas.restore()

        // İnce kağıt kenar çizgisi
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x22000000
            style = Paint.Style.STROKE
            strokeWidth = w * 0.006f
        }
        canvas.drawPath(paperPath, borderPaint)

        // 3. Kıvrılmış sağ-alt köşe katlama
        if (hasFold) {
            val foldShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x22000000
                style = Paint.Style.FILL
            }
            val foldPath = Path().apply {
                moveTo(right - foldSize, bottom)
                lineTo(right - foldSize, bottom - foldSize)
                lineTo(right, bottom - foldSize)
                close()
            }
            val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = foldColor
                style = Paint.Style.FILL
            }
            canvas.drawPath(foldPath, foldPaint)
            // Katlama gölgesi
            val creasePath = Path().apply {
                moveTo(right - foldSize, bottom)
                lineTo(right - foldSize * 1.15f, bottom - foldSize * 0.18f)
                lineTo(right - foldSize, bottom - foldSize)
                close()
            }
            canvas.drawPath(creasePath, foldShadow)
        }

        // 4. Üst şeffaf washi bant
        if (hasTopTape) {
            drawWashiTape(
                canvas = canvas,
                cx = (left + right) * 0.5f,
                cy = top,
                tapeW = (right - left) * 0.42f,
                tapeH = h * 0.11f,
                angleDeg = -2.5f,
                color = tapeColor
            )
        }

        // 5. İki üst köşede çapraz bantlar
        if (hasCornerTapes) {
            drawWashiTape(
                canvas = canvas,
                cx = left + w * 0.06f,
                cy = top + h * 0.05f,
                tapeW = w * 0.24f,
                tapeH = h * 0.075f,
                angleDeg = -36f,
                color = 0xC4FFE0B2.toInt()
            )
            drawWashiTape(
                canvas = canvas,
                cx = right - w * 0.06f,
                cy = top + h * 0.05f,
                tapeW = w * 0.24f,
                tapeH = h * 0.075f,
                angleDeg = 36f,
                color = 0xC4FFE0B2.toInt()
            )
        }

        // 6. 3D Raptiye
        if (hasPin) {
            drawPushPin(
                canvas = canvas,
                cx = (left + right) * 0.5f,
                cy = top + h * 0.03f,
                radius = w * 0.075f,
                pinColor = pinColor
            )
        }
    }

    private fun buildPaperPath(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        corner: Float,
        foldSize: Float
    ): Path {
        val path = Path()
        path.moveTo(left + corner, top)
        path.lineTo(right - corner, top)
        path.quadTo(right, top, right, top + corner)
        if (foldSize > 0f) {
            path.lineTo(right, bottom - foldSize)
            path.lineTo(right - foldSize, bottom)
        } else {
            path.lineTo(right, bottom - corner)
            path.quadTo(right, bottom, right - corner, bottom)
        }
        path.lineTo(left + corner, bottom)
        path.quadTo(left, bottom, left, bottom - corner)
        path.lineTo(left, top + corner)
        path.quadTo(left, top, left + corner, top)
        path.close()
        return path
    }

    private fun drawWashiTape(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        tapeW: Float,
        tapeH: Float,
        angleDeg: Float,
        color: Int
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)
        val rect = RectF(-tapeW * 0.5f, -tapeH * 0.5f, tapeW * 0.5f, tapeH * 0.5f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, tapeH * 0.14f, tapeH * 0.14f, paint)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0x28000000
            style = Paint.Style.STROKE
            strokeWidth = tapeH * 0.05f
        }
        canvas.drawRoundRect(rect, tapeH * 0.14f, tapeH * 0.14f, border)
        canvas.restore()
    }

    private fun drawPushPin(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        radius: Float,
        pinColor: Int
    ) {
        // Raptiye gölgesi
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3A000000
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx + radius * 0.22f, cy + radius * 0.35f, radius * 0.92f, shadow)

        // Raptiye tabanı
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pinColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius, base)

        // Koyu kenar halkası
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33000000
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.16f
        }
        canvas.drawCircle(cx, cy, radius * 0.92f, rim)

        // Parlak specular yansıma
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88FFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.30f, highlight)
    }

    private fun drawBookmarkFlagSticky(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        topColor: Int,
        bottomColor: Int
    ) {
        val left = w * 0.12f
        val right = w * 0.88f
        val top = h * 0.24f
        val bottom = h * 0.76f
        val notchX = right - w * 0.15f
        val midY = (top + bottom) * 0.5f

        val buildFlag = { dx: Float, dy: Float ->
            Path().apply {
                moveTo(left + dx, top + dy)
                lineTo(right + dx, top + dy)
                lineTo(notchX + dx, midY + dy)
                lineTo(right + dx, bottom + dy)
                lineTo(left + dx, bottom + dy)
                close()
            }
        }

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x260F172A }
        canvas.drawPath(buildFlag(w * 0.015f, h * 0.025f), shadowPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(left, top, right, bottom, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(buildFlag(0f, 0f), fillPaint)

        // Sol dikey vurgu şeridi
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF }
        canvas.drawRect(left, top, left + w * 0.09f, bottom, accentPaint)
    }

    private fun drawHorizontalStripSticky(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        topColor: Int,
        bottomColor: Int
    ) {
        val left = w * 0.08f
        val right = w * 0.92f
        val top = h * 0.28f
        val bottom = h * 0.72f
        val r = h * 0.06f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x240F172A }
        canvas.drawRoundRect(
            RectF(left + w * 0.012f, top + h * 0.024f, right + w * 0.012f, bottom + h * 0.024f),
            r, r, shadowPaint
        )

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(left, top, left, bottom, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(left, top, right, bottom), r, r, fillPaint)

        // Sol ve sağ bant şeritleri
        drawWashiTape(canvas, left + w * 0.02f, (top + bottom) * 0.5f, w * 0.11f, (bottom - top) * 0.72f, -4f, 0xB8FFFFFF.toInt())
        drawWashiTape(canvas, right - w * 0.02f, (top + bottom) * 0.5f, w * 0.11f, (bottom - top) * 0.72f, 4f, 0xB8FFFFFF.toInt())
    }

    // =========================================================================
    // Eğitim Vektör Rozetleri
    // =========================================================================

    private fun drawEduFormulaBadge(canvas: AndroidCanvas, w: Float, h: Float) {
        val rect = RectF(w * 0.10f, h * 0.16f, w * 0.90f, h * 0.84f)
        val r = w * 0.14f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x280F172A }
        canvas.drawRoundRect(RectF(rect.left + w * 0.015f, rect.top + h * 0.025f, rect.right + w * 0.015f, rect.bottom + h * 0.025f), r, r, shadow)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, 0xFF3F51B5.toInt(), 0xFF1A237E.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, r, r, bg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = w * 0.018f
        }
        canvas.drawRoundRect(
            RectF(rect.left + w * 0.04f, rect.top + h * 0.04f, rect.right - w * 0.04f, rect.bottom - h * 0.04f),
            r * 0.72f, r * 0.72f, border
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = w * 0.30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        }
        val fm = textPaint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) * 0.5f - h * 0.03f
        canvas.drawText("f(x)", rect.centerX(), baseline, textPaint)

        // Alt vurgu çizgisi
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFCA28.toInt()
            strokeWidth = w * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(rect.left + w * 0.18f, rect.bottom - h * 0.13f, rect.right - w * 0.18f, rect.bottom - h * 0.13f, accent)
    }

    private fun drawEduChecklistCard(canvas: AndroidCanvas, w: Float, h: Float) {
        val rect = RectF(w * 0.14f, h * 0.10f, w * 0.86f, h * 0.90f)
        val r = w * 0.09f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x260F172A }
        canvas.drawRoundRect(RectF(rect.left + w * 0.015f, rect.top + h * 0.024f, rect.right + w * 0.015f, rect.bottom + h * 0.024f), r, r, shadow)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAFAFA.toInt() }
        canvas.drawRoundRect(rect, r, r, cardPaint)

        // Üst yeşil-turkuaz başlık şeridi
        val headerRect = RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.22f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00897B.toInt() }
        canvas.save()
        val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawRect(headerRect, headerPaint)
        canvas.restore()

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x220F172A
            style = Paint.Style.STROKE
            strokeWidth = w * 0.012f
        }
        canvas.drawRoundRect(rect, r, r, border)

        // 3 görev satırı + yeşil tikler
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2E7D32.toInt()
            style = Paint.Style.STROKE
            strokeWidth = w * 0.028f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF90A4AE.toInt()
            strokeWidth = w * 0.026f
            strokeCap = Paint.Cap.ROUND
        }
        val startY = rect.top + rect.height() * 0.38f
        val stepY = rect.height() * 0.20f
        for (i in 0 until 3) {
            val y = startY + i * stepY
            val cx = rect.left + w * 0.13f
            val p = Path().apply {
                moveTo(cx - w * 0.045f, y)
                lineTo(cx - w * 0.012f, y + h * 0.035f)
                lineTo(cx + w * 0.055f, y - h * 0.04f)
            }
            canvas.drawPath(p, checkPaint)
            canvas.drawLine(cx + w * 0.11f, y, rect.right - w * 0.09f, y, linePaint)
        }
    }

    private fun drawEduFlag(canvas: AndroidCanvas, w: Float, h: Float) {
        val poleX = w * 0.24f
        val topY = h * 0.14f
        val bottomY = h * 0.88f

        // Bayrak gövdesi
        val flagPath = Path().apply {
            moveTo(poleX, topY + h * 0.02f)
            lineTo(w * 0.84f, topY + h * 0.10f)
            lineTo(w * 0.72f, topY + h * 0.28f)
            lineTo(w * 0.84f, topY + h * 0.46f)
            lineTo(poleX, topY + h * 0.48f)
            close()
        }
        val flagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(poleX, topY, w * 0.84f, topY + h * 0.48f, 0xFFFF5252.toInt(), 0xFFD32F2F.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawPath(flagPath, flagPaint)

        // Direk
        val polePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF455A64.toInt()
            strokeWidth = w * 0.055f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(poleX, topY, poleX, bottomY, polePaint)

        // Altın tepe topu
        val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFCA28.toInt() }
        canvas.drawCircle(poleX, topY, w * 0.055f, knob)
    }

    private fun drawEduRibbonStamp(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        label: String,
        bgStart: Int,
        bgEnd: Int,
        accent: Int
    ) {
        val rect = RectF(w * 0.07f, h * 0.25f, w * 0.93f, h * 0.75f)
        val r = h * 0.14f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x260F172A }
        canvas.drawRoundRect(RectF(rect.left + w * 0.015f, rect.top + h * 0.025f, rect.right + w * 0.015f, rect.bottom + h * 0.025f), r, r, shadow)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgStart, bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, r, r, bg)

        val dashBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.STROKE
            strokeWidth = w * 0.016f
            pathEffect = DashPathEffect(floatArrayOf(w * 0.035f, w * 0.022f), 0f)
        }
        canvas.drawRoundRect(
            RectF(rect.left + w * 0.035f, rect.top + h * 0.045f, rect.right - w * 0.035f, rect.bottom - h * 0.045f),
            r * 0.75f, r * 0.75f, dashBorder
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = w * 0.175f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val fm = textPaint.fontMetrics
        canvas.drawText(label, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) * 0.5f, textPaint)
    }

    private fun drawEduExamStamp(canvas: AndroidCanvas, w: Float, h: Float) {
        canvas.save()
        canvas.rotate(-8f, w * 0.5f, h * 0.5f)
        val rect = RectF(w * 0.10f, h * 0.27f, w * 0.90f, h * 0.73f)
        val r = w * 0.07f

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1CC62828 }
        canvas.drawRoundRect(rect, r, r, fill)

        val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFC62828.toInt()
            style = Paint.Style.STROKE
            strokeWidth = w * 0.032f
        }
        canvas.drawRoundRect(rect, r, r, outer)

        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFC62828.toInt()
            style = Paint.Style.STROKE
            strokeWidth = w * 0.012f
        }
        canvas.drawRoundRect(
            RectF(rect.left + w * 0.04f, rect.top + h * 0.04f, rect.right - w * 0.04f, rect.bottom - h * 0.04f),
            r * 0.55f, r * 0.55f, inner
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFC62828.toInt()
            textSize = w * 0.195f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val fm = textPaint.fontMetrics
        canvas.drawText("SINAV!", rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) * 0.5f, textPaint)
        canvas.restore()
    }

    private fun drawEduTipPill(canvas: AndroidCanvas, w: Float, h: Float) {
        val rect = RectF(w * 0.08f, h * 0.26f, w * 0.92f, h * 0.74f)
        val r = rect.height() * 0.5f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x240F172A }
        canvas.drawRoundRect(RectF(rect.left + w * 0.015f, rect.top + h * 0.025f, rect.right + w * 0.015f, rect.bottom + h * 0.025f), r, r, shadow)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, 0xFFFFB300.toInt(), 0xFFFB8C00.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, r, r, bg)

        // Sol tarafta beyaz yıldız/parıltı
        drawStarShape(
            canvas = canvas,
            cx = rect.left + rect.height() * 0.46f,
            cy = rect.centerY(),
            outerR = rect.height() * 0.27f,
            innerR = rect.height() * 0.12f,
            fillColor = AndroidColor.WHITE
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = w * 0.18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val fm = textPaint.fontMetrics
        canvas.drawText("İPUCU", rect.centerX() + w * 0.08f, rect.centerY() - (fm.ascent + fm.descent) * 0.5f, textPaint)
    }

    // =========================================================================
    // Hava Durumu Vektör İkonları
    // =========================================================================

    private fun drawCloudShape(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        scale: Float,
        topColor: Int,
        bottomColor: Int
    ) {
        val path = Path().apply {
            val left = cx - scale * 0.42f
            val right = cx + scale * 0.42f
            val bottom = cy + scale * 0.22f
            val baseR = scale * 0.18f
            addCircle(left + baseR, bottom - baseR, baseR, Path.Direction.CW)
            addCircle(cx - scale * 0.10f, cy - scale * 0.04f, scale * 0.23f, Path.Direction.CW)
            addCircle(cx + scale * 0.16f, cy + scale * 0.01f, scale * 0.19f, Path.Direction.CW)
            addCircle(right - baseR * 0.85f, bottom - baseR * 0.9f, baseR * 0.9f, Path.Direction.CW)
            addRect(left + baseR, bottom - baseR * 1.4f, right - baseR * 0.85f, bottom, Path.Direction.CW)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - scale * 0.3f, cx, cy + scale * 0.25f, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawWeatherCloudy(canvas: AndroidCanvas, w: Float, h: Float) {
        // Arka bulut
        drawCloudShape(canvas, w * 0.58f, h * 0.44f, w * 0.66f, 0xFFE3F2FD.toInt(), 0xFF90CAF9.toInt())
        // Ön bulut
        drawCloudShape(canvas, w * 0.46f, h * 0.58f, w * 0.78f, 0xFFFFFFFF.toInt(), 0xFFBBDEFB.toInt())
    }

    private fun drawWeatherPartlySunny(canvas: AndroidCanvas, w: Float, h: Float) {
        val sunCx = w * 0.62f
        val sunCy = h * 0.36f
        val sunR = w * 0.17f

        // Güneş ışınları
        val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFB300.toInt()
            strokeWidth = w * 0.032f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            val x1 = sunCx + (cos(angle) * sunR * 1.28f).toFloat()
            val y1 = sunCy + (sin(angle) * sunR * 1.28f).toFloat()
            val x2 = sunCx + (cos(angle) * sunR * 1.68f).toFloat()
            val y2 = sunCy + (sin(angle) * sunR * 1.68f).toFloat()
            canvas.drawLine(x1, y1, x2, y2, rayPaint)
        }
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(sunCx, sunCy - sunR, sunCx, sunCy + sunR, 0xFFFFEE58.toInt(), 0xFFFFA000.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(sunCx, sunCy, sunR, sunPaint)

        // Ön bulut
        drawCloudShape(canvas, w * 0.46f, h * 0.60f, w * 0.78f, 0xFFFFFFFF.toInt(), 0xFFCFD8DC.toInt())
    }

    private fun drawWeatherRainy(canvas: AndroidCanvas, w: Float, h: Float) {
        drawCloudShape(canvas, w * 0.50f, h * 0.42f, w * 0.78f, 0xFFECEFF1.toInt(), 0xFF90A4AE.toInt())

        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF29B6F6.toInt()
            strokeWidth = w * 0.052f
            strokeCap = Paint.Cap.ROUND
        }
        val xs = floatArrayOf(w * 0.32f, w * 0.50f, w * 0.68f)
        val ys = floatArrayOf(h * 0.66f, h * 0.70f, h * 0.66f)
        for (i in xs.indices) {
            canvas.drawLine(xs[i], ys[i], xs[i] - w * 0.05f, ys[i] + h * 0.16f, dropPaint)
        }
    }

    private fun drawWeatherSnowy(canvas: AndroidCanvas, w: Float, h: Float) {
        drawCloudShape(canvas, w * 0.50f, h * 0.40f, w * 0.78f, 0xFFF5F9FF.toInt(), 0xFFB3E5FC.toInt())

        val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4FC3F7.toInt()
            strokeWidth = w * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        val centers = arrayOf(
            Pair(w * 0.30f, h * 0.74f),
            Pair(w * 0.50f, h * 0.80f),
            Pair(w * 0.70f, h * 0.74f)
        )
        val r = w * 0.068f
        for ((fx, fy) in centers) {
            for (k in 0 until 3) {
                val a = k * (PI / 3.0)
                val dx = (cos(a) * r).toFloat()
                val dy = (sin(a) * r).toFloat()
                canvas.drawLine(fx - dx, fy - dy, fx + dx, fy + dy, flakePaint)
            }
        }
    }

    private fun drawStarShape(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        fillColor: Int
    ) {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = -PI / 2.0 + i * (PI / 5.0)
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, paint)
    }
}
