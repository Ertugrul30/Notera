package com.inknote.app.export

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
import com.inknote.app.model.PageFormat
import com.inknote.app.model.PaperSpacing
import com.inknote.app.model.PaperStyle
import com.inknote.app.model.PaperTheme
import com.inknote.app.model.PenType
import com.inknote.app.model.ShapeType
import com.inknote.app.model.StickerType
import com.inknote.app.model.StrokePoint
import com.inknote.app.model.TextEraseSegment
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Versioned, human-readable open note format (`.ink.json`).
 *
 * The format is intentionally independent from Room and internal serializers:
 * colors are plain ARGB integers, enums are stable uppercase names, and every
 * element collection is a normal JSON array. Unknown or invalid enum values
 * fall back to safe defaults on import so future Notera versions can add values
 * without breaking older readers.
 *
 * Media entries (images, audio recordings, background scans) are stored as
 * file path references because binary payloads are not embedded in v1.
 */
object OpenNoteFormat {
    const val FORMAT_ID = "notera.open.note"
    const val SCHEMA_VERSION = 1
    const val FILE_EXTENSION = ".ink.json"
    const val MIME_TYPE = "application/json"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Serializable
    data class OpenNoteDocument(
        val format: String = FORMAT_ID,
        val version: Int = SCHEMA_VERSION,
        val note: OpenNote
    ) {
        fun toPrettyJson(): String = json.encodeToString(this)
    }

    @Serializable
    data class OpenNote(
        val title: String,
        val pageFormat: String = PageFormat.A4_PORTRAIT.name,
        val pageCount: Int = 1,
        val paperStyle: String = PaperStyle.BLANK.name,
        val paperTheme: String = PaperTheme.CLASSIC_WHITE.name,
        val paperSpacing: String = PaperSpacing.MEDIUM.name,
        val customLineSpacingDp: Float = PaperSpacing.MEDIUM.spacingDp.value,
        val showMarginLine: Boolean = true,
        val sourceCanvasWidth: Float = 1190f,
        val sourceCanvasHeight: Float = 1684f,
        val sourceDensity: Float = 2.5f,
        val layers: List<OpenLayer> = emptyList(),
        val strokes: List<OpenStroke> = emptyList(),
        val textBlocks: List<OpenTextBlock> = emptyList(),
        val images: List<OpenImage> = emptyList(),
        val shapes: List<OpenShape> = emptyList(),
        val stickers: List<OpenSticker> = emptyList(),
        val tapes: List<OpenTape> = emptyList(),
        val backgroundImages: List<OpenBackgroundImage> = emptyList(),
        val audioRecordings: List<OpenAudioRecording> = emptyList(),
        val audioFilePath: String? = null
    )

    @Serializable
    data class OpenLayer(
        val id: String,
        val name: String,
        val isVisible: Boolean = true,
        val opacity: Float = 1f,
        val isLocked: Boolean = false,
        val orderIndex: Int = 0,
        val isDocumentBackground: Boolean = false
    )

