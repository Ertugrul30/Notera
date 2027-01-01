package com.inknote.app.data.serializer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.inknote.app.model.AudioRecordingItem
import com.inknote.app.model.CanvasLayer
import com.inknote.app.model.ConvertedTextBlock
import com.inknote.app.model.DashStyle
import com.inknote.app.model.DrawingStroke
import com.inknote.app.model.NoteImage
import com.inknote.app.model.NoteShape
import com.inknote.app.model.NoteSticker
import com.inknote.app.model.NoteTape
import com.inknote.app.model.PageBackgroundImage
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StickerType
import com.inknote.app.model.StrokePoint
import com.inknote.app.util.runCatchingLogged
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Tuvaldeki [DrawingStroke], [ConvertedTextBlock], [CanvasLayer], [PageBackgroundImage],
 * [NoteImage], [NoteShape], [NoteSticker] ve [NoteTape] listelerini Room için JSON'a çeviren
 * ve büyük vuruş listelerini şeffaf biçimde GZIP (`GZ1:`) ile sıkıştıran serileştirici.
 */
object NoteContentSerializer {

    private const val TAG = "NoteContentSerializer"
    private const val GZIP_PREFIX = "GZ1:"
    private const val GZIP_MIN_CHARS = 2048

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    internal fun compressIfBeneficial(rawJson: String): String {
        if (rawJson.length < GZIP_MIN_CHARS) return rawJson
        return runCatchingLogged(TAG, "GZIP sıkıştırma") {
            val out = ByteArrayOutputStream()
            GZIPOutputStream(out).use { gz ->
                gz.write(rawJson.toByteArray(Charsets.UTF_8))
            }
            val encoded = GZIP_PREFIX + Base64.getEncoder().encodeToString(out.toByteArray())
            if (encoded.length < rawJson.length) encoded else rawJson
        }.getOrDefault(rawJson)
    }

