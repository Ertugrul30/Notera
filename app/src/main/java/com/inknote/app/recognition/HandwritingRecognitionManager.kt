package com.inknote.app.recognition

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.WritingArea
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.PenType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * ML Kit Türkçe el yazısı modelinin indirilme ve hazırlık durumu.
 */
sealed interface RecognitionModelState {
    data object Idle : RecognitionModelState
    data object Checking : RecognitionModelState
    data object Downloading : RecognitionModelState
    data object Ready : RecognitionModelState
    data class Error(val message: String) : RecognitionModelState
}

/**
 * Google ML Kit Digital Ink Recognition (Türkçe `"tr"`) modelini yöneten ve
 * [DrawingStroke] listelerini tanınmış metne çeviren yönetici sınıf.
 */
class HandwritingRecognitionManager {

    private val remoteModelManager: RemoteModelManager = RemoteModelManager.getInstance()
    private val model: DigitalInkRecognitionModel
    private val initMutex = Mutex()
    private var recognizer: DigitalInkRecognizer? = null

    private val _modelState = MutableStateFlow<RecognitionModelState>(RecognitionModelState.Idle)
    val modelState: StateFlow<RecognitionModelState> = _modelState.asStateFlow()

    init {
        val modelIdentifier = DigitalInkRecognitionModelIdentifier.fromLanguageTag(LANGUAGE_TAG_TR)
            ?: error("Türkçe ('$LANGUAGE_TAG_TR') ML Kit Digital Ink modeli tanımlanamadı.")
        model = DigitalInkRecognitionModel.builder(modelIdentifier).build()
    }

    /**
     * Türkçe el yazısı modelinin cihazda yüklü olup olmadığını kontrol eder;
     * yüklü değilse arka planda indirir ve [DigitalInkRecognizer] istemcisini hazırlar.
     */
    suspend fun ensureModelReady(): Boolean = initMutex.withLock {
        if (recognizer != null && _modelState.value == RecognitionModelState.Ready) {
            return true
        }

        return try {
            _modelState.value = RecognitionModelState.Checking
            val isDownloaded = remoteModelManager.isModelDownloaded(model).await()

            if (!isDownloaded) {
                _modelState.value = RecognitionModelState.Downloading
                val conditions = DownloadConditions.Builder().build()
                remoteModelManager.download(model, conditions).await()
            }

            if (recognizer == null) {
                val options = DigitalInkRecognizerOptions.builder(model).build()
                recognizer = DigitalInkRecognition.getClient(options)
            }

            _modelState.value = RecognitionModelState.Ready
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            _modelState.value = RecognitionModelState.Error(
                e.localizedMessage ?: "Türkçe el yazısı modeli indirilemedi."
            )
            false
        }
    }

