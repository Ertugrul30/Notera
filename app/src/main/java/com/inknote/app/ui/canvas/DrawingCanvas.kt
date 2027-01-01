package com.inknote.app.ui.canvas

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.inknote.app.audio.AudioSyncState
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.CanvasTransformState
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.DrawingTool
import com.inknote.app.model.LaserMode
import com.inknote.app.model.NoteShape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PageScrollDirection
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenSettings
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeSettings
import com.inknote.app.model.StrokePoint
import com.inknote.app.tools.ShapeRecognizer
import com.inknote.app.ui.components.VirtualRulerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Temizlenmiş ve optimize edilmiş çizim tuvali:
 * - **Aktif Kalem (`PointerType.Stylus`):** Çizim, yazım, silme ve kement seçimi yapar.
 * - **Parmak (`PointerType.Touch`):** Varsayılan olarak (`allowFingerDrawing = false`)
 *   tek parmakla sayfayı kaydırır (Pan), iki parmakla yakınlaştırıp uzaklaştırır (Pinch-to-Zoom).
 * - **Fosforlu Kalem:** Açık kağıtta `BlendMode.Multiply` + alt katman kuralıyla yazıları
 *   kapatmadan vurgular; "Düz Çizgi Modu" açıkken cetvel gibi dümdüz çizer.
 * - **Akıllı Şekil Düzeltme:** 500ms basılı tutmada geometrik şekle dönüştürür.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingCanvas(
    content: CanvasContentState,
    toolConfig: CanvasToolConfig,
    paperConfig: CanvasPaperConfig,
    interactions: CanvasInteractions,
    transformFlow: kotlinx.coroutines.flow.StateFlow<CanvasTransformState>,
    modifier: Modifier = Modifier
) {
    // @Immutable holder alanlarını yerel sabitlere aç (sıfır ekstra recomposition)
    val strokes = content.strokes
    val shapes = content.shapes
    val tapes = content.tapes
    val layers = content.layers
    val activeLayerId = content.activeLayerId
    val canDrawOnActiveLayer = content.canDrawOnActiveLayer
    val backgroundImages = content.backgroundImages
    val lockedImages = content.lockedImages
    val pageFormat = content.pageFormat
    val pageCount = content.pageCount
    val pageOverrides = content.pageOverrides
    val audioState = content.audioState
    val isAudioListenMode = content.isAudioListenMode
    val lassoSelection = content.lassoSelection
    val liveLassoTransform = content.liveLassoTransform
    val rulerState = content.rulerState
    val isReadingMode = content.isReadingMode
    val pageScrollDirection = content.pageScrollDirection
    val currentPageIndex = content.currentPageIndex

    val activeTool = toolConfig.activeTool
    val penType = toolConfig.penType
    val penSettings = toolConfig.penSettings
    val shapeSettings = toolConfig.shapeSettings
    val activeTapeColor = toolConfig.activeTapeColor
    val activeTapeThicknessPx = toolConfig.activeTapeThicknessPx
    val eraserSizePx = toolConfig.eraserSizePx
    val eraserPressureSensitive = toolConfig.eraserPressureSensitive
    val eraserMode = toolConfig.eraserMode
    val lassoMode = toolConfig.lassoMode
    val lassoShapeMode = toolConfig.lassoShapeMode
    val allowFingerDrawing = toolConfig.allowFingerDrawing
    val stylusPressureEnabled = toolConfig.stylusPressureEnabled
    val stylusPressureCurve = toolConfig.stylusPressureCurve
    val stylusPressureStrength = toolConfig.stylusPressureStrength
    val stylusHoverCursorEnabled = toolConfig.stylusHoverCursorEnabled
    val scribbleToEraseEnabled = toolConfig.scribbleToEraseEnabled
    val isAutoConvertEnabled = toolConfig.isAutoConvertEnabled

    val paperStyle = paperConfig.paperStyle
    val paperTheme = paperConfig.paperTheme
    val isAppDarkTheme = paperConfig.isAppDarkTheme
    val paperSpacing = paperConfig.paperSpacing
    val customLineSpacingDp = paperConfig.customLineSpacingDp
    val showMarginLine = paperConfig.showMarginLine

    val onTransformGesture = interactions.onTransformGesture
    val onStrokeStarted = interactions.onStrokeStarted
    val onStrokeCompleted = interactions.onStrokeCompleted
    val onScribbleErase = interactions.onScribbleErase
    val onShapeCompleted = interactions.onShapeCompleted
    val onSelectShapeAt = interactions.onSelectShapeAt
    val onTapeCompleted = interactions.onTapeCompleted
    val onToggleTapeAt = interactions.onToggleTapeAt
    val onRevealLockedImage = interactions.onRevealLockedImage
    val onEraseSegment = interactions.onEraseSegment
    val onEraseFinished = interactions.onEraseFinished
    val onEraseByLasso = interactions.onEraseByLasso
    val onLassoPolygonCompleted = interactions.onLassoPolygonCompleted
    val onAudioTap = interactions.onAudioTap
    val onToggleEraserShortcut = interactions.onToggleEraserShortcut
    val onHorizontalSwipeProgress = interactions.onHorizontalSwipeProgress
    val onHorizontalSwipeEnd = interactions.onHorizontalSwipeEnd

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val graphicsContext = LocalGraphicsContext.current
    val transformState = transformFlow.collectAsStateWithLifecycle()

    // Sayfa bazlı donanım GPU doku önbelleği (RenderNode / GraphicsLayer — LRU max 3 sayfa)
    val pageGpuCache = remember { LinkedHashMap<Int, CachedPageGpuLayer>(6, 0.75f, true) }
    DisposableEffect(graphicsContext) {
        onDispose {
            pageGpuCache.values.forEach { graphicsContext.releaseGraphicsLayer(it.layer) }
            pageGpuCache.clear()
        }
    }
    var isNavigatingCanvas by remember { mutableStateOf(false) }
    var hoverScreenPos by remember { mutableStateOf<Offset?>(null) }
    var hoverIsEraserEnd by remember { mutableStateOf(false) }

    val currentRulerState by rememberUpdatedState(rulerState)
    val currentScrollDir by rememberUpdatedState(pageScrollDirection)
    val currentPageIdxState by rememberUpdatedState(currentPageIndex)
    val currentPageCountState by rememberUpdatedState(pageCount)
    val currentPageFormatState by rememberUpdatedState(pageFormat)
    val currentOnHorizontalProgress by rememberUpdatedState(onHorizontalSwipeProgress)
    val currentOnHorizontalEnd by rememberUpdatedState(onHorizontalSwipeEnd)

    val currentTool by rememberUpdatedState(activeTool)
    val currentEraserMode by rememberUpdatedState(eraserMode)
    val currentLassoShapeMode by rememberUpdatedState(lassoShapeMode ?: lassoMode.toShapeMode())
    val currentPenType by rememberUpdatedState(penType)
    val currentPenSettings by rememberUpdatedState(penSettings)
    val currentShapeSettings by rememberUpdatedState(shapeSettings)
    val currentTapeColor by rememberUpdatedState(activeTapeColor)
    val currentTapeThickness by rememberUpdatedState(activeTapeThicknessPx)
    val currentOnTapeCompleted by rememberUpdatedState(onTapeCompleted)
    val currentOnToggleTapeAt by rememberUpdatedState(onToggleTapeAt)
    val currentOnRevealLockedImage by rememberUpdatedState(onRevealLockedImage)
    val currentLockedImages by rememberUpdatedState(lockedImages)
    val currentAllowFinger by rememberUpdatedState(allowFingerDrawing)
    val currentReadingMode by rememberUpdatedState(isReadingMode)
    val currentTransformFlow by rememberUpdatedState(transformFlow)
    val currentActiveLayerId by rememberUpdatedState(activeLayerId)
    val currentCanDraw by rememberUpdatedState(canDrawOnActiveLayer)
    val currentListenMode by rememberUpdatedState(isAudioListenMode)
    val currentOnTransform by rememberUpdatedState(onTransformGesture)
    val currentOnStrokeStarted by rememberUpdatedState(onStrokeStarted)
    val currentOnStrokeCompleted by rememberUpdatedState(onStrokeCompleted)
    val currentScribbleToErase by rememberUpdatedState(scribbleToEraseEnabled)
    val currentAutoConvertEnabled by rememberUpdatedState(isAutoConvertEnabled)
    val currentOnScribbleErase by rememberUpdatedState(onScribbleErase)
    val currentOnShapeCompleted by rememberUpdatedState(onShapeCompleted)
    val currentOnSelectShapeAt by rememberUpdatedState(onSelectShapeAt)
    val currentOnEraseSegment by rememberUpdatedState(onEraseSegment)
    val currentOnEraseFinished by rememberUpdatedState(onEraseFinished)
    val currentOnEraseByLasso by rememberUpdatedState(onEraseByLasso)
    val currentOnLassoCompleted by rememberUpdatedState(onLassoPolygonCompleted)
    val currentOnAudioTap by rememberUpdatedState(onAudioTap)
    val currentOnToggleEraser by rememberUpdatedState(onToggleEraserShortcut)
    val currentPressureEnabled by rememberUpdatedState(stylusPressureEnabled)
    val currentPressureCurve by rememberUpdatedState(stylusPressureCurve)
    val currentPressureStrength by rememberUpdatedState(stylusPressureStrength)

    val visualCache = remember { mutableMapOf<String, CachedStrokeEntry>() }
    val cachedVisuals = remember(strokes) {
        val activeIds = strokes.mapTo(HashSet(strokes.size)) { it.id }
        visualCache.keys.retainAll(activeIds)
        strokes.associate { stroke ->
            val cached = visualCache[stroke.id]
            val entry = if (cached != null && cached.stroke === stroke) {
                cached
            } else {
                val built = PathBuilder.buildVisual(stroke)
                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY
                val pts = stroke.points
                for (i in pts.indices) {
                    val p = pts[i]
                    if (p.x < minX) minX = p.x
                    if (p.y < minY) minY = p.y
                    if (p.x > maxX) maxX = p.x
                    if (p.y > maxY) maxY = p.y
                }
                val wavePad = if (
                    stroke.penType == PenType.DASHED_LINE &&
                    (stroke.dashStyle == com.inknote.app.model.DashStyle.WAVY ||
                        stroke.dashStyle == com.inknote.app.model.DashStyle.ZIGZAG)
                ) {
                    (stroke.strokeWidth.coerceAtLeast(2f) * 1.6f * stroke.waveAmplitude.coerceIn(0.5f, 2.0f)).coerceAtLeast(6f)
                } else 0f
                val pad = stroke.strokeWidth * 2.2f + 12f + wavePad
                CachedStrokeEntry(
                    stroke = stroke,
                    visual = built,
                    minX = minX - pad,
                    minY = minY - pad,
                    maxX = maxX + pad,
                    maxY = maxY + pad
                ).also { visualCache[stroke.id] = it }
            }
            stroke.id to entry
        }
    }

    val orderedLayers = remember(layers) {
        layers.ifEmpty { listOf(CanvasLayer.defaultLayer()) }.sortedBy { it.orderIndex }
    }
    val resolvedPageOverrides = remember(pageOverrides) {
        pageOverrides.mapValues { (_, o) ->
            val st = PaperStyle.entries.firstOrNull { it.name == o.paperStyleName }
            val th = PaperTheme.entries.firstOrNull { it.name == o.paperThemeName }
            st to th
        }
    }

    // Sınırsız sayfalık PDF'ler için kayan pencereli (LRU max 10 sayfa) asenkron IO arka plan yükleyici:
    // 85+ veya 500+ sayfalık PDF'lerde OOM ve UI donmasını tamamen engeller.
    val bgBitmapLru = remember(backgroundImages) {
        LinkedHashMap<Int, ImageBitmap>(16, 0.75f, true)
    }
    var backgroundBitmaps by remember(backgroundImages) {
        mutableStateOf<Map<Int, ImageBitmap>>(emptyMap())
    }
    LaunchedEffect(backgroundImages, currentPageIndex) {
        if (backgroundImages.isEmpty()) {
            bgBitmapLru.clear()
            backgroundBitmaps = emptyMap()
            return@LaunchedEffect
        }
        val bgByPage = backgroundImages.associateBy { it.pageIndex }
        val minPage = (currentPageIndex - 3).coerceAtLeast(0)
        val maxPage = currentPageIndex + 4
        val neededPages = (minPage..maxPage).filter { it in bgByPage && it !in bgBitmapLru }
        if (neededPages.isNotEmpty()) {
            val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                neededPages.mapNotNull { pageIdx ->
                    val bg = bgByPage[pageIdx] ?: return@mapNotNull null
                    val file = File(bg.imagePath)
                    if (!file.exists()) return@mapNotNull null
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                        var sample = 1
                        while ((opts.outWidth / sample) > 2048 || (opts.outHeight / sample) > 2048) {
                            sample *= 2
                        }
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )?.asImageBitmap()
                    }.getOrNull()?.let { bmp -> pageIdx to bmp }
                }
            }
            for ((idx, bmp) in decoded) {
                bgBitmapLru[idx] = bmp
            }
            while (bgBitmapLru.size > 10) {
                val oldestKey = bgBitmapLru.keys.firstOrNull { it !in minPage..maxPage }
                    ?: bgBitmapLru.keys.firstOrNull()
                    ?: break
                bgBitmapLru.remove(oldestKey)
            }
            backgroundBitmaps = bgBitmapLru.toMap()
        } else if (backgroundBitmaps.isEmpty() && bgBitmapLru.isNotEmpty()) {
            backgroundBitmaps = bgBitmapLru.toMap()
        }
    }

    val lockedImageBitmaps: Map<String, ImageBitmap> by androidx.compose.runtime.produceState<Map<String, ImageBitmap>>(
        initialValue = emptyMap(),
        key1 = lockedImages
    ) {
        if (lockedImages.isEmpty()) {
            value = emptyMap()
            return@produceState
        }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            lockedImages.mapNotNull { img ->
                val file = File(img.filePath)
                if (file.exists()) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                        var sample = 1
                        while ((opts.outWidth / sample) > 1600 || (opts.outHeight / sample) > 1600) {
                            sample *= 2
                        }
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )?.asImageBitmap()
                    }.getOrNull()?.let { bmp -> img.id to bmp }
                } else null
            }.toMap()
        }
    }

    val strokesByLayer = remember(strokes) { strokes.groupBy { it.layerId } }

    // Sayfa GPU doku önbelleğinin içerik sürümü (senkron güncellenir; zoom/pan'de DEĞİŞMEZ!)
    val pageVersionCounter = remember { longArrayOf(0L) }
    val pageContentVersion = remember(
        strokes,
        shapes,
        tapes,
        layers,
        backgroundBitmaps,
        lockedImages,
        lockedImageBitmaps,
        pageFormat,
        paperStyle,
        paperTheme,
        customLineSpacingDp,
        showMarginLine,
        pageOverrides
    ) {
        ++pageVersionCounter[0]
    }

    val activePoints = remember { mutableListOf<StrokePoint>() }
    val livePointsScratch = remember { ArrayList<StrokePoint>(256) }
    var activeStrokeVersion by remember { mutableIntStateOf(0) }
    var activeStrokeId by remember { mutableStateOf("") }
    var activeStrokeSeed by remember { mutableIntStateOf(0) }
    var eraserCursorWorldPos by remember { mutableStateOf<Offset?>(null) }
    var eraserCursorPressure by remember { mutableStateOf(0.5f) }
    val activeLassoPoints = remember { mutableStateListOf<Offset>() }
    val activeEraserLassoPoints = remember { mutableStateListOf<Offset>() }
    var activeShapePreview by remember { mutableStateOf<NoteShape?>(null) }
    var activeTapePreview by remember { mutableStateOf<com.inknote.app.model.NoteTape?>(null) }

    // Lazer Kalem: Freenotes tarzı çoklu vuruş tutma + senkronize yumuşak sönümlenme (Fade-Out)
    val ephemeralLasers = remember { mutableStateListOf<EphemeralLaserTrail>() }
    var activeLaserDotWorld by remember { mutableStateOf<Offset?>(null) }
    var isLaserActivelyDrawing by remember { mutableStateOf(false) }
    var laserFrameNowMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(ephemeralLasers.size, activeLaserDotWorld != null, isLaserActivelyDrawing) {
        while (ephemeralLasers.isNotEmpty() || activeLaserDotWorld != null || isLaserActivelyDrawing) {
            withFrameMillis {
                val now = System.currentTimeMillis()
                laserFrameNowMs = now
                if (ephemeralLasers.isNotEmpty() && !isLaserActivelyDrawing) {
                    ephemeralLasers.removeAll { trail ->
                        (now - trail.releasedAtMs) >= trail.fadeDurationMs
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(stylusHoverCursorEnabled) {
                if (!stylusHoverCursorEnabled) {
                    hoverScreenPos = null
                    return@pointerInput
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        val isStylusOrEraser =
                            change.type == PointerType.Stylus || change.type == PointerType.Eraser
                        if (!isStylusOrEraser) continue
                        when (event.type) {
                            androidx.compose.ui.input.pointer.PointerEventType.Enter,
                            androidx.compose.ui.input.pointer.PointerEventType.Move -> {
                                if (!change.pressed) {
                                    hoverScreenPos = change.position
                                    hoverIsEraserEnd = change.type == PointerType.Eraser
                                } else if (hoverScreenPos != null) {
                                    hoverScreenPos = null
                                }
                            }
                            androidx.compose.ui.input.pointer.PointerEventType.Press,
                            androidx.compose.ui.input.pointer.PointerEventType.Exit -> {
                                if (hoverScreenPos != null) hoverScreenPos = null
                            }
                            else -> Unit
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val fingerDownTimeMs = System.currentTimeMillis()
                    val pointerType = down.type
                    val isStylusGesture =
                        pointerType == PointerType.Stylus || pointerType == PointerType.Eraser

                    val rawStartWorld = currentTransformFlow.value.screenToWorld(down.position)

                    // Ses Dinleme Modu: dokunulan yazının ses zamanına atla
                    if (currentListenMode) {
                        down.consume()
                        currentOnAudioTap(rawStartWorld)
                        return@awaitEachGesture
                    }

                    // PARMAK vs. KALEM AYRIMI + OKUMA MODU + KAĞIT SINIR KİLİDİ:
                    val pf = currentPageFormatState
                    val boundedTotalH = if (pf.isBounded) {
                        val sp = currentPageCountState.coerceAtLeast(1)
                        sp * pf.pageHeight + (sp - 1) * PageFormat.PAGE_GAP
                    } else 0f
                    val isOutsideBoundedPaper = pf.isBounded &&
                        (rawStartWorld.x < 0f || rawStartWorld.x > pf.pageWidth || rawStartWorld.y < 0f || rawStartWorld.y > boundedTotalH)

                    val isFingerNavOnly = currentReadingMode ||
                        (pointerType == PointerType.Touch && !currentAllowFinger) ||
                        (isOutsideBoundedPaper && currentTool != DrawingTool.ERASER && currentTool != DrawingTool.LASSO)

                    val isLassoGesture = !isFingerNavOnly && currentTool == DrawingTool.LASSO
                    val isShapeGesture = !isFingerNavOnly && !isLassoGesture &&
                        currentTool == DrawingTool.SHAPE && currentCanDraw
                    val isTapeGesture = !isFingerNavOnly && !isLassoGesture && !isShapeGesture &&
                        currentTool == DrawingTool.TAPE && currentCanDraw
                    val isErasingGesture = !isFingerNavOnly && !isLassoGesture && !isShapeGesture && !isTapeGesture &&
                        (currentTool == DrawingTool.ERASER || pointerType == PointerType.Eraser)
                    val isLassoEraseGesture = isErasingGesture &&
                        currentTool == DrawingTool.ERASER &&
                        currentEraserMode == com.inknote.app.model.EraserMode.LASSO &&
                        pointerType != PointerType.Eraser
                    val isLaserGesture = !isFingerNavOnly && !isLassoGesture && !isShapeGesture && !isTapeGesture && !isErasingGesture &&
                        currentPenType == PenType.LASER
                    val isDrawingGesture = !isFingerNavOnly && !isLassoGesture && !isShapeGesture && !isTapeGesture &&
                        !isErasingGesture && !isLaserGesture && currentCanDraw

                    // Sanal cetvel yalnızca normal kalem çiziminde kenara mıknatıslanır (Silgi/Kement/Şekil/Bant etkilenmez)
                    val lockedRulerEdge = if (isDrawingGesture) {
                        currentRulerState.detectSnapEdge(down.position)
                    } else null
                    val snappedDownScreen = if (lockedRulerEdge != null) {
                        currentRulerState.projectOntoEdge(down.position, lockedRulerEdge)
                    } else down.position
                    val startWorld = if (lockedRulerEdge != null) {
                        currentTransformFlow.value.screenToWorld(snappedDownScreen)
                    } else rawStartWorld

                    down.consume()
                    currentOnStrokeStarted()

                    val primaryPointerId = down.id
                    var lastScreenPos = down.position
                    var totalFingerDragPx = 0f
                    var isLiveHorizontalPageTurn = false
                    var liveHorizontalProgress = 0f
                    var lastWorldX = startWorld.x
                    var lastWorldY = startWorld.y
                    var smoothedWorldX = startWorld.x
                    var smoothedWorldY = startWorld.y

                    var isMultiTouchZoom = false
                    var prevCentroid = Offset.Zero
                    var prevDistance = 0f

                    var shapeHoldJob: Job? = null
                    var shapeSnapped = false
                    var scribbleErased = false

                    fun scheduleShapeHold() {
                        if (!isDrawingGesture || shapeSnapped || scribbleErased) return
                        shapeHoldJob?.cancel()
                        shapeHoldJob = scope.launch {
                            // 1. 250ms basılı tutmada Karala + Beklet (Scribble & Hold) silme kontrolü
                            delay(SCRIBBLE_HOLD_DURATION_MS)
                            if (currentScribbleToErase &&
                                !currentAutoConvertEnabled &&
                                currentPenType != PenType.HIGHLIGHTER &&
                                currentPenType != PenType.WATERCOLOR &&
                                currentPenType != PenType.LASER
                            ) {
                                val scribbleSnapshot = activePoints.toList()
                                if (com.inknote.app.tools.ScribbleEraseDetector.isScribbleGesture(scribbleSnapshot)) {
                                    if (currentOnScribbleErase(scribbleSnapshot)) {
                                        activePoints.clear()
                                        scribbleErased = true
                                        activeStrokeVersion++
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        return@launch
                                    }
                                }
                            }

                            // 2. Toplam 500ms basılı tutmada Akıllı Şekil Düzeltme
                            // (El yazısı güzelleştirme aktifken de çalışır; ViewModel düzeltilen şekli OCR'dan hariç tutar)
                            if (currentPenType == PenType.HIGHLIGHTER || currentPenType == PenType.WATERCOLOR || currentPenType == PenType.LASER) return@launch
                            if (currentPenType == PenType.DASHED_LINE && (currentPenSettings.dashStraightLine || currentPenSettings.horizontalLock)) return@launch
                            delay((SHAPE_HOLD_DURATION_MS - SCRIBBLE_HOLD_DURATION_MS).coerceAtLeast(50L))
                            val snapshot = activePoints.toList()
                            val snapped = ShapeRecognizer.recognizeAndSnap(snapshot)
                            if (snapped != null) {
                                activePoints.clear()
                                activePoints.addAll(snapped)
                                shapeSnapped = true
                                activeStrokeVersion++
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    }

                    when {
                        isLassoGesture -> {
                            activeLassoPoints.clear()
                            activeLassoPoints.add(startWorld)
                        }
                        isShapeGesture -> {
                            val cfg = currentShapeSettings
                            activeShapePreview = NoteShape(
                                type = cfg.type,
                                startX = startWorld.x,
                                startY = startWorld.y,
                                endX = startWorld.x,
                                endY = startWorld.y,
                                color = cfg.color,
                                strokeWidth = cfg.strokeWidth,
                                isDashed = cfg.isDashed,
                                isFilled = cfg.isFilled,
                                fillAlpha = cfg.fillAlpha,
                                layerId = currentActiveLayerId
                            )
                        }
                        isTapeGesture -> {
                            activeTapePreview = com.inknote.app.model.NoteTape(
                                startX = startWorld.x,
                                startY = startWorld.y,
                                endX = startWorld.x,
                                endY = startWorld.y,
                                thicknessPx = currentTapeThickness,
                                color = currentTapeColor,
                                isRevealed = false,
                                layerId = currentActiveLayerId
                            )
                        }
                        isLassoEraseGesture -> {
                            activeEraserLassoPoints.clear()
                            activeEraserLassoPoints.add(startWorld)
                        }
                        isErasingGesture -> {
                            eraserCursorWorldPos = startWorld
                            currentOnEraseSegment(lastWorldX, lastWorldY, lastWorldX, lastWorldY, 0.5f)
                        }
                        isLaserGesture -> {
                            isLaserActivelyDrawing = true
                            val syncNow = System.currentTimeMillis()
                            // Yeni lazer vuruşu başlarken mevcut izlerin süresini senkronize et (çoklu vuruş tutma)
                            for (i in ephemeralLasers.indices) {
                                ephemeralLasers[i] = ephemeralLasers[i].copy(releasedAtMs = syncNow)
                            }
                            val isDotOnly = !currentPenSettings.laserTrailEnabled || currentPenSettings.laserMode == LaserMode.DOT
                            if (isDotOnly) {
                                activeLaserDotWorld = startWorld
                            } else {
                                activePoints.clear()
                                activePoints.add(StrokePoint(lastWorldX, lastWorldY, syncNow, 1f))
                                activeStrokeVersion++
                            }
                        }
                        isDrawingGesture -> {
                            activePoints.clear()
                            val newId = java.util.UUID.randomUUID().toString()
                            activeStrokeId = newId
                            activeStrokeSeed = newId.hashCode()
                            val downPressure = if (currentPressureEnabled && isStylusGesture) {
                                val raw = if (down.pressure.isFinite() && down.pressure > 0f) down.pressure.coerceIn(0.01f, 1f) else 0.5f
                                currentPressureCurve.apply(raw, currentPressureStrength)
                            } else 0.5f
                            activePoints.add(
                                StrokePoint(
                                    x = lastWorldX,
                                    y = lastWorldY,
                                    timestamp = System.currentTimeMillis(),
                                    pressure = downPressure
                                )
                            )
                            activeStrokeVersion++
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressedChanges = event.changes.filter { it.pressed }

                        if (pressedChanges.isEmpty()) {
                            event.changes.forEach { it.consume() }
                            break
                        }

                        // İKİ PARMAK: Yakınlaştır & Kaydır (Pinch-to-Zoom + Pan)
                        val touchPointers = pressedChanges.filter {
                            it.type != PointerType.Stylus && it.type != PointerType.Eraser
                        }
                        if (!isStylusGesture && touchPointers.size >= 2) {
                            shapeHoldJob?.cancel()
                            if (!isMultiTouchZoom) {
                                isMultiTouchZoom = true
                                if (activePoints.isNotEmpty()) {
                                    activePoints.clear()
                                    activeStrokeVersion++
                                }
                                activeLassoPoints.clear()
                                activeEraserLassoPoints.clear()
                                eraserCursorWorldPos = null
                                val p0 = touchPointers[0].position
                                val p1 = touchPointers[1].position
                                prevCentroid = (p0 + p1) * 0.5f
                                prevDistance = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(1f)
                            } else {
                                val p0 = touchPointers[0].position
                                val p1 = touchPointers[1].position
                                val currCentroid = (p0 + p1) * 0.5f
                                val currDistance = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(1f)
                                if (!isNavigatingCanvas) isNavigatingCanvas = true
                                currentOnTransform(currCentroid, currCentroid - prevCentroid, currDistance / prevDistance)
                                prevCentroid = currCentroid
                                prevDistance = currDistance
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        // TEK PARMAK KAYDIRMA (Pan veya Yatay Kitap Sayfası Çevirme)
                        if (isFingerNavOnly) {
                            if (isMultiTouchZoom) {
                                isMultiTouchZoom = false
                                isLiveHorizontalPageTurn = false
                                liveHorizontalProgress = 0f
                                currentOnHorizontalProgress(0f)
                                lastScreenPos = pressedChanges.first().position
                            } else {
                                val currPos = pressedChanges.first().position
                                val panDelta = currPos - lastScreenPos
                                if (panDelta != Offset.Zero) {
                                    totalFingerDragPx += hypot(panDelta.x, panDelta.y)
                                    val netDx = currPos.x - down.position.x
                                    val netDy = currPos.y - down.position.y
                                    val tf = currentTransformFlow.value
                                    val canHorizontalFlip =
                                        currentScrollDir == PageScrollDirection.HORIZONTAL_PAGED &&
                                            currentPageFormatState.isBounded &&
                                            currentPageCountState > 1 &&
                                            currentPageFormatState.pageWidth * tf.scale <= size.width + 48f

                                    if (!isLiveHorizontalPageTurn && canHorizontalFlip &&
                                        abs(netDx) > 14f && abs(netDx) > abs(netDy) * 1.1f
                                    ) {
                                        isLiveHorizontalPageTurn = true
                                    }

                                    if (isLiveHorizontalPageTurn) {
                                        val raw = netDx / (size.width.toFloat().coerceAtLeast(300f) * 0.52f)
                                        val atFirst = currentPageIdxState <= 0 && raw > 0f
                                        val atLast = currentPageIdxState >= currentPageCountState - 1 && raw < 0f
                                        val damped = if (atFirst || atLast) raw * 0.14f else raw
                                        liveHorizontalProgress = damped.coerceIn(-0.98f, 0.98f)
                                        currentOnHorizontalProgress(liveHorizontalProgress)
                                    } else {
                                        if (!isNavigatingCanvas) isNavigatingCanvas = true
                                        currentOnTransform(currPos, panDelta, 1f)
                                    }
                                    lastScreenPos = currPos
                                }
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (isMultiTouchZoom) {
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (isStylusGesture) {
                            event.changes.forEach { change ->
                                if (change.id != primaryPointerId && change.type == PointerType.Touch) {
                                    change.consume()
                                }
                            }
                        }

                        val change = event.changes.firstOrNull { it.id == primaryPointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }

                        val tf = currentTransformFlow.value
                        val effectiveScreen = if (isDrawingGesture && lockedRulerEdge != null) {
                            currentRulerState.projectOntoEdge(change.position, lockedRulerEdge)
                        } else change.position
                        val cw = tf.screenToWorld(effectiveScreen)

                        when {
                            isLassoGesture -> {
                                if (currentLassoShapeMode == com.inknote.app.model.LassoShapeMode.RECTANGLE) {
                                    activeLassoPoints.clear()
                                    activeLassoPoints.add(startWorld)
                                    activeLassoPoints.add(Offset(cw.x, startWorld.y))
                                    activeLassoPoints.add(cw)
                                    activeLassoPoints.add(Offset(startWorld.x, cw.y))
                                    lastWorldX = cw.x
                                    lastWorldY = cw.y
                                } else {
                                    val dx = cw.x - lastWorldX
                                    val dy = cw.y - lastWorldY
                                    if (dx * dx + dy * dy >= 16f) {
                                        activeLassoPoints.add(cw)
                                        lastWorldX = cw.x
                                        lastWorldY = cw.y
                                    }
                                }
                            }
                            isShapeGesture -> {
                                activeShapePreview = activeShapePreview?.copy(endX = cw.x, endY = cw.y)
                            }
                            isTapeGesture -> {
                                // Yataya çok yakınsa (<= 10°) dümdüz şerit hizalaması yap
                                val dx = cw.x - startWorld.x
                                val dy = cw.y - startWorld.y
                                val snappedY = if (abs(dx) > 24f && abs(dy) < abs(dx) * 0.16f) startWorld.y else cw.y
                                activeTapePreview = activeTapePreview?.copy(endX = cw.x, endY = snappedY)
                            }
                            isLassoEraseGesture -> {
                                val dx = cw.x - lastWorldX
                                val dy = cw.y - lastWorldY
                                if (dx * dx + dy * dy >= 16f) {
                                    activeEraserLassoPoints.add(cw)
                                    lastWorldX = cw.x
                                    lastWorldY = cw.y
                                }
                            }
                            isErasingGesture -> {
                                val ep = if (change.pressure.isFinite() && change.pressure > 0f) change.pressure.coerceIn(0.05f, 1f) else 0.5f
                                for (hist in change.historical) {
                                    val hw = tf.screenToWorld(hist.position)
                                    currentOnEraseSegment(lastWorldX, lastWorldY, hw.x, hw.y, ep)
                                    lastWorldX = hw.x
                                    lastWorldY = hw.y
                                }
                                currentOnEraseSegment(lastWorldX, lastWorldY, cw.x, cw.y, ep)
                                lastWorldX = cw.x
                                lastWorldY = cw.y
                                eraserCursorPressure = ep
                                eraserCursorWorldPos = cw
                            }
                            isLaserGesture -> {
                                val isDotOnly = !currentPenSettings.laserTrailEnabled || currentPenSettings.laserMode == LaserMode.DOT
                                if (isDotOnly) {
                                    activeLaserDotWorld = cw
                                } else {
                                    val dx = cw.x - lastWorldX
                                    val dy = cw.y - lastWorldY
                                    if (dx * dx + dy * dy >= 4f) {
                                        activePoints.add(StrokePoint(cw.x, cw.y, System.currentTimeMillis(), 1f))
                                        lastWorldX = cw.x
                                        lastWorldY = cw.y
                                        activeStrokeVersion++
                                    }
                                }
                            }
                            isDrawingGesture && !shapeSnapped && !scribbleErased -> {
                                val settings = currentPenSettings
                                val now = System.currentTimeMillis()
                                val targetPressure = if (currentPressureEnabled && isStylusGesture) {
                                    val raw = if (change.pressure.isFinite() && change.pressure > 0f) change.pressure.coerceIn(0.01f, 1f) else 0.5f
                                    currentPressureCurve.apply(raw, currentPressureStrength)
                                } else 0.5f
                                val prevPressure = activePoints.lastOrNull()?.pressure ?: targetPressure
                                val pressure = (prevPressure * 0.42f + targetPressure * 0.58f).coerceIn(0.05f, 1f)

                                // Fosforlu Kalem Otomatik Düz Çizgi veya Çizgi Kalemi Yatay Kilit / Düz Çizgi Modu
                                val isHorizontalLockMode =
                                    currentPenType == PenType.DASHED_LINE && settings.horizontalLock
                                val isHighlighterAutoStraighten =
                                    currentPenType == PenType.HIGHLIGHTER &&
                                        (settings.highlighterAutoStraighten || settings.highlighterStraightLine)
                                val isDashStraightLine =
                                    currentPenType == PenType.DASHED_LINE && settings.dashStraightLine
                                val isStraightLineMode =
                                    isHorizontalLockMode || isHighlighterAutoStraighten || isDashStraightLine

                                if (isStraightLineMode) {
                                    val first = activePoints.firstOrNull()
                                    if (first != null) {
                                        val clampedEnd = if (pf.isBounded) {
                                            Offset(cw.x.coerceIn(0f, pf.pageWidth), cw.y.coerceIn(0f, boundedTotalH))
                                        } else cw
                                        val dx = clampedEnd.x - first.x
                                        val dy = clampedEnd.y - first.y
                                        val angleDeg = Math.toDegrees(atan2(abs(dy).toDouble(), abs(dx).toDouble()))
                                        val (snappedEndX, snappedEndY) = when {
                                            // Yatay çizgi kilidi: başlangıç Y koordinatına tam yatay kilitlenir
                                            isHorizontalLockMode -> clampedEnd.x to first.y
                                            // Fosforlu Kalem: ±15° içinde yataya kilitlenir, aksi halde düz çizgi
                                            isHighlighterAutoStraighten && angleDeg <= 15.0 -> clampedEnd.x to first.y
                                            isHighlighterAutoStraighten && angleDeg >= 80.0 -> first.x to clampedEnd.y
                                            isHighlighterAutoStraighten -> clampedEnd.x to clampedEnd.y
                                            // Çizgi Kalemi düz çizgi modu: yatay (<10°), dikey (>80°), 45° diyagonal
                                            angleDeg < 10.0 -> clampedEnd.x to first.y
                                            angleDeg > 80.0 -> first.x to clampedEnd.y
                                            currentPenType == PenType.DASHED_LINE && abs(angleDeg - 45.0) < 8.0 -> {
                                                val diag = (abs(dx) + abs(dy)) * 0.5f
                                                val sx = if (dx >= 0f) first.x + diag else first.x - diag
                                                val sy = if (dy >= 0f) first.y + diag else first.y - diag
                                                sx to sy
                                            }
                                            else -> clampedEnd.x to clampedEnd.y
                                        }
                                        activePoints.clear()
                                        activePoints.add(first)
                                        activePoints.add(StrokePoint(snappedEndX, snappedEndY, now, pressure))
                                        activeStrokeVersion++
                                    }
                                } else {
                                    val timeOffsetMs = now - change.uptimeMillis
                                    // Yüksek yakınlaştırmada (>200%) nokta patlamasını önlemek için alt sınır (0.75 world px²)
                                    val minWorldDistSq = (MIN_POINT_DISTANCE_SQ / (tf.scale * tf.scale)).coerceAtLeast(0.75f)
                                    // Düşük gecikmeli stabilizasyon: Redmi Smart Pen / S-Pen ucuna yapışık anlık mürekkep
                                    val stab = when (currentPenType) {
                                        PenType.BALLPOINT -> (settings.stabilization * 0.35f).coerceIn(0f, 0.28f)
                                        PenType.FLUID -> (settings.fluidSmoothness * 0.45f).coerceIn(0.05f, 0.38f)
                                        else -> 0f
                                    }
                                    var addedAny = false

                                    for (hist in change.historical) {
                                        val histScreen = if (lockedRulerEdge != null) {
                                            currentRulerState.projectOntoEdge(hist.position, lockedRulerEdge)
                                        } else hist.position
                                        val rawHw = tf.screenToWorld(histScreen)
                                        val hw = if (pf.isBounded) {
                                            Offset(rawHw.x.coerceIn(0f, pf.pageWidth), rawHw.y.coerceIn(0f, boundedTotalH))
                                        } else rawHw
                                        smoothedWorldX = smoothedWorldX * stab + hw.x * (1f - stab)
                                        smoothedWorldY = smoothedWorldY * stab + hw.y * (1f - stab)
                                        val dx = smoothedWorldX - lastWorldX
                                        val dy = smoothedWorldY - lastWorldY
                                        if (dx * dx + dy * dy >= minWorldDistSq) {
                                            activePoints.add(
                                                StrokePoint(smoothedWorldX, smoothedWorldY, hist.uptimeMillis + timeOffsetMs, pressure)
                                            )
                                            lastWorldX = smoothedWorldX
                                            lastWorldY = smoothedWorldY
                                            addedAny = true
                                        }
                                    }

                                    val clampedCw = if (pf.isBounded) {
                                        Offset(cw.x.coerceIn(0f, pf.pageWidth), cw.y.coerceIn(0f, boundedTotalH))
                                    } else cw
                                    smoothedWorldX = smoothedWorldX * stab + clampedCw.x * (1f - stab)
                                    smoothedWorldY = smoothedWorldY * stab + clampedCw.y * (1f - stab)
                                    val dx = smoothedWorldX - lastWorldX
                                    val dy = smoothedWorldY - lastWorldY
                                    if (dx * dx + dy * dy >= minWorldDistSq) {
                                        activePoints.add(StrokePoint(smoothedWorldX, smoothedWorldY, now, pressure))
                                        lastWorldX = smoothedWorldX
                                        lastWorldY = smoothedWorldY
                                        addedAny = true
                                    }

                                    if (addedAny) {
                                        activeStrokeVersion++
                                        if (activePoints.size >= 8) {
                                            scheduleShapeHold()
                                        }
                                    }
                                }
                            }
                        }

                        change.consume()
                    }

                    shapeHoldJob?.cancel()

                    when {
                        isFingerNavOnly -> {
                            eraserCursorWorldPos = null
                            activeShapePreview = null
                            if (!isMultiTouchZoom) {
                                if (isLiveHorizontalPageTurn) {
                                    val commitDelta = when {
                                        liveHorizontalProgress <= -0.22f && currentPageIdxState < currentPageCountState - 1 -> 1
                                        liveHorizontalProgress >= 0.22f && currentPageIdxState > 0 -> -1
                                        else -> 0
                                    }
                                    currentOnHorizontalEnd(commitDelta)
                                } else if (totalFingerDragPx < 14f) {
                                    val heldMs = System.currentTimeMillis() - fingerDownTimeMs
                                    val hitLocked = if (heldMs >= 360L) {
                                        currentLockedImages.lastOrNull { img ->
                                            startWorld.x in img.left..img.right && startWorld.y in img.top..img.bottom
                                        }
                                    } else null
                                    if (hitLocked != null && !currentReadingMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnRevealLockedImage(hitLocked.id)
                                    } else if (!currentReadingMode) {
                                        currentOnSelectShapeAt(startWorld)
                                    }
                                }
                            }
                        }
                        isMultiTouchZoom -> {
                            eraserCursorWorldPos = null
                            activeEraserLassoPoints.clear()
                            activeShapePreview = null
                            activeTapePreview = null
                        }
                        isTapeGesture -> {
                            val finishedTape = activeTapePreview
                            activeTapePreview = null
                            if (finishedTape != null) {
                                val dist = hypot(
                                    finishedTape.endX - finishedTape.startX,
                                    finishedTape.endY - finishedTape.startY
                                )
                                if (dist >= 18f / currentTransformFlow.value.scale) {
                                    currentOnTapeCompleted(finishedTape)
                                } else {
                                    currentOnToggleTapeAt(startWorld)
                                }
                            }
                        }
                        isShapeGesture -> {
                            val finishedShape = activeShapePreview
                            activeShapePreview = null
                            if (finishedShape != null) {
                                val dist = hypot(
                                    finishedShape.endX - finishedShape.startX,
                                    finishedShape.endY - finishedShape.startY
                                )
                                if (dist >= 12f / currentTransformFlow.value.scale) {
                                    currentOnShapeCompleted(finishedShape)
                                } else {
                                    currentOnSelectShapeAt(startWorld)
                                }
                            }
                        }
                        isLassoGesture -> {
                            val poly = activeLassoPoints.toList()
                            activeLassoPoints.clear()
                            if (poly.size >= 3) {
                                currentOnLassoCompleted(poly)
                            }
                        }
                        isLassoEraseGesture -> {
                            val poly = activeEraserLassoPoints.toList()
                            activeEraserLassoPoints.clear()
                            eraserCursorWorldPos = null
                            if (poly.size >= 3) {
                                currentOnEraseByLasso(poly)
                            } else {
                                currentOnEraseFinished()
                            }
                        }
                        isErasingGesture -> {
                            eraserCursorWorldPos = null
                            currentOnEraseFinished()
                        }
                        isLaserGesture -> {
                            isLaserActivelyDrawing = false
                            val settings = currentPenSettings
                            val fadeMs = (settings.laserFadeDurationSec.coerceIn(0.5f, 3.0f) * 1000f)
                                .toLong()
                                .coerceIn(500L, 3000L)
                            val releaseNow = System.currentTimeMillis()
                            // Ekrandaki tüm lazer izlerini son vuruş anıyla senkronize et -> hep birlikte yumuşakça erirler!
                            for (i in ephemeralLasers.indices) {
                                ephemeralLasers[i] = ephemeralLasers[i].copy(
                                    releasedAtMs = releaseNow,
                                    fadeDurationMs = fadeMs
                                )
                            }
                            val isDotOnly = !settings.laserTrailEnabled || settings.laserMode == LaserMode.DOT
                            if (isDotOnly) {
                                activeLaserDotWorld?.let { dot ->
                                    ephemeralLasers.add(
                                        EphemeralLaserTrail(
                                            points = listOf(StrokePoint(dot.x, dot.y, releaseNow, 1f)),
                                            color = settings.color,
                                            width = settings.strokeWidth,
                                            releasedAtMs = releaseNow,
                                            fadeDurationMs = fadeMs
                                        )
                                    )
                                }
                                activeLaserDotWorld = null
                            } else if (activePoints.isNotEmpty()) {
                                ephemeralLasers.add(
                                    EphemeralLaserTrail(
                                        points = activePoints.toList(),
                                        color = settings.color,
                                        width = settings.strokeWidth,
                                        releasedAtMs = releaseNow,
                                        fadeDurationMs = fadeMs
                                    )
                                )
                                activePoints.clear()
                                activeStrokeVersion++
                            }
                        }
                        isDrawingGesture && activePoints.isNotEmpty() -> {
                            val settings = currentPenSettings
                            val completedStroke = DrawingStroke(
                                id = activeStrokeId.ifEmpty { java.util.UUID.randomUUID().toString() },
                                points = activePoints.toList(),
                                color = settings.color,
                                strokeWidth = settings.strokeWidth,
                                isEraser = false,
                                penType = currentPenType,
                                layerId = currentActiveLayerId,
                                opacity = if (currentPenType == PenType.HIGHLIGHTER || currentPenType == PenType.WATERCOLOR) settings.highlighterAlpha else 1f,
                                isRoundCap = if (currentPenType == PenType.HIGHLIGHTER) settings.highlighterRoundCap else true,
                                pressureSensitivity = settings.pressureSensitivity,
                                textureDensity = settings.textureDensity,
                                taperFactor = settings.fluidTaper,
                                dashStyle = settings.dashStyle,
                                dashGapFactor = settings.dashGapFactor,
                                waveAmplitude = settings.waveAmplitude,
                                waveLength = settings.waveLength
                            )
                            activePoints.clear()
                            activeStrokeVersion++
                            currentOnStrokeCompleted(completedStroke)
                        }
                    }
                    if (isNavigatingCanvas) {
                        isNavigatingCanvas = false
                    }
                }
            }
    ) {
        // =========================================================================
        // KATMAN 1 (Sayfa Bazlı Donanım GPU Doku Önbelleği + Draw-Phase İzolasyon):
        // - Sınırlı sayfalarda (A4 / 16:9) her görünür sayfanın TAMAMI 1.5x çözünürlükte
        //   donanım GraphicsLayer (RenderNode) içine 1 kez kaydedilir.
        // - Zoom & Pan sırasında 0 vektör tessellation, 0 geç yükleme (pop-in), 120 FPS!
        // - Yüksek yakınlaştırmada (>1.75x) parmak kalkınca canlı keskin vektör çizilir.
        // =========================================================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
        ) {
            val renderTf = transformState.value
            val effectiveSpacingDp = customLineSpacingDp.coerceIn(14f, 64f).dp
            if (!pageFormat.isBounded) {
                drawInfinitePaperBackground(
                    paperStyle = paperStyle,
                    paperTheme = paperTheme,
                    spacingDp = effectiveSpacingDp,
                    showMarginLine = showMarginLine,
                    transform = renderTf
                )
            } else {
                // Kağıt rengi (Beyaz / Krem / Siyah) ne olursa olsun arka plandan net biçimde ayrışan masa zemini
                val deskColor = if (isAppDarkTheme) Color(0xFF202225) else Color(0xFFDCE1E8)
                drawRect(color = deskColor)
            }

            val invScale = 1f / renderTf.scale.coerceAtLeast(0.05f)
            val cullPad = 96f * invScale
            val visLeft = (-renderTf.offsetX) * invScale - cullPad
            val visTop = (-renderTf.offsetY) * invScale - cullPad
            val visRight = (size.width - renderTf.offsetX) * invScale + cullPad
            val visBottom = (size.height - renderTf.offsetY) * invScale + cullPad

            val spacingWorldPx = effectiveSpacingDp.toPx()
            val marginWorldPx = 56f * density
            val isPlayingAudio = audioState.isPlaying
            val playbackMs = audioState.playbackPositionMs
            val isDark = paperTheme.isDark

            fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCommittedRegion(
                regionLeft: Float,
                regionTop: Float,
                regionRight: Float,
                regionBottom: Float,
                singlePageIndex: Int?
            ) {
                for (layer in orderedLayers) {
                    if (!layer.isVisible) continue

                    if (layer.isDocumentBackground && backgroundBitmaps.isNotEmpty()) {
                        if (singlePageIndex != null) {
                            val bmp = backgroundBitmaps[singlePageIndex]
                            if (bmp != null) {
                                val stride = pageFormat.pageHeight + PageFormat.PAGE_GAP
                                val pageTop = singlePageIndex * stride
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset(0, pageTop.roundToInt()),
                                    dstSize = IntSize(pageFormat.pageWidth.roundToInt(), pageFormat.pageHeight.roundToInt()),
                                    alpha = layer.opacity
                                )
                            }
                        } else {
                            val totalP = pageCount.coerceAtLeast(1)
                            val stride = pageFormat.pageHeight + PageFormat.PAGE_GAP
                            for (pageIdx in 0 until totalP) {
                                val bmp = backgroundBitmaps[pageIdx] ?: continue
                                val pageTop = if (pageFormat.isBounded) pageIdx * stride else 0f
                                val dstW = if (pageFormat.isBounded) pageFormat.pageWidth.roundToInt() else bmp.width
                                val dstH = if (pageFormat.isBounded) pageFormat.pageHeight.roundToInt() else bmp.height
                                if (pageTop + dstH < regionTop || pageTop > regionBottom) continue
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset(0, pageTop.roundToInt()),
                                    dstSize = IntSize(dstW, dstH),
                                    alpha = layer.opacity
                                )
                            }
                        }
                        continue
                    }

                    val layerLockedImages = lockedImages.filter { it.layerId == layer.id }
                    val maxLockedTs = layerLockedImages.maxOfOrNull { it.lockedAtTimestampMs } ?: 0L
                    val layerStrokes = strokesByLayer[layer.id].orEmpty()

                    fun strokeTimestamp(stroke: DrawingStroke): Long =
                        stroke.points.lastOrNull()?.timestamp ?: 0L

                    fun drawStrokeList(list: List<DrawingStroke>) {
                        // Alt Katman: Fosforlu Kalemler
                        for (stroke in list) {
                            if (stroke.penType == PenType.HIGHLIGHTER) {
                                val entry = cachedVisuals[stroke.id]
                                if (entry != null && (entry.maxX < regionLeft || entry.minX > regionRight ||
                                        entry.maxY < regionTop || entry.minY > regionBottom)
                                ) continue
                                drawStyledStroke(
                                    stroke = stroke,
                                    visual = entry?.visual,
                                    alphaMultiplier = layer.opacity,
                                    isDarkPaper = isDark
                                )
                            }
                        }
                        // Üst Katman: Yazı Kalemleri + Ses Senkronizasyon Vurgusu
                        for (stroke in list) {
                            if (stroke.penType != PenType.HIGHLIGHTER) {
                                val entry = cachedVisuals[stroke.id]
                                if (entry != null && (entry.maxX < regionLeft || entry.minX > regionRight ||
                                        entry.maxY < regionTop || entry.minY > regionBottom)
                                ) continue
                                val ts = stroke.audioTimestampMs
                                if (isPlayingAudio && ts != null && abs(playbackMs - ts) <= 1200L) {
                                    drawStyledStroke(
                                        points = stroke.points,
                                        visual = entry?.visual,
                                        color = Color(0xFFFFC107),
                                        strokeWidth = stroke.strokeWidth + 10f,
                                        penType = PenType.BALLPOINT,
                                        alphaMultiplier = 0.45f,
                                        isDarkPaper = isDark
                                    )
                                }
                                drawStyledStroke(
                                    stroke = stroke,
                                    visual = entry?.visual,
                                    alphaMultiplier = layer.opacity,
                                    isDarkPaper = isDark
                                )
                            }
                        }
                    }

                    // 1. Kilitli fotoğraftan ÖNCE yazılmış vuruşlar fotoğrafın ALTINDA kalır (üstüne sızmaz!)
                    val strokesBeforeLock = if (maxLockedTs > 0L) {
                        layerStrokes.filter { strokeTimestamp(it) in 1L..maxLockedTs }
                    } else emptyList()
                    val strokesAfterLock = if (maxLockedTs > 0L) {
                        layerStrokes.filter { strokeTimestamp(it) == 0L || strokeTimestamp(it) > maxLockedTs }
                    } else layerStrokes

                    if (strokesBeforeLock.isNotEmpty()) {
                        drawStrokeList(strokesBeforeLock)
                    }

                    // 2. Kilitli fotoğraflar (eski yazıların üstünde, yeni yazıların altında)
                    for (lockedImg in layerLockedImages) {
                        if (lockedImg.right < regionLeft || lockedImg.left > regionRight ||
                            lockedImg.bottom < regionTop || lockedImg.top > regionBottom
                        ) continue
                        val bmp = lockedImageBitmaps[lockedImg.id] ?: continue
                        withTransform({
                            if (lockedImg.rotationDegrees != 0f) {
                                rotate(
                                    degrees = lockedImg.rotationDegrees,
                                    pivot = Offset(lockedImg.centerX, lockedImg.centerY)
                                )
                            }
                        }) {
                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(lockedImg.left.roundToInt(), lockedImg.top.roundToInt()),
                                dstSize = IntSize(
                                    lockedImg.width.roundToInt().coerceAtLeast(16),
                                    lockedImg.height.roundToInt().coerceAtLeast(16)
                                ),
                                alpha = layer.opacity
                            )
                        }
                    }

                    // 3. Katman içi kayıtlı vektörel şekiller
                    for (shape in shapes) {
                        if (shape.layerId == layer.id) {
                            val sPad = shape.strokeWidth * 2f + 24f
                            val sMinX = minOf(shape.startX, shape.endX) - sPad
                            val sMaxX = maxOf(shape.startX, shape.endX) + sPad
                            val sMinY = minOf(shape.startY, shape.endY) - sPad
                            val sMaxY = maxOf(shape.startY, shape.endY) + sPad
                            if (sMaxX < regionLeft || sMinX > regionRight || sMaxY < regionTop || sMinY > regionBottom) continue
                            with(ShapeRenderer) { drawNoteShape(shape, layer.opacity) }
                        }
                    }

                    // 4. Fotoğraf kilitlendikten SONRA yazılan tüm yeni vuruşlar fotoğrafın ÜSTÜNE çizilir
                    if (strokesAfterLock.isNotEmpty()) {
                        drawStrokeList(strokesAfterLock)
                    }
                }
            }

            withTransform({
                translate(left = renderTf.offsetX, top = renderTf.offsetY)
                scale(scaleX = renderTf.scale, scaleY = renderTf.scale, pivot = Offset.Zero)
            }) {
                if (pageFormat.isBounded) {
                    val total = pageCount.coerceAtLeast(1)
                    val stride = pageFormat.pageHeight + PageFormat.PAGE_GAP
                    val firstVisPage = ((visTop / stride).toInt() - 1).coerceIn(0, total - 1)
                    val lastVisPage = ((visBottom / stride).toInt() + 1).coerceIn(0, total - 1)
                    val useLiveCrispVectors = isPlayingAudio || (!isNavigatingCanvas && renderTf.scale > 2.25f)
                    val layerPixelW = (pageFormat.pageWidth * PAGE_GPU_CACHE_SCALE).roundToInt().coerceAtLeast(1)
                    val layerPixelH = (pageFormat.pageHeight * PAGE_GPU_CACHE_SCALE).roundToInt().coerceAtLeast(1)

                    for (pageIdx in firstVisPage..lastVisPage) {
                        val pageTop = pageIdx * stride
                        val pageBottom = pageTop + pageFormat.pageHeight
                        if (pageBottom < visTop || pageTop > visBottom) continue

                        val ov = resolvedPageOverrides[pageIdx]
                        val effectiveStyle = ov?.first ?: paperStyle
                        val effectiveTheme = ov?.second ?: paperTheme

                        // Yumuşak sayfa kartı gölgesi
                        drawRoundRect(
                            color = Color.Black.copy(alpha = if (effectiveTheme.isDark) 0.45f else 0.12f),
                            topLeft = Offset(6f, pageTop + 10f),
                            size = androidx.compose.ui.geometry.Size(pageFormat.pageWidth, pageFormat.pageHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )

                        if (useLiveCrispVectors) {
                            drawBoundedPagePaper(
                                pageTop = pageTop,
                                pageWidth = pageFormat.pageWidth,
                                pageHeight = pageFormat.pageHeight,
                                paperStyle = effectiveStyle,
                                paperTheme = effectiveTheme,
                                spacingPx = spacingWorldPx,
                                marginOffsetPx = marginWorldPx,
                                showMarginLine = showMarginLine,
                                zoomScale = renderTf.scale
                            )
                            clipRect(
                                left = 0f,
                                top = pageTop,
                                right = pageFormat.pageWidth,
                                bottom = pageBottom
                            ) {
                                drawCommittedRegion(
                                    regionLeft = maxOf(0f, visLeft),
                                    regionTop = maxOf(pageTop, visTop),
                                    regionRight = minOf(pageFormat.pageWidth, visRight),
                                    regionBottom = minOf(pageBottom, visBottom),
                                    singlePageIndex = pageIdx
                                )
                            }
                        } else {
                            // Sayfanın tamamı donanım GPU dokusundan (RenderNode) çizilir: 0 tessellation!
                            val cached = pageGpuCache[pageIdx] ?: run {
                                if (pageGpuCache.size >= MAX_CACHED_GPU_PAGES) {
                                    val oldestKey = pageGpuCache.keys.firstOrNull()
                                    if (oldestKey != null) {
                                        pageGpuCache.remove(oldestKey)?.let {
                                            graphicsContext.releaseGraphicsLayer(it.layer)
                                        }
                                    }
                                }
                                val newLayer = graphicsContext.createGraphicsLayer().apply {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    clip = true
                                }
                                CachedPageGpuLayer(newLayer).also { pageGpuCache[pageIdx] = it }
                            }

                            if (cached.recordedVersion != pageContentVersion) {
                                cached.layer.record(
                                    density = this,
                                    layoutDirection = layoutDirection,
                                    size = IntSize(layerPixelW, layerPixelH)
                                ) {
                                    withTransform({
                                        scale(
                                            scaleX = PAGE_GPU_CACHE_SCALE,
                                            scaleY = PAGE_GPU_CACHE_SCALE,
                                            pivot = Offset.Zero
                                        )
                                        translate(left = 0f, top = -pageTop)
                                    }) {
                                        drawBoundedPagePaper(
                                            pageTop = pageTop,
                                            pageWidth = pageFormat.pageWidth,
                                            pageHeight = pageFormat.pageHeight,
                                            paperStyle = effectiveStyle,
                                            paperTheme = effectiveTheme,
                                            spacingPx = spacingWorldPx,
                                            marginOffsetPx = marginWorldPx,
                                            showMarginLine = showMarginLine,
                                            zoomScale = PAGE_GPU_CACHE_SCALE
                                        )
                                        drawCommittedRegion(
                                            regionLeft = -32f,
                                            regionTop = pageTop - 32f,
                                            regionRight = pageFormat.pageWidth + 32f,
                                            regionBottom = pageBottom + 32f,
                                            singlePageIndex = pageIdx
                                        )
                                    }
                                }
                                cached.recordedVersion = pageContentVersion
                            }

                            withTransform({
                                translate(left = 0f, top = pageTop)
                                scale(
                                    scaleX = 1f / PAGE_GPU_CACHE_SCALE,
                                    scaleY = 1f / PAGE_GPU_CACHE_SCALE,
                                    pivot = Offset.Zero
                                )
                            }) {
                                drawLayer(cached.layer)
                            }
                        }
                    }
                } else {
                    drawCommittedRegion(
                        regionLeft = visLeft,
                        regionTop = visTop,
                        regionRight = visRight,
                        regionBottom = visBottom,
                        singlePageIndex = null
                    )
                }
            }
        }

        // =========================================================================
        // KATMAN 2 (Ultra Hafif 90Hz/120Hz Canlı Mürekkep Katmanı):
        // Yalnızca o an yazılan tek aktif çizgi, canlı şekil, lazer ve silgi imleci!
        // Kendi donanım RenderNode'u (.graphicsLayer()) ile Katman 1'den tamamen izole.
        // =========================================================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
        ) {
            val hasActiveStroke = activeStrokeVersion >= 0 && activePoints.isNotEmpty()
            val liveShape = activeShapePreview
            val liveTape = activeTapePreview
            val hasLasers = ephemeralLasers.isNotEmpty() || activeLaserDotWorld != null ||
                (hasActiveStroke && currentPenType == PenType.LASER)
            val hasLasso = activeLassoPoints.size >= 2
            val hasEraserLasso = activeEraserLassoPoints.size >= 2
            val hasLiveLassoMove = lassoSelection != null && liveLassoTransform != null
            val hasEraserCursor = eraserCursorWorldPos != null
            val liveHoverPos = if (stylusHoverCursorEnabled && !currentReadingMode) hoverScreenPos else null

            if (!hasActiveStroke && liveShape == null && liveTape == null && !hasLasers && !hasLasso && !hasEraserLasso && !hasLiveLassoMove && !hasEraserCursor && liveHoverPos == null) {
                return@Canvas
            }

            val tf = transformState.value
            val isDark = paperTheme.isDark
            val activeLayerOpacity = layers.firstOrNull { it.id == activeLayerId }?.opacity ?: 1f

            withTransform({
                translate(left = tf.offsetX, top = tf.offsetY)
                scale(scaleX = tf.scale, scaleY = tf.scale, pivot = Offset.Zero)
            }) {
                val drawLiveContent: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                    if (liveShape != null) {
                        with(ShapeRenderer) { drawNoteShape(liveShape, activeLayerOpacity) }
                    }
                    if (liveTape != null) {
                        drawStudyTape(liveTape, activeLayerOpacity * 0.9f)
                    }
                    val livePoints: List<StrokePoint> = if (hasActiveStroke && currentPenType != PenType.LASER) {
                        val pred = MotionPredictionHelper.predictLeadingPoint(
                            points = activePoints,
                            zoomScale = tf.scale
                        )
                        if (pred != null) {
                            livePointsScratch.clear()
                            livePointsScratch.addAll(activePoints)
                            livePointsScratch.add(pred)
                            livePointsScratch
                        } else {
                            activePoints
                        }
                    } else activePoints

                    if (hasActiveStroke && currentPenType == PenType.HIGHLIGHTER) {
                        drawStyledStroke(
                            points = livePoints,
                            visual = null,
                            color = currentPenSettings.color,
                            strokeWidth = currentPenSettings.strokeWidth,
                            penType = PenType.HIGHLIGHTER,
                            seed = activeStrokeSeed,
                            alphaMultiplier = activeLayerOpacity,
                            strokeOpacity = currentPenSettings.highlighterAlpha,
                            isRoundCap = currentPenSettings.highlighterRoundCap,
                            isDarkPaper = isDark
                        )
                    } else if (hasActiveStroke && currentPenType != PenType.LASER) {
                        drawStyledStroke(
                            points = livePoints,
                            visual = null,
                            color = currentPenSettings.color,
                            strokeWidth = currentPenSettings.strokeWidth,
                            penType = currentPenType,
                            seed = activeStrokeSeed,
                            alphaMultiplier = activeLayerOpacity,
                            strokeOpacity = if (currentPenType == PenType.WATERCOLOR) currentPenSettings.highlighterAlpha else 1f,
                            pressureSensitivity = currentPenSettings.pressureSensitivity,
                            textureDensity = currentPenSettings.textureDensity,
                            taperFactor = currentPenSettings.fluidTaper,
                            dashStyle = currentPenSettings.dashStyle,
                            dashGapFactor = currentPenSettings.dashGapFactor,
                            waveAmplitude = currentPenSettings.waveAmplitude,
                            waveLength = currentPenSettings.waveLength,
                            isDarkPaper = isDark
                        )
                    }
                }

                if (pageFormat.isBounded) {
                    val safePages = pageCount.coerceAtLeast(1)
                    val totalH = safePages * pageFormat.pageHeight + (safePages - 1) * PageFormat.PAGE_GAP
                    clipRect(
                        left = 0f,
                        top = 0f,
                        right = pageFormat.pageWidth,
                        bottom = totalH
                    ) {
                        drawLiveContent()
                    }
                } else {
                    drawLiveContent()
                }

                // Lazer Kalem izleri: kalem kalktıktan sonra laserFadeDurationSec boyunca pürüzsüz smoothstep alpha ile sönümlenir
                val nowMs = if (laserFrameNowMs > 0L) laserFrameNowMs else System.currentTimeMillis()
                for (trail in ephemeralLasers) {
                    val alpha = if (isLaserActivelyDrawing) {
                        1f
                    } else {
                        val age = (nowMs - trail.releasedAtMs).coerceAtLeast(0L)
                        val progress = (age.toFloat() / trail.fadeDurationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val smooth = progress * progress * (3f - 2f * progress)
                        (1f - smooth).coerceIn(0f, 1f)
                    }
                    drawLaserNeonTrail(trail.points, trail.color, trail.width, alpha, nowMs)
                }
                if (hasActiveStroke && currentPenType == PenType.LASER) {
                    drawLaserNeonTrail(activePoints, currentPenSettings.color, currentPenSettings.strokeWidth, 1f, nowMs)
                    activePoints.lastOrNull()?.let { head ->
                        drawLaserNeonDot(
                            Offset(head.x, head.y),
                            currentPenSettings.color,
                            currentPenSettings.strokeWidth * 0.72f,
                            1f,
                            nowMs
                        )
                    }
                }
                activeLaserDotWorld?.let { dot ->
                    drawLaserNeonDot(dot, currentPenSettings.color, currentPenSettings.strokeWidth, 1f, nowMs)
                }

                // Kement (Lasso) sürükleme/boyutlandırma anında 120 FPS canlı GPU önizlemesi
                if (lassoSelection != null && liveLassoTransform != null) {
                    withTransform({
                        translate(left = liveLassoTransform.dxWorld, top = liveLassoTransform.dyWorld)
                        if (liveLassoTransform.scaleX != 1f || liveLassoTransform.scaleY != 1f) {
                            scale(
                                scaleX = liveLassoTransform.scaleX,
                                scaleY = liveLassoTransform.scaleY,
                                pivot = Offset(liveLassoTransform.pivotX, liveLassoTransform.pivotY)
                            )
                        }
                    }) {
                        if (lassoSelection.strokeIds.isNotEmpty()) {
                            for (stroke in strokes) {
                                if (stroke.id in lassoSelection.strokeIds) {
                                    drawStyledStroke(
                                        stroke = stroke,
                                        visual = cachedVisuals[stroke.id]?.visual,
                                        alphaMultiplier = 0.82f,
                                        isDarkPaper = isDark
                                    )
                                }
                            }
                        }
                        if (lassoSelection.shapeIds.isNotEmpty()) {
                            for (shape in shapes) {
                                if (shape.id in lassoSelection.shapeIds) {
                                    with(ShapeRenderer) { drawNoteShape(shape, 0.82f) }
                                }
                            }
                        }
                    }
                }

                // Aktif Kement (Lasso) poligon veya dikdörtgen önizlemesi
                if (hasLasso) {
                    val lassoPath = Path().apply {
                        moveTo(activeLassoPoints.first().x, activeLassoPoints.first().y)
                        for (i in 1 until activeLassoPoints.size) {
                            lineTo(activeLassoPoints[i].x, activeLassoPoints[i].y)
                        }
                        if (currentLassoShapeMode == com.inknote.app.model.LassoShapeMode.RECTANGLE && activeLassoPoints.size == 4) {
                            close()
                        }
                    }
                    drawPath(
                        path = lassoPath,
                        color = Color(0x1A2563EB)
                    )
                    drawPath(
                        path = lassoPath,
                        color = Color(0xFF2563EB),
                        style = Stroke(
                            width = 2.6f / tf.scale,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(12f / tf.scale, 8f / tf.scale),
                                0f
                            )
                        )
                    )
                }

                // Kement Silgisi (EraserMode.LASSO) yarı saydam kırmızı kesikli döngü önizlemesi
                if (hasEraserLasso) {
                    val eraserLassoPath = Path().apply {
                        moveTo(activeEraserLassoPoints.first().x, activeEraserLassoPoints.first().y)
                        for (i in 1 until activeEraserLassoPoints.size) {
                            lineTo(activeEraserLassoPoints[i].x, activeEraserLassoPoints[i].y)
                        }
                        if (activeEraserLassoPoints.size >= 3) {
                            close()
                        }
                    }
                    drawPath(
                        path = eraserLassoPath,
                        color = Color(0x22DC2626)
                    )
                    drawPath(
                        path = eraserLassoPath,
                        color = Color(0xFFDC2626),
                        style = Stroke(
                            width = 2.6f / tf.scale,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(12f / tf.scale, 8f / tf.scale),
                                0f
                            )
                        )
                    )
                }

                // Silgi imleci (Basınçlı silgi aktifken kalem basıncına göre anlık büyüyüp küçülür)
                eraserCursorWorldPos?.let { cursor ->
                    val pScale = if (eraserPressureSensitive) {
                        (0.35f + eraserCursorPressure.coerceIn(0.05f, 1f) * 1.95f)
                    } else 1f
                    val radius = ((eraserSizePx * pScale) / tf.scale).coerceIn(6f, 180f)
                    drawCircle(color = Color(0x26C62828), radius = radius, center = cursor)
                    drawCircle(
                        color = Color(0x99C62828),
                        radius = radius,
                        center = cursor,
                        style = Stroke(width = 2.5f / tf.scale)
                    )
                }
            }

            // Kalem Ucu Sanal Göstergesi (Stylus Hover Cursor — Samsung Notes & Apple Pencil Hover)
            if (liveHoverPos != null && !hasActiveStroke && !hasEraserCursor) {
                val contrastHalo = if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF1A1D24).copy(alpha = 0.55f)
                val innerContrast = if (isDark) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.90f)
                when {
                    !hoverIsEraserEnd && currentTool == DrawingTool.ERASER &&
                        currentEraserMode == com.inknote.app.model.EraserMode.LASSO -> {
                        val r = 13f
                        drawCircle(color = Color(0x1EDC2626), radius = r, center = liveHoverPos)
                        drawCircle(
                            color = Color(0xCCDC2626),
                            radius = r,
                            center = liveHoverPos,
                            style = Stroke(
                                width = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                            )
                        )
                        drawCircle(color = Color(0xCCDC2626), radius = 2.4f, center = liveHoverPos)
                    }
                    hoverIsEraserEnd || currentTool == DrawingTool.ERASER -> {
                        val r = eraserSizePx.coerceIn(10f, 96f)
                        drawCircle(color = Color(0x1EC62828), radius = r, center = liveHoverPos)
                        drawCircle(
                            color = Color(0xB8C62828),
                            radius = r,
                            center = liveHoverPos,
                            style = Stroke(width = 2.2f)
                        )
                        drawCircle(color = Color(0xB8C62828), radius = 2.5f, center = liveHoverPos)
                    }
                    currentTool == DrawingTool.PEN && currentPenType == PenType.LASER -> {
                        val r = (currentPenSettings.strokeWidth * tf.scale * 0.55f).coerceIn(6f, 22f)
                        drawCircle(color = currentPenSettings.color.copy(alpha = 0.28f), radius = r * 1.65f, center = liveHoverPos)
                        drawCircle(color = currentPenSettings.color.copy(alpha = 0.85f), radius = r, center = liveHoverPos)
                        drawCircle(color = Color.White, radius = (r * 0.42f).coerceAtLeast(2.5f), center = liveHoverPos)
                    }
                    currentTool == DrawingTool.PEN && currentPenType == PenType.HIGHLIGHTER -> {
                        val r = (currentPenSettings.strokeWidth * tf.scale * 0.5f).coerceIn(7f, 44f)
                        drawCircle(
                            color = currentPenSettings.color.copy(alpha = (currentPenSettings.highlighterAlpha * 0.7f).coerceIn(0.18f, 0.45f)),
                            radius = r,
                            center = liveHoverPos
                        )
                        drawCircle(color = contrastHalo, radius = r + 1f, center = liveHoverPos, style = Stroke(width = 1.5f))
                    }
                    currentTool == DrawingTool.PEN -> {
                        val realTipR = (currentPenSettings.strokeWidth * tf.scale * 0.5f).coerceIn(2.6f, 36f)
                        val ringR = realTipR.coerceAtLeast(5.5f)
                        // Dış kontrast halka (her kağıt renginde net görünürlük)
                        drawCircle(color = innerContrast, radius = ringR + 1.8f, center = liveHoverPos, style = Stroke(width = 2.2f))
                        drawCircle(color = contrastHalo, radius = ringR + 0.6f, center = liveHoverPos, style = Stroke(width = 1.4f))
                        // Gerçek mürekkep rengi ve kalınlığı önizlemesi
                        drawCircle(color = currentPenSettings.color.copy(alpha = 0.92f), radius = realTipR, center = liveHoverPos)
                    }
                    else -> {
                        // Şekil / Kement / Metin araçları için ince hedef artısı
                        val arm = 8f
                        drawLine(contrastHalo, Offset(liveHoverPos.x - arm, liveHoverPos.y), Offset(liveHoverPos.x + arm, liveHoverPos.y), strokeWidth = 1.8f)
                        drawLine(contrastHalo, Offset(liveHoverPos.x, liveHoverPos.y - arm), Offset(liveHoverPos.x, liveHoverPos.y + arm), strokeWidth = 1.8f)
                        drawCircle(contrastHalo, radius = 4f, center = liveHoverPos, style = Stroke(width = 1.4f))
                    }
                }
            }
        }
    }
}

private data class CachedStrokeEntry(
    val stroke: DrawingStroke,
    val visual: CachedStrokeVisual,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
)

private data class EphemeralLaserTrail(
    val points: List<StrokePoint>,
    val color: Color,
    val width: Float,
    val releasedAtMs: Long,
    val fadeDurationMs: Long
)

private class CachedPageGpuLayer(
    val layer: GraphicsLayer,
    var recordedVersion: Long = -1L
)

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStudyTape(
    tape: com.inknote.app.model.NoteTape,
    layerOpacity: Float
) {
    val start = Offset(tape.startX, tape.startY)
    val end = Offset(tape.endX, tape.endY)
    if (tape.isRevealed) {
        // Açık mod: cevabı gösteren yarı saydam kesikli şerit
        drawLine(
            color = tape.color.copy(alpha = 0.14f * layerOpacity),
            start = start,
            end = end,
            strokeWidth = tape.thicknessPx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = tape.color.copy(alpha = 0.72f * layerOpacity),
            start = start,
            end = end,
            strokeWidth = 2.6f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )
    } else {
        // Kapalı mod: yumuşak gölgeli + kenar çerçeveli tam kapatıcı çalışma bandı
        drawLine(
            color = Color.Black.copy(alpha = 0.14f * layerOpacity),
            start = Offset(start.x, start.y + 3f),
            end = Offset(end.x, end.y + 3f),
            strokeWidth = tape.thicknessPx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = tape.color.copy(alpha = 0.96f * layerOpacity),
            start = start,
            end = end,
            strokeWidth = tape.thicknessPx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.34f * layerOpacity),
            start = start,
            end = end,
            strokeWidth = (tape.thicknessPx * 0.18f).coerceAtLeast(3f),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 14f), 0f)
        )
    }
}

private const val PAGE_GPU_CACHE_SCALE = 1.5f
private const val MAX_CACHED_GPU_PAGES = 5
private const val MIN_POINT_DISTANCE_SQ = 3.24f
private const val SCRIBBLE_HOLD_DURATION_MS = 250L
private const val SHAPE_HOLD_DURATION_MS = 500L