    internal fun decompressIfNeeded(stored: String): String {
        if (!stored.startsWith(GZIP_PREFIX)) return stored
        return runCatchingLogged(TAG, "GZIP açma") {
            val compressed = Base64.getDecoder().decode(stored.substring(GZIP_PREFIX.length))
            GZIPInputStream(ByteArrayInputStream(compressed)).use { gz ->
                gz.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrDefault("[]")
    }

    fun encodeStrokes(strokes: List<DrawingStroke>): String {
        if (strokes.isEmpty()) return "[]"
        val raw = json.encodeToString(
            strokes.map { stroke ->
                DrawingStrokeDto(
                    id = stroke.id,
                    points = stroke.points.map { p ->
                        StrokePointDto(p.x, p.y, p.timestamp, p.pressure)
                    },
                    colorArgb = stroke.color.toArgb(),
                    strokeWidth = stroke.strokeWidth,
                    isEraser = stroke.isEraser,
                    penType = stroke.penType.name,
                    layerId = stroke.layerId,
                    audioTimestampMs = stroke.audioTimestampMs,
                    audioFilePath = stroke.audioFilePath,
                    opacity = stroke.opacity,
                    isRoundCap = stroke.isRoundCap,
                    pressureSensitivity = stroke.pressureSensitivity,
                    textureDensity = stroke.textureDensity,
                    taperFactor = stroke.taperFactor,
                    dashStyle = stroke.dashStyle.name,
                    dashGapFactor = stroke.dashGapFactor,
                    waveAmplitude = stroke.waveAmplitude,
                    waveLength = stroke.waveLength
                )
            }
        )
        return compressIfBeneficial(raw)
    }

    fun decodeStrokes(rawJson: String): List<DrawingStroke> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        val unpacked = decompressIfNeeded(rawJson)
        if (unpacked.isBlank() || unpacked == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeStrokes") {
            json.decodeFromString<List<DrawingStrokeDto>>(unpacked).map { dto ->
                DrawingStroke(
                    id = dto.id,
                    points = dto.points.map { p ->
                        StrokePoint(p.x, p.y, p.timestamp, p.pressure)
                    },
                    color = Color(dto.colorArgb),
                    strokeWidth = dto.strokeWidth,
                    isEraser = dto.isEraser,
                    penType = runCatching { PenType.valueOf(dto.penType) }.getOrDefault(PenType.BALLPOINT),
                    layerId = dto.layerId,
                    audioTimestampMs = dto.audioTimestampMs,
                    audioFilePath = dto.audioFilePath,
                    opacity = dto.opacity,
                    isRoundCap = dto.isRoundCap,
                    pressureSensitivity = dto.pressureSensitivity,
                    textureDensity = dto.textureDensity,
                    taperFactor = dto.taperFactor,
                    dashStyle = runCatching { DashStyle.valueOf(dto.dashStyle) }.getOrDefault(DashStyle.DASHED),
                    dashGapFactor = dto.dashGapFactor,
                    waveAmplitude = dto.waveAmplitude,
                    waveLength = dto.waveLength
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeTapes(tapes: List<NoteTape>): String {
        if (tapes.isEmpty()) return "[]"
        return json.encodeToString(
            tapes.map { t ->
                NoteTapeDto(
                    id = t.id,
                    startX = t.startX,
                    startY = t.startY,
                    endX = t.endX,
                    endY = t.endY,
                    thicknessPx = t.thicknessPx,
                    colorArgb = t.color.toArgb(),
                    isRevealed = t.isRevealed,
                    layerId = t.layerId
                )
            }
        )
    }

    fun decodeTapes(rawJson: String): List<NoteTape> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeTapes") {
            json.decodeFromString<List<NoteTapeDto>>(rawJson).map { dto ->
                NoteTape(
                    id = dto.id,
                    startX = dto.startX,
                    startY = dto.startY,
                    endX = dto.endX,
                    endY = dto.endY,
                    thicknessPx = dto.thicknessPx,
                    color = Color(dto.colorArgb),
                    isRevealed = dto.isRevealed,
                    layerId = dto.layerId
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeTextBlocks(blocks: List<ConvertedTextBlock>): String {
        if (blocks.isEmpty()) return "[]"
        return json.encodeToString(
            blocks.map { block ->
                ConvertedTextBlockDto(
                    id = block.id,
                    text = block.text,
                    x = block.x,
                    y = block.y,
                    fontSize = block.fontSize,
                    fontFamilyName = block.fontFamilyName,
                    colorArgb = block.color.toArgb(),
                    boxWidth = block.boxWidth,
                    rotationDegrees = block.rotationDegrees,
                    layerId = block.layerId,
                    audioTimestampMs = block.audioTimestampMs,
                    audioFilePath = block.audioFilePath,
                    erasedSegments = block.erasedSegments.map {
                        TextEraseSegmentDto(it.fromX, it.fromY, it.toX, it.toY, it.radius)
                    }
                )
            }
        )
    }

    fun decodeTextBlocks(rawJson: String): List<ConvertedTextBlock> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeTextBlocks") {
            json.decodeFromString<List<ConvertedTextBlockDto>>(rawJson).map { dto ->
                ConvertedTextBlock(
                    id = dto.id,
                    text = dto.text,
                    x = dto.x,
                    y = dto.y,
                    fontSize = dto.fontSize,
                    fontFamilyName = dto.fontFamilyName,
                    color = Color(dto.colorArgb),
                    boxWidth = dto.boxWidth,
                    rotationDegrees = dto.rotationDegrees,
                    layerId = dto.layerId,
                    audioTimestampMs = dto.audioTimestampMs,
                    audioFilePath = dto.audioFilePath,
                    erasedSegments = dto.erasedSegments.map {
                        com.inknote.app.model.TextEraseSegment(it.fromX, it.fromY, it.toX, it.toY, it.radius)
                    }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeLayers(layers: List<CanvasLayer>): String {
        if (layers.isEmpty()) return "[]"
        return json.encodeToString(
            layers.map { l ->
                CanvasLayerDto(
                    id = l.id,
                    name = l.name,
                    isVisible = l.isVisible,
                    opacity = l.opacity,
                    isLocked = l.isLocked,
                    orderIndex = l.orderIndex,
                    isDocumentBackground = l.isDocumentBackground
                )
            }
        )
    }

    fun decodeLayers(rawJson: String): List<CanvasLayer> {
        if (rawJson.isBlank() || rawJson == "[]") return listOf(CanvasLayer.defaultLayer())
        val decoded = runCatchingLogged(TAG, "decodeLayers") {
            json.decodeFromString<List<CanvasLayerDto>>(rawJson).map { dto ->
                CanvasLayer(
                    id = dto.id,
                    name = dto.name,
                    isVisible = dto.isVisible,
                    opacity = dto.opacity.coerceIn(0.1f, 1.0f),
                    isLocked = dto.isLocked,
                    orderIndex = dto.orderIndex,
                    isDocumentBackground = dto.isDocumentBackground
                )
            }
        }.getOrDefault(emptyList())
        return if (decoded.isEmpty()) listOf(CanvasLayer.defaultLayer()) else decoded
    }

    fun encodeBackgroundImages(images: List<PageBackgroundImage>): String {
        if (images.isEmpty()) return "[]"
        return json.encodeToString(images.map { PageBackgroundImageDto(it.pageIndex, it.imagePath) })
    }

    fun decodeBackgroundImages(rawJson: String): List<PageBackgroundImage> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeBackgroundImages") {
            json.decodeFromString<List<PageBackgroundImageDto>>(rawJson).map {
                PageBackgroundImage(it.pageIndex, it.imagePath)
            }
        }.getOrDefault(emptyList())
    }

    fun encodeImages(images: List<NoteImage>): String {
        if (images.isEmpty()) return "[]"
        return json.encodeToString(
            images.map { img ->
                NoteImageDto(
                    id = img.id,
                    filePath = img.filePath,
                    centerX = img.centerX,
                    centerY = img.centerY,
                    width = img.width,
                    height = img.height,
                    rotationDegrees = img.rotationDegrees,
                    layerId = img.layerId,
                    isLocked = img.isLocked,
                    lockedAtTimestampMs = img.lockedAtTimestampMs
                )
            }
        )
    }

    fun decodeImages(rawJson: String): List<NoteImage> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeImages") {
            json.decodeFromString<List<NoteImageDto>>(rawJson).mapNotNull { dto ->
                if (dto.filePath.isBlank()) return@mapNotNull null
                NoteImage(
                    id = dto.id,
                    filePath = dto.filePath,
                    centerX = dto.centerX,
                    centerY = dto.centerY,
                    width = dto.width.coerceAtLeast(80f),
                    height = dto.height.coerceAtLeast(80f),
                    rotationDegrees = dto.rotationDegrees,
                    layerId = dto.layerId,
                    isLocked = dto.isLocked,
                    lockedAtTimestampMs = dto.lockedAtTimestampMs
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeShapes(shapes: List<NoteShape>): String {
        if (shapes.isEmpty()) return "[]"
        return json.encodeToString(
            shapes.map { s ->
                NoteShapeDto(
                    id = s.id,
                    type = s.type.name,
                    startX = s.startX,
                    startY = s.startY,
                    endX = s.endX,
                    endY = s.endY,
                    colorArgb = s.color.toArgb(),
                    strokeWidth = s.strokeWidth,
                    isDashed = s.isDashed,
                    isFilled = s.isFilled,
                    fillAlpha = s.fillAlpha,
                    rotationDegrees = s.rotationDegrees,
                    layerId = s.layerId
                )
            }
        )
    }

    fun decodeShapes(rawJson: String): List<NoteShape> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeShapes") {
            json.decodeFromString<List<NoteShapeDto>>(rawJson).map { dto ->
                NoteShape(
                    id = dto.id,
                    type = runCatching { ShapeType.valueOf(dto.type) }.getOrDefault(ShapeType.RECTANGLE),
                    startX = dto.startX,
                    startY = dto.startY,
                    endX = dto.endX,
                    endY = dto.endY,
                    color = Color(dto.colorArgb),
                    strokeWidth = dto.strokeWidth,
                    isDashed = dto.isDashed,
                    isFilled = dto.isFilled,
                    fillAlpha = dto.fillAlpha,
                    rotationDegrees = dto.rotationDegrees,
                    layerId = dto.layerId
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeStickers(stickers: List<NoteSticker>): String {
        if (stickers.isEmpty()) return "[]"
        return json.encodeToString(
            stickers.map { st ->
                NoteStickerDto(
                    id = st.id,
                    type = st.type.name,
                    centerX = st.centerX,
                    centerY = st.centerY,
                    width = st.width,
                    height = st.height,
                    rotationDegrees = st.rotationDegrees,
                    colorArgb = st.color.toArgb(),
                    customImagePath = st.customImagePath,
                    layerId = st.layerId
                )
            }
        )
    }

    fun decodeStickers(rawJson: String): List<NoteSticker> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeStickers") {
            json.decodeFromString<List<NoteStickerDto>>(rawJson).map { dto ->
                val type = runCatching { StickerType.valueOf(dto.type) }.getOrDefault(StickerType.STAR)
                NoteSticker(
                    id = dto.id,
                    type = type,
                    centerX = dto.centerX,
                    centerY = dto.centerY,
                    width = dto.width.coerceAtLeast(60f),
                    height = dto.height.coerceAtLeast(60f),
                    rotationDegrees = dto.rotationDegrees,
                    color = Color(dto.colorArgb),
                    customImagePath = dto.customImagePath,
                    layerId = dto.layerId
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAudioRecordings(items: List<AudioRecordingItem>): String {
        if (items.isEmpty()) return "[]"
        return json.encodeToString(
            items.map { AudioRecordingDto(it.id, it.title, it.filePath, it.durationMs, it.createdAt) }
        )
    }

    fun decodeAudioRecordings(rawJson: String): List<AudioRecordingItem> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatchingLogged(TAG, "decodeAudioRecordings") {
            json.decodeFromString<List<AudioRecordingDto>>(rawJson).map {
                AudioRecordingItem(it.id, it.title, it.filePath, it.durationMs, it.createdAt)
            }
        }.getOrDefault(emptyList())
    }
}

@Serializable
private data class NoteShapeDto(
    val id: String,
    val type: String,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val colorArgb: Int,
    val strokeWidth: Float = 5f,
    val isDashed: Boolean = false,
    val isFilled: Boolean = false,
    val fillAlpha: Float = 0.20f,
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val isLocked: Boolean = false
)

@Serializable
private data class NoteStickerDto(
    val id: String,
    val type: String,
    val centerX: Float,
    val centerY: Float,
    val width: Float = 160f,
    val height: Float = 160f,
    val rotationDegrees: Float = 0f,
    val colorArgb: Int,
    val customImagePath: String? = null,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
)

@Serializable
private data class AudioRecordingDto(
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = 0L
)

@Serializable
private data class StrokePointDto(
    val x: Float,
    val y: Float,
    val timestamp: Long,
    val pressure: Float = 1.0f
)

@Serializable
private data class DrawingStrokeDto(
    val id: String,
    val points: List<StrokePointDto>,
    val colorArgb: Int,
    val strokeWidth: Float,
    val isEraser: Boolean = false,
    val penType: String = PenType.BALLPOINT.name,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val audioTimestampMs: Long? = null,
    val audioFilePath: String? = null,
    val opacity: Float = 1f,
    val isRoundCap: Boolean = true,
    val pressureSensitivity: Float = 0.65f,
    val textureDensity: Float = 0.65f,
    val taperFactor: Float = 0.70f,
    val dashStyle: String = DashStyle.DASHED.name,
    val dashGapFactor: Float = 1.0f,
    val waveAmplitude: Float = 1.0f,
    val waveLength: Float = 1.0f
)

@Serializable
private data class TextEraseSegmentDto(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val radius: Float
)

@Serializable
private data class ConvertedTextBlockDto(
    val id: String,
    val text: String,
    val x: Float,
    val y: Float,
    val fontSize: Float,
    val fontFamilyName: String,
    val colorArgb: Int,
    val boxWidth: Float = 0f,
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val audioTimestampMs: Long? = null,
    val audioFilePath: String? = null,
    val erasedSegments: List<TextEraseSegmentDto> = emptyList()
)

@Serializable
private data class CanvasLayerDto(
    val id: String,
    val name: String,
    val isVisible: Boolean = true,
    val opacity: Float = 1.0f,
    val isLocked: Boolean = false,
    val orderIndex: Int = 0,
    val isDocumentBackground: Boolean = false
)

@Serializable
private data class PageBackgroundImageDto(
    val pageIndex: Int,
    val imagePath: String
)

@Serializable
private data class NoteImageDto(
    val id: String,
    val filePath: String = "",
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val width: Float = 240f,
    val height: Float = 240f,
    val rotationDegrees: Float = 0f,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
    val isLocked: Boolean = false,
    val lockedAtTimestampMs: Long = 0L
)

@Serializable
private data class NoteTapeDto(
    val id: String,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val thicknessPx: Float = 44f,
    val colorArgb: Int,
    val isRevealed: Boolean = false,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
)