    /**
     * Verilen [DrawingStroke] listesini satırlara gruplayarak ML Kit [Ink] formatına dönüştürür ve tanır.
     *
     * Fosforlu kalem ([PenType.HIGHLIGHTER]) ve lazer ([PenType.LASER]) vuruşları otomatik olarak
     * hariç tutulur; yalnızca yazı kalemlerinin (`x`, `y`, `timestamp`) verileri temiz [WritingArea]
     * bağlamı ve kesinlikle artan (monotonik) zaman damgalarıyla aktarılır.
     */
    suspend fun recognizeStrokes(strokes: List<DrawingStroke>): Result<String> {
        val writingStrokes = strokes.filter {
            it.penType != PenType.HIGHLIGHTER &&
                it.penType != PenType.LASER &&
                it.points.isNotEmpty()
        }
        if (writingStrokes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tanınacak el yazısı vuruşu bulunamadı."))
        }

        val ready = ensureModelReady()
        val activeRecognizer = recognizer
        if (!ready || activeRecognizer == null) {
            return Result.failure(IllegalStateException("Türkçe el yazısı modeli henüz hazır değil."))
        }

        return try {
            val lineGroups = groupStrokesIntoLines(writingStrokes)
            val recognizedLines = ArrayList<String>(lineGroups.size)

            for (lineStrokes in lineGroups) {
                val (ink, writingArea) = buildInkWithWritingArea(lineStrokes)
                val context = RecognitionContext.builder()
                    .setPreContext("")
                    .setWritingArea(writingArea)
                    .build()
                val recognitionResult = activeRecognizer.recognize(ink, context).await()
                val bestRaw = recognitionResult.candidates.firstOrNull()?.text.orEmpty()
                val cleaned = postProcessTurkishLine(bestRaw)
                if (cleaned.isNotBlank()) {
                    recognizedLines.add(cleaned)
                }
            }

            val combined = recognizedLines.joinToString("\n").trim()
            if (combined.isBlank()) {
                Result.failure(IllegalStateException("El yazısı metne dönüştürülemedi."))
            } else {
                Result.success(combined)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }

    /**
     * Çok satırlı notlarda kelimelerin birbirine karışmaması için vuruşları
     * dikey örtüşme ve taban çizgisi yakınlığına göre satırlara ayırır.
     *
     * 2 aşamalı çalışır:
     * 1. Ana harf gövdeleri satır kümelerine yerleştirilir.
     * 2. Türkçe nokta/şapka/çengel (`i, İ, ö, ü, ğ, ş, ç`) ve noktalama gibi küçük vuruşlar
     *    yatay ve dikey yakınlığa göre ait oldukları satıra bağlanır.
     */
    private fun groupStrokesIntoLines(strokes: List<DrawingStroke>): List<List<DrawingStroke>> =
        Companion.groupStrokesIntoLines(strokes)

    /**
     * El yazısının sayfa üzerinde tam yazıldığı yerde (X/Y kaymadan) fonta dönüşmesi için
     * vuruşları mekansal kümelere ayırır.
     */
    fun clusterStrokesForInPlaceConversion(strokes: List<DrawingStroke>): List<List<DrawingStroke>> =
        Companion.clusterStrokesForInPlaceConversion(strokes)

    /**
     * [DrawingStroke] listesini ML Kit'in [Ink] ve [WritingArea] yapısına dönüştürür.
     *
     * - Koordinatları grup başlangıcına (pozitif küçük ofset) normalize eder; böylece çok sayfalı
     *   veya aşağı kaydırılmış tuvallerde [WritingArea] her zaman doğru ölçeklenir.
     * - Bazı aktif kalem sürücülerinin ürettiği yinelenen veya geriye giden zaman damgalarını
     *   kesinlikle artan (`strictly increasing`, ms) hale getirir.
     * - Tek noktalı Türkçe harf noktalarını (`i, İ, ö, ü`) korur.
     */
    private fun buildInkWithWritingArea(strokes: List<DrawingStroke>): Pair<Ink, WritingArea> {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (stroke in strokes) {
            for (point in stroke.points) {
                if (point.x < minX) minX = point.x
                if (point.y < minY) minY = point.y
                if (point.x > maxX) maxX = point.x
                if (point.y > maxY) maxY = point.y
            }
        }

        if (!minX.isFinite() || !minY.isFinite()) {
            return Ink.builder().build() to WritingArea(MIN_WRITING_AREA_PX, MIN_WRITING_AREA_PX)
        }

        val rawW = (maxX - minX).coerceAtLeast(1f)
        val rawH = (maxY - minY).coerceAtLeast(1f)
        val pad = max(16f, min(rawH * 0.25f, 48f))
        val areaWidth = (rawW + pad * 2f).coerceAtLeast(MIN_WRITING_AREA_PX)
        val areaHeight = (rawH + pad * 2f).coerceAtLeast(MIN_WRITING_AREA_PX)

        val inkBuilder = Ink.builder()
        var lastTimestampMs = 0L
        var hasAnyPoint = false

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val strokeBuilder = Ink.Stroke.builder()
            var prevX = Float.NaN
            var prevY = Float.NaN
            val isSinglePointStroke = stroke.points.size == 1

            for ((index, point) in stroke.points.withIndex()) {
                val nx = (point.x - minX) + pad
                val ny = (point.y - minY) + pad

                // Çok noktalı vuruşlarda tam üst üste binmiş ardışık noktaları atla,
                // ancak son noktayı ve tek noktalı vuruşları (i/İ/ö/ü noktası) daima koru.
                if (!isSinglePointStroke && index > 0 && index < stroke.points.lastIndex &&
                    nx == prevX && ny == prevY
                ) {
                    continue
                }

                val rawTs = point.timestamp
                val monotonicTs = when {
                    !hasAnyPoint -> rawTs.coerceAtLeast(1L)
                    index == 0 -> {
                        val minNextStrokeTs = lastTimestampMs + INTER_STROKE_GAP_MS
                        if (rawTs >= minNextStrokeTs) rawTs else minNextStrokeTs
                    }
                    rawTs > lastTimestampMs -> rawTs
                    else -> lastTimestampMs + 1L
                }

                strokeBuilder.addPoint(Ink.Point.create(nx, ny, monotonicTs))
                lastTimestampMs = monotonicTs
                hasAnyPoint = true
                prevX = nx
                prevY = ny
            }

            inkBuilder.addStroke(strokeBuilder.build())
        }

        return inkBuilder.build() to WritingArea(areaWidth, areaHeight)
    }

    /**
     * Tanınmış Türkçe satırdaki tipik boşluk ve noktalama artıklarını,
     * geçerli Türkçe karakterleri (`ş, ğ, ı, İ, ö, ü, ç`) bozmadan temizler.
     */
    private fun postProcessTurkishLine(raw: String): String {
        if (raw.isBlank()) return ""
        // 1. Ayrışmış (NFD) Türkçe birleşik karakterleri tekil NFC kod noktalarına birleştir
        var text = Normalizer.normalize(raw, Normalizer.Form.NFC)
        // 2. Fazla yatay boşlukları tek boşluğa indir ve kenarları kırp
        text = MULTI_SPACE_REGEX.replace(text, " ").trim()
        // 3. Noktalama işaretlerinin önündeki gereksiz boşlukları kaldır ("merhaba ," -> "merhaba,")
        text = SPACE_BEFORE_PUNCT_REGEX.replace(text, "$1")
        // 4. Açılış parantez/köşeli parantez sonrasındaki gereksiz boşluğu kaldır ("( metin" -> "(metin")
        text = SPACE_AFTER_OPEN_BRACKET_REGEX.replace(text, "$1")
        // 5. Virgül/noktalı virgül/ünlem/soru işaretinden hemen sonra harf geliyorsa tek boşluk ekle
        //    (3,14 gibi ondalık sayılara veya noktalı kısaltma/URL'lere dokunmaz)
        text = MISSING_SPACE_AFTER_PUNCT_REGEX.replace(text, "$1 $2")
        return text.trim()
    }

    /** ViewModel temizlendiğinde ML Kit tanıyıcı kaynaklarını serbest bırakır. */
    fun close() {
        recognizer?.close()
        recognizer = null
    }

    companion object {
        private const val LANGUAGE_TAG_TR = "tr"
        private const val MIN_WRITING_AREA_PX = 64f
        private const val INTER_STROKE_GAP_MS = 10L
        private val MULTI_SPACE_REGEX = Regex("[ \\t\\u00A0]+")
        private val SPACE_BEFORE_PUNCT_REGEX = Regex("\\s+([,.;:!?\\)\\]])")
        private val SPACE_AFTER_OPEN_BRACKET_REGEX = Regex("([\\(\\[])\\s+")
        private val MISSING_SPACE_AFTER_PUNCT_REGEX = Regex("([,;!?])(\\p{L})")

        private data class StrokeMetrics(
            val stroke: DrawingStroke,
            val left: Float,
            val top: Float,
            val right: Float,
            val bottom: Float
        ) {
            val width: Float get() = (right - left).coerceAtLeast(1f)
            val height: Float get() = (bottom - top).coerceAtLeast(1f)
            val centerX: Float get() = (left + right) * 0.5f
            val centerY: Float get() = (top + bottom) * 0.5f
            val firstTimestamp: Long get() = stroke.points.firstOrNull()?.timestamp ?: 0L
        }

        private class LineCluster(first: StrokeMetrics, firstIsBody: Boolean) {
            val bodyItems = mutableListOf<StrokeMetrics>()
            val smallItems = mutableListOf<StrokeMetrics>()
            val allItems = mutableListOf(first)
            var minX = first.left
            var maxX = first.right
            var minY = first.top
            var maxY = first.bottom
            private var centerYSum = first.centerY
            private var heightSum = first.height
            private var verticalCount = 1

            init {
                if (firstIsBody) bodyItems.add(first) else smallItems.add(first)
            }

            val avgCenterY: Float get() = centerYSum / verticalCount
            val avgHeight: Float get() = (heightSum / verticalCount).coerceAtLeast(14f)

            fun add(m: StrokeMetrics, isBody: Boolean) {
                allItems.add(m)
                if (isBody) bodyItems.add(m) else smallItems.add(m)
                if (m.left < minX) minX = m.left
                if (m.right > maxX) maxX = m.right
                if (isBody) {
                    if (m.top < minY) minY = m.top
                    if (m.bottom > maxY) maxY = m.bottom
                    centerYSum += m.centerY
                    heightSum += m.height
                    verticalCount++
                }
            }
        }

        private class PhraseCluster(
            val lineIndex: Int,
            first: StrokeMetrics,
            firstIsBody: Boolean
        ) {
            val items = mutableListOf(first)
            var minX = first.left
            var maxX = first.right
            var minY = first.top
            var maxY = first.bottom
            private var heightSum = first.height
            private var bodyCount = 1

            val centerX: Float get() = (minX + maxX) * 0.5f
            val avgHeight: Float get() = (heightSum / bodyCount).coerceAtLeast(14f)

            fun add(m: StrokeMetrics, updateVerticalStats: Boolean) {
                items.add(m)
                if (m.left < minX) minX = m.left
                if (m.right > maxX) maxX = m.right
                if (updateVerticalStats) {
                    if (m.top < minY) minY = m.top
                    if (m.bottom > maxY) maxY = m.bottom
                    heightSum += m.height
                    bodyCount++
                }
            }
        }

        private class SpatialCluster(first: PhraseCluster) {
            val phrases = mutableListOf(first)
            val firstLineIndex = first.lineIndex
            var lastLineIndex = first.lineIndex
            val firstLineMinX = first.minX
            var lastLineMinX = first.minX
            var lastLineMaxY = first.maxY
            var minX = first.minX
            var minY = first.minY
            private var heightSum = first.avgHeight

            val avgLineHeight: Float get() = (heightSum / phrases.size).coerceAtLeast(14f)

            fun add(phrase: PhraseCluster) {
                phrases.add(phrase)
                lastLineIndex = phrase.lineIndex
                lastLineMinX = phrase.minX
                lastLineMaxY = phrase.maxY
                if (phrase.minX < minX) minX = phrase.minX
                if (phrase.minY < minY) minY = phrase.minY
                heightSum += phrase.avgHeight
            }
        }

        private fun buildLineClusters(strokes: List<DrawingStroke>): Pair<List<LineCluster>, Float> {
            val metrics = strokes.map { stroke ->
                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY
                for (p in stroke.points) {
                    if (p.x < minX) minX = p.x
                    if (p.y < minY) minY = p.y
                    if (p.x > maxX) maxX = p.x
                    if (p.y > maxY) maxY = p.y
                }
                StrokeMetrics(stroke, minX, minY, maxX, maxY)
            }

            val heights = metrics.map { it.height }.sorted()
            val rawMedianHeight = heights[heights.size / 2].coerceAtLeast(16f)
            val smallStrokeThreshold = (rawMedianHeight * 0.42f).coerceAtLeast(12f)

            val bodyStrokes = ArrayList<StrokeMetrics>(metrics.size)
            val smallStrokes = ArrayList<StrokeMetrics>()
            for (m in metrics) {
                if (m.height < smallStrokeThreshold && m.width < rawMedianHeight * 0.85f) {
                    smallStrokes.add(m)
                } else {
                    bodyStrokes.add(m)
                }
            }

            // Tüm vuruşlar küçükse (ör. sadece noktalama/kısa çizgiler) hepsini gövde olarak ele al
            if (bodyStrokes.isEmpty()) {
                bodyStrokes.addAll(smallStrokes)
                smallStrokes.clear()
            }

            val bodyHeights = bodyStrokes.map { it.height }.sorted()
            val medianHeight = bodyHeights[bodyHeights.size / 2].coerceAtLeast(16f)

            val clusters = mutableListOf<LineCluster>()
            val sortedBody = bodyStrokes.sortedBy { it.centerY }
            for (m in sortedBody) {
                var bestCluster: LineCluster? = null
                var bestDistance = Float.POSITIVE_INFINITY

                for (cluster in clusters) {
                    val overlapTop = max(m.top, cluster.minY)
                    val overlapBottom = min(m.bottom, cluster.maxY)
                    val overlap = (overlapBottom - overlapTop).coerceAtLeast(0f)
                    val minH = min(m.height, (cluster.maxY - cluster.minY).coerceAtLeast(1f))
                    val overlapRatio = overlap / minH
                    val centerDist = abs(m.centerY - cluster.avgCenterY)
                    val maxAllowedCenterDist = max(cluster.avgHeight, medianHeight) * 0.68f

                    if (overlapRatio >= 0.28f || centerDist <= maxAllowedCenterDist) {
                        if (centerDist < bestDistance) {
                            bestDistance = centerDist
                            bestCluster = cluster
                        }
                    }
                }

                if (bestCluster != null) {
                    bestCluster.add(m, isBody = true)
                } else {
                    clusters.add(LineCluster(m, firstIsBody = true))
                }
            }

            // Aşama 2: Türkçe nokta/çengel/şapka gibi küçük vuruşları en yakın satıra bağla
            for (small in smallStrokes) {
                var bestCluster: LineCluster? = null
                var bestScore = Float.POSITIVE_INFINITY

                for (cluster in clusters) {
                    val lineH = max(cluster.avgHeight, medianHeight)
                    val horizGap = when {
                        small.right < cluster.minX -> cluster.minX - small.right
                        small.left > cluster.maxX -> small.left - cluster.maxX
                        else -> 0f
                    }
                    val vertAbove = (cluster.minY - small.bottom).coerceAtLeast(0f)
                    val vertBelow = (small.top - cluster.maxY).coerceAtLeast(0f)
                    val vertGap = max(vertAbove, vertBelow)

                    val withinHoriz = horizGap <= lineH * 1.6f
                    val withinVert = vertAbove <= lineH * 1.05f && vertBelow <= lineH * 0.85f

                    if (withinHoriz && withinVert) {
                        val score = vertGap * 1.5f + horizGap * 0.5f + abs(small.centerY - cluster.avgCenterY) * 0.25f
                        if (score < bestScore) {
                            bestScore = score
                            bestCluster = cluster
                        }
                    }
                }

                if (bestCluster != null) {
                    bestCluster.add(small, isBody = false)
                } else {
                    clusters.add(LineCluster(small, firstIsBody = false))
                }
            }

            return clusters.sortedBy { it.avgCenterY } to medianHeight
        }

        internal fun groupStrokesIntoLines(strokes: List<DrawingStroke>): List<List<DrawingStroke>> {
            if (strokes.size <= 1) return listOf(strokes)
            val (sortedLines, _) = buildLineClusters(strokes)
            return sortedLines.map { cluster ->
                cluster.allItems
                    .sortedWith(compareBy<StrokeMetrics> { it.firstTimestamp }.thenBy { it.left })
                    .map { it.stroke }
            }
        }

        /**
         * El yazısını sayfa üzerinde tam yazıldığı yerde (X/Y kaymadan) fonta dönüştürmek için
         * vuruşları mekansal kümelere ayırır:
         * 1. Önce 2 aşamalı satır + Türkçe nokta/diakritik (`i, İ, ö, ü, ğ, ş, ç`) gruplaması yapılır.
         * 2. Aynı satır içinde belirgin yatay boşluk (`max(120f, medianHeight * 3.0f)`) varsa ayrı
         *    kelime/bölge kümelerine bölünür; nokta/diakritikler ebeveyn kelimelerine bağlı kalır.
         * 3. Ardışık iki satır YALNIZCA dikey olarak yakın (`verticalGap <= medianHeight * 1.4f`)
         *    VE sola hizalı (`abs(line2.minX - line1.minX) <= max(48f, medianHeight * 1.2f)`) ise
         *    tek çok-satırlı blokta birleştirilir; aksi halde her biri kendi X/Y konumunda ayrı
         *    bir [com.inknote.app.model.ConvertedTextBlock] olarak dönüştürülür.
         */
        fun clusterStrokesForInPlaceConversion(strokes: List<DrawingStroke>): List<List<DrawingStroke>> {
            val writingStrokes = strokes.filter {
                it.penType != PenType.HIGHLIGHTER &&
                    it.penType != PenType.LASER &&
                    it.points.isNotEmpty()
            }
            if (writingStrokes.isEmpty()) return emptyList()
            if (writingStrokes.size == 1) return listOf(writingStrokes)

            // Farklı katmanlardaki vuruşları tek metin bloğunda birleştirme
            val strokesByLayer = LinkedHashMap<String, MutableList<DrawingStroke>>()
            for (s in writingStrokes) {
                strokesByLayer.getOrPut(s.layerId) { mutableListOf() }.add(s)
            }

            val allSpatialClusters = mutableListOf<SpatialCluster>()

            for (layerStrokes in strokesByLayer.values) {
                if (layerStrokes.size == 1) {
                    val s = layerStrokes.first()
                    var minX = Float.POSITIVE_INFINITY
                    var minY = Float.POSITIVE_INFINITY
                    var maxX = Float.NEGATIVE_INFINITY
                    var maxY = Float.NEGATIVE_INFINITY
                    for (p in s.points) {
                        if (p.x < minX) minX = p.x
                        if (p.y < minY) minY = p.y
                        if (p.x > maxX) maxX = p.x
                        if (p.y > maxY) maxY = p.y
                    }
                    val metric = StrokeMetrics(s, minX, minY, maxX, maxY)
                    allSpatialClusters.add(SpatialCluster(PhraseCluster(0, metric, firstIsBody = true)))
                    continue
                }

                val (sortedLines, medianHeight) = buildLineClusters(layerStrokes)
                val horizontalSplitGap = max(120f, medianHeight * 3.0f)
                val verticalMergeMaxGap = medianHeight * 1.4f
                val leftAlignTolerance = max(48f, medianHeight * 1.2f)

                val layerSpatialClusters = mutableListOf<SpatialCluster>()

                for ((lineIndex, line) in sortedLines.withIndex()) {
                    val phrasesInLine = mutableListOf<PhraseCluster>()
                    val bodySorted = line.bodyItems.sortedBy { it.left }

                    if (bodySorted.isNotEmpty()) {
                        var currentPhrase = PhraseCluster(lineIndex, bodySorted.first(), firstIsBody = true)
                        phrasesInLine.add(currentPhrase)
                        for (i in 1 until bodySorted.size) {
                            val m = bodySorted[i]
                            if (m.left - currentPhrase.maxX > horizontalSplitGap) {
                                currentPhrase = PhraseCluster(lineIndex, m, firstIsBody = true)
                                phrasesInLine.add(currentPhrase)
                            } else {
                                currentPhrase.add(m, updateVerticalStats = true)
                            }
                        }

                        // Türkçe nokta/şapka/çengel vuruşlarını aynı satırdaki en yakın yatay kelimeye bağla
                        for (small in line.smallItems) {
                            var bestPhrase = phrasesInLine.first()
                            var bestHorizGap = Float.POSITIVE_INFINITY
                            var bestCenterDist = Float.POSITIVE_INFINITY
                            for (phrase in phrasesInLine) {
                                val horizGap = when {
                                    small.right < phrase.minX -> phrase.minX - small.right
                                    small.left > phrase.maxX -> small.left - phrase.maxX
                                    else -> 0f
                                }
                                val centerDist = abs(small.centerX - phrase.centerX)
                                if (horizGap < bestHorizGap ||
                                    (horizGap == bestHorizGap && centerDist < bestCenterDist)
                                ) {
                                    bestHorizGap = horizGap
                                    bestCenterDist = centerDist
                                    bestPhrase = phrase
                                }
                            }
                            bestPhrase.add(small, updateVerticalStats = false)
                        }
                    } else if (line.smallItems.isNotEmpty()) {
                        val smallSorted = line.smallItems.sortedBy { it.left }
                        var currentPhrase = PhraseCluster(lineIndex, smallSorted.first(), firstIsBody = false)
                        phrasesInLine.add(currentPhrase)
                        for (i in 1 until smallSorted.size) {
                            val m = smallSorted[i]
                            if (m.left - currentPhrase.maxX > horizontalSplitGap) {
                                currentPhrase = PhraseCluster(lineIndex, m, firstIsBody = false)
                                phrasesInLine.add(currentPhrase)
                            } else {
                                currentPhrase.add(m, updateVerticalStats = true)
                            }
                        }
                    }

                    // Ardışık satırları yalnızca dikey yakın + sola hizalıysa tek blokta birleştir
                    for (phrase in phrasesInLine) {
                        var bestTarget: SpatialCluster? = null
                        var bestAlignDiff = Float.POSITIVE_INFINITY

                        for (candidate in layerSpatialClusters) {
                            if (candidate.lastLineIndex != lineIndex - 1) continue
                            val verticalGap = phrase.minY - candidate.lastLineMaxY
                            val alignDiffLast = abs(phrase.minX - candidate.lastLineMinX)
                            val alignDiffFirst = abs(phrase.minX - candidate.firstLineMinX)
                            if (verticalGap <= verticalMergeMaxGap &&
                                alignDiffLast <= leftAlignTolerance &&
                                alignDiffFirst <= leftAlignTolerance
                            ) {
                                if (alignDiffLast < bestAlignDiff) {
                                    bestAlignDiff = alignDiffLast
                                    bestTarget = candidate
                                }
                            }
                        }

                        if (bestTarget != null) {
                            bestTarget.add(phrase)
                        } else {
                            layerSpatialClusters.add(SpatialCluster(phrase))
                        }
                    }
                }

                allSpatialClusters.addAll(layerSpatialClusters)
            }

            return allSpatialClusters
                .sortedWith(
                    compareBy<SpatialCluster> { it.firstLineIndex }
                        .thenBy { it.minX }
                        .thenBy { it.minY }
                )
                .map { spatial ->
                    spatial.phrases.flatMap { phrase ->
                        phrase.items
                            .sortedWith(compareBy<StrokeMetrics> { it.firstTimestamp }.thenBy { it.left })
                            .map { it.stroke }
                    }
                }
        }
    }
}