    @Serializable
    data class OpenStroke(
        val id: String,
        val points: List<OpenStrokePoint>,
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
    data class OpenStrokePoint(
        val x: Float,
        val y: Float,
        val timestamp: Long,
        val pressure: Float = 1.0f
    )

    @Serializable
    data class OpenTextBlock(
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
        val erasedSegments: List<OpenTextEraseSegment> = emptyList()
    )

    @Serializable
    data class OpenTextEraseSegment(
        val fromX: Float,
        val fromY: Float,
        val toX: Float,
        val toY: Float,
        val radius: Float
    )

    @Serializable
    data class OpenImage(
        val id: String,
        val filePath: String,
        val centerX: Float,
        val centerY: Float,
        val width: Float,
        val height: Float,
        val rotationDegrees: Float = 0f,
        val layerId: String = CanvasLayer.DEFAULT_LAYER_ID,
        val isLocked: Boolean = false,
        val lockedAtTimestampMs: Long = 0L
    )

    @Serializable
    data class OpenShape(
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
        val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
    )

    @Serializable
    data class OpenSticker(
        val id: String,
        val type: String,
        val centerX: Float,
        val centerY: Float,
        val width: Float = 156f,
        val height: Float = 156f,
        val rotationDegrees: Float = 0f,
        val colorArgb: Int,
        val customImagePath: String? = null,
        val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
    )

    @Serializable
    data class OpenTape(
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

    @Serializable
    data class OpenBackgroundImage(
        val pageIndex: Int,
        val imagePath: String
    )

    @Serializable
    data class OpenAudioRecording(
        val id: String,
        val title: String,
        val filePath: String,
        val durationMs: Long = 0L,
        val createdAt: Long = 0L
    )

    data class OpenNoteImportData(
        val title: String,
        val pageFormat: PageFormat,
        val pageCount: Int,
        val paperStyle: PaperStyle,
        val paperTheme: PaperTheme,
        val paperSpacing: PaperSpacing,
        val customLineSpacingDp: Float,
        val showMarginLine: Boolean,
        val sourceCanvasWidth: Float,
        val sourceCanvasHeight: Float,
        val sourceDensity: Float,
        val layers: List<CanvasLayer>,
        val strokes: List<DrawingStroke>,
        val textBlocks: List<ConvertedTextBlock>,
        val images: List<NoteImage>,
        val shapes: List<NoteShape>,
        val stickers: List<NoteSticker>,
        val tapes: List<NoteTape>,
        val backgroundImages: List<PageBackgroundImage>,
        val audioRecordings: List<AudioRecordingItem>,
        val audioFilePath: String?
    )

    fun encodeJson(
        title: String,
        pageFormat: PageFormat,
        pageCount: Int,
        paperStyle: PaperStyle,
        paperTheme: PaperTheme,
        paperSpacing: PaperSpacing,
        customLineSpacingDp: Float,
        showMarginLine: Boolean,
        sourceCanvasWidth: Float,
        sourceCanvasHeight: Float,
        sourceDensity: Float,
        layers: List<CanvasLayer>,
        strokes: List<DrawingStroke>,
        textBlocks: List<ConvertedTextBlock>,
        images: List<NoteImage>,
        shapes: List<NoteShape>,
        stickers: List<NoteSticker>,
        tapes: List<NoteTape>,
        backgroundImages: List<PageBackgroundImage>,
        audioRecordings: List<AudioRecordingItem>,
        audioFilePath: String?
    ): String {
        val document = OpenNoteDocument(
            note = OpenNote(
                title = title,
                pageFormat = pageFormat.name,
                pageCount = pageCount.coerceAtLeast(1),
                paperStyle = paperStyle.name,
                paperTheme = paperTheme.name,
                paperSpacing = paperSpacing.name,
                customLineSpacingDp = customLineSpacingDp,
                showMarginLine = showMarginLine,
                sourceCanvasWidth = sourceCanvasWidth,
                sourceCanvasHeight = sourceCanvasHeight,
                sourceDensity = sourceDensity,
                layers = layers.map { layer ->
                    OpenLayer(
                        id = layer.id,
                        name = layer.name,
                        isVisible = layer.isVisible,
                        opacity = layer.opacity,
                        isLocked = layer.isLocked,
                        orderIndex = layer.orderIndex,
                        isDocumentBackground = layer.isDocumentBackground
                    )
                },
                strokes = strokes.map { stroke ->
                    OpenStroke(
                        id = stroke.id,
                        points = stroke.points.map { point ->
                            OpenStrokePoint(point.x, point.y, point.timestamp, point.pressure)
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
                },
                textBlocks = textBlocks.map { block ->
                    OpenTextBlock(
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
                            OpenTextEraseSegment(it.fromX, it.fromY, it.toX, it.toY, it.radius)
                        }
                    )
                },
                images = images.map { image ->
                    OpenImage(
                        id = image.id,
                        filePath = image.filePath,
                        centerX = image.centerX,
                        centerY = image.centerY,
                        width = image.width,
                        height = image.height,
                        rotationDegrees = image.rotationDegrees,
                        layerId = image.layerId,
                        isLocked = image.isLocked,
                        lockedAtTimestampMs = image.lockedAtTimestampMs
                    )
                },
                shapes = shapes.map { shape ->
                    OpenShape(
                        id = shape.id,
                        type = shape.type.name,
                        startX = shape.startX,
                        startY = shape.startY,
                        endX = shape.endX,
                        endY = shape.endY,
                        colorArgb = shape.color.toArgb(),
                        strokeWidth = shape.strokeWidth,
                        isDashed = shape.isDashed,
                        isFilled = shape.isFilled,
                        fillAlpha = shape.fillAlpha,
                        rotationDegrees = shape.rotationDegrees,
                        layerId = shape.layerId
                    )
                },
                stickers = stickers.map { sticker ->
                    OpenSticker(
                        id = sticker.id,
                        type = sticker.type.name,
                        centerX = sticker.centerX,
                        centerY = sticker.centerY,
                        width = sticker.width,
                        height = sticker.height,
                        rotationDegrees = sticker.rotationDegrees,
                        colorArgb = sticker.color.toArgb(),
                        customImagePath = sticker.customImagePath,
                        layerId = sticker.layerId
                    )
                },
                tapes = tapes.map { tape ->
                    OpenTape(
                        id = tape.id,
                        startX = tape.startX,
                        startY = tape.startY,
                        endX = tape.endX,
                        endY = tape.endY,
                        thicknessPx = tape.thicknessPx,
                        colorArgb = tape.color.toArgb(),
                        isRevealed = tape.isRevealed,
                        layerId = tape.layerId
                    )
                },
                backgroundImages = backgroundImages.map { bg ->
                    OpenBackgroundImage(bg.pageIndex, bg.imagePath)
                },
                audioRecordings = audioRecordings.map { audio ->
                    OpenAudioRecording(audio.id, audio.title, audio.filePath, audio.durationMs, audio.createdAt)
                },
                audioFilePath = audioFilePath
            )
        )
        return document.toPrettyJson()
    }

    fun decode(rawJson: String): Result<OpenNoteDocument> = runCatching {
        val document = json.decodeFromString<OpenNoteDocument>(rawJson)
        require(document.format == FORMAT_ID) {
            "Desteklenmeyen format kimliği: ${document.format}"
        }
        require(document.version == SCHEMA_VERSION) {
            "Desteklenmeyen format sürümü: ${document.version}"
        }
        document
    }

    fun importDocument(rawJson: String): Result<OpenNoteImportData> =
        decode(rawJson).map { document -> document.toImportData() }

    fun OpenNoteDocument.toImportData(): OpenNoteImportData {
        val note = this.note
        val resolvedLayers = note.layers
            .map { layer ->
                CanvasLayer(
                    id = layer.id,
                    name = layer.name,
                    isVisible = layer.isVisible,
                    opacity = layer.opacity,
                    isLocked = layer.isLocked,
                    orderIndex = layer.orderIndex,
                    isDocumentBackground = layer.isDocumentBackground
                )
            }
            .ifEmpty { listOf(CanvasLayer.defaultLayer()) }
        return OpenNoteImportData(
            title = note.title.ifBlank { "Adsız Not" },
            pageFormat = enumOr(note.pageFormat, PageFormat.A4_PORTRAIT),
            pageCount = note.pageCount.coerceAtLeast(1),
            paperStyle = enumOr(note.paperStyle, PaperStyle.BLANK),
            paperTheme = enumOr(note.paperTheme, PaperTheme.CLASSIC_WHITE),
            paperSpacing = enumOr(note.paperSpacing, PaperSpacing.MEDIUM),
            customLineSpacingDp = note.customLineSpacingDp.coerceIn(14f, 64f),
            showMarginLine = note.showMarginLine,
            sourceCanvasWidth = note.sourceCanvasWidth.coerceAtLeast(1f),
            sourceCanvasHeight = note.sourceCanvasHeight.coerceAtLeast(1f),
            sourceDensity = note.sourceDensity.coerceIn(0.5f, 6f),
            layers = resolvedLayers,
            strokes = note.strokes.map { stroke ->
                DrawingStroke(
                    id = stroke.id,
                    points = stroke.points.map { point ->
                        StrokePoint(point.x, point.y, point.timestamp, point.pressure)
                    },
                    color = Color(stroke.colorArgb),
                    strokeWidth = stroke.strokeWidth,
                    isEraser = stroke.isEraser,
                    penType = enumOr(stroke.penType, PenType.BALLPOINT),
                    layerId = stroke.layerId,
                    audioTimestampMs = stroke.audioTimestampMs,
                    audioFilePath = stroke.audioFilePath,
                    opacity = stroke.opacity,
                    isRoundCap = stroke.isRoundCap,
                    pressureSensitivity = stroke.pressureSensitivity,
                    textureDensity = stroke.textureDensity,
                    taperFactor = stroke.taperFactor,
                    dashStyle = enumOr(stroke.dashStyle, DashStyle.DASHED),
                    dashGapFactor = stroke.dashGapFactor,
                    waveAmplitude = stroke.waveAmplitude,
                    waveLength = stroke.waveLength
                )
            },
            textBlocks = note.textBlocks.map { block ->
                ConvertedTextBlock(
                    id = block.id,
                    text = block.text,
                    x = block.x,
                    y = block.y,
                    fontSize = block.fontSize,
                    fontFamilyName = block.fontFamilyName,
                    color = Color(block.colorArgb),
                    boxWidth = block.boxWidth,
                    rotationDegrees = block.rotationDegrees,
                    layerId = block.layerId,
                    audioTimestampMs = block.audioTimestampMs,
                    audioFilePath = block.audioFilePath,
                    erasedSegments = block.erasedSegments.map {
                        TextEraseSegment(it.fromX, it.fromY, it.toX, it.toY, it.radius)
                    }
                )
            },
            images = note.images.map { image ->
                NoteImage(
                    id = image.id,
                    filePath = image.filePath,
                    centerX = image.centerX,
                    centerY = image.centerY,
                    width = image.width.coerceAtLeast(80f),
                    height = image.height.coerceAtLeast(80f),
                    rotationDegrees = image.rotationDegrees,
                    layerId = image.layerId,
                    isLocked = image.isLocked,
                    lockedAtTimestampMs = image.lockedAtTimestampMs
                )
            },
            shapes = note.shapes.map { shape ->
                NoteShape(
                    id = shape.id,
                    type = enumOr(shape.type, ShapeType.RECTANGLE),
                    startX = shape.startX,
                    startY = shape.startY,
                    endX = shape.endX,
                    endY = shape.endY,
                    color = Color(shape.colorArgb),
                    strokeWidth = shape.strokeWidth,
                    isDashed = shape.isDashed,
                    isFilled = shape.isFilled,
                    fillAlpha = shape.fillAlpha,
                    rotationDegrees = shape.rotationDegrees,
                    layerId = shape.layerId
                )
            },
            stickers = note.stickers.map { sticker ->
                val type = enumOr(sticker.type, StickerType.STAR)
                NoteSticker(
                    id = sticker.id,
                    type = type,
                    centerX = sticker.centerX,
                    centerY = sticker.centerY,
                    width = sticker.width.coerceAtLeast(60f),
                    height = sticker.height.coerceAtLeast(60f),
                    rotationDegrees = sticker.rotationDegrees,
                    color = Color(sticker.colorArgb),
                    customImagePath = sticker.customImagePath,
                    layerId = sticker.layerId
                )
            },
            tapes = note.tapes.map { tape ->
                NoteTape(
                    id = tape.id,
                    startX = tape.startX,
                    startY = tape.startY,
                    endX = tape.endX,
                    endY = tape.endY,
                    thicknessPx = tape.thicknessPx,
                    color = Color(tape.colorArgb),
                    isRevealed = tape.isRevealed,
                    layerId = tape.layerId
                )
            },
            backgroundImages = note.backgroundImages.map {
                PageBackgroundImage(it.pageIndex, it.imagePath)
            },
            audioRecordings = note.audioRecordings.map {
                AudioRecordingItem(it.id, it.title, it.filePath, it.durationMs, it.createdAt)
            },
            audioFilePath = note.audioFilePath
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}
