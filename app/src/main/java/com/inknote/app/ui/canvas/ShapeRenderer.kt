package com.inknote.app.ui.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import com.inknote.app.model.NoteShape
import com.inknote.app.model.ShapeType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * [NoteShape] öğelerini hem Compose [DrawScope] hem de PDF/Thumbnail için
 * Android [AndroidCanvas] üzerinde keskin vektörel olarak çizen ortak motor.
 */
object ShapeRenderer {

    fun DrawScope.drawNoteShape(shape: NoteShape, layerOpacity: Float = 1f) {
        if (shape.rotationDegrees != 0f) {
            withTransform({
                rotate(degrees = shape.rotationDegrees, pivot = Offset(shape.centerX, shape.centerY))
            }) {
                drawNoteShapeUnrotated(shape, layerOpacity)
            }
        } else {
            drawNoteShapeUnrotated(shape, layerOpacity)
        }
    }

    private fun DrawScope.drawNoteShapeUnrotated(shape: NoteShape, layerOpacity: Float) {
        val strokeColor = shape.color.copy(alpha = (shape.color.alpha * layerOpacity).coerceIn(0f, 1f))
        val fillColor = shape.color.copy(alpha = (shape.fillAlpha * layerOpacity).coerceIn(0f, 0.9f))
        val pathEffect = if (shape.isDashed) {
            val w = shape.strokeWidth.coerceAtLeast(2f)
            PathEffect.dashPathEffect(floatArrayOf(w * 3.2f, w * 2.2f), 0f)
        } else null

        val strokeStyle = Stroke(
            width = shape.strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = pathEffect
        )

        when (shape.type) {
            ShapeType.LINE -> {
                drawLine(
                    color = strokeColor,
                    start = Offset(shape.startX, shape.startY),
                    end = Offset(shape.endX, shape.endY),
                    strokeWidth = shape.strokeWidth,
                    cap = StrokeCap.Round,
                    pathEffect = pathEffect
                )
            }

            ShapeType.ARROW_SINGLE -> {
                drawArrowCompose(shape.startX, shape.startY, shape.endX, shape.endY, strokeColor, strokeStyle, doubleHead = false)
            }

            ShapeType.ARROW_DOUBLE -> {
                drawArrowCompose(shape.startX, shape.startY, shape.endX, shape.endY, strokeColor, strokeStyle, doubleHead = true)
            }

            ShapeType.RECTANGLE -> {
                if (shape.isFilled) {
                    drawRect(fillColor, Offset(shape.left, shape.top), Size(shape.width, shape.height))
                }
                drawRect(strokeColor, Offset(shape.left, shape.top), Size(shape.width, shape.height), style = strokeStyle)
            }

            ShapeType.ROUNDED_RECT -> {
                val r = min(shape.width, shape.height) * 0.16f
                if (shape.isFilled) {
                    drawRoundRect(fillColor, Offset(shape.left, shape.top), Size(shape.width, shape.height), CornerRadius(r, r))
                }
                drawRoundRect(strokeColor, Offset(shape.left, shape.top), Size(shape.width, shape.height), CornerRadius(r, r), style = strokeStyle)
            }

            ShapeType.ELLIPSE -> {
                if (shape.isFilled) {
                    drawOval(fillColor, Offset(shape.left, shape.top), Size(shape.width, shape.height))
                }
                drawOval(strokeColor, Offset(shape.left, shape.top), Size(shape.width, shape.height), style = strokeStyle)
            }

            ShapeType.TRIANGLE -> {
                val p = Path().apply {
                    moveTo(shape.left + shape.width * 0.5f, shape.top)
                    lineTo(shape.right, shape.bottom)
                    lineTo(shape.left, shape.bottom)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.RIGHT_TRIANGLE -> {
                val p = Path().apply {
                    moveTo(shape.left, shape.top)
                    lineTo(shape.left, shape.bottom)
                    lineTo(shape.right, shape.bottom)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.DIAMOND -> {
                val cx = shape.left + shape.width * 0.5f
                val cy = shape.top + shape.height * 0.5f
                val p = Path().apply {
                    moveTo(cx, shape.top)
                    lineTo(shape.right, cy)
                    lineTo(cx, shape.bottom)
                    lineTo(shape.left, cy)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.PENTAGON -> {
                val p = buildPolygonPathCompose(shape.centerX, shape.centerY, shape.width * 0.5f, shape.height * 0.5f, 5)
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.HEXAGON -> {
                val p = buildPolygonPathCompose(shape.centerX, shape.centerY, shape.width * 0.5f, shape.height * 0.5f, 6)
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.PARALLELOGRAM -> {
                val skew = shape.width * 0.22f
                val p = Path().apply {
                    moveTo(shape.left + skew, shape.top)
                    lineTo(shape.right, shape.top)
                    lineTo(shape.right - skew, shape.bottom)
                    lineTo(shape.left, shape.bottom)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.TRAPEZOID -> {
                val inset = shape.width * 0.20f
                val p = Path().apply {
                    moveTo(shape.left + inset, shape.top)
                    lineTo(shape.right - inset, shape.top)
                    lineTo(shape.right, shape.bottom)
                    lineTo(shape.left, shape.bottom)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.SPEECH_BUBBLE -> {
                val bodyBottom = shape.top + shape.height * 0.78f
                val p = Path().apply {
                    moveTo(shape.left + shape.width * 0.12f, shape.top)
                    lineTo(shape.right - shape.width * 0.12f, shape.top)
                    quadraticTo(shape.right, shape.top, shape.right, shape.top + shape.height * 0.12f)
                    lineTo(shape.right, bodyBottom - shape.height * 0.10f)
                    quadraticTo(shape.right, bodyBottom, shape.right - shape.width * 0.12f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.36f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.16f, shape.bottom)
                    lineTo(shape.left + shape.width * 0.20f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.12f, bodyBottom)
                    quadraticTo(shape.left, bodyBottom, shape.left, bodyBottom - shape.height * 0.10f)
                    lineTo(shape.left, shape.top + shape.height * 0.12f)
                    quadraticTo(shape.left, shape.top, shape.left + shape.width * 0.12f, shape.top)
                    close()
                }
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.CUBE_3D -> {
                val dx = shape.width * 0.25f
                val dy = shape.height * 0.22f
                val frontTop = shape.top + dy
                val frontRight = shape.right - dx
                val backLeft = shape.left + dx
                val backBottom = shape.bottom - dy
                if (shape.isFilled) {
                    drawRect(fillColor, Offset(shape.left, frontTop), Size(frontRight - shape.left, shape.bottom - frontTop))
                }
                drawRect(strokeColor, Offset(shape.left, frontTop), Size(frontRight - shape.left, shape.bottom - frontTop), style = strokeStyle)
                drawRect(strokeColor, Offset(backLeft, shape.top), Size(shape.right - backLeft, backBottom - shape.top), style = strokeStyle)
                drawLine(strokeColor, Offset(shape.left, frontTop), Offset(backLeft, shape.top), shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(frontRight, frontTop), Offset(shape.right, shape.top), shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(shape.left, shape.bottom), Offset(backLeft, backBottom), shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(frontRight, shape.bottom), Offset(shape.right, backBottom), shape.strokeWidth, StrokeCap.Round)
            }

            ShapeType.CYLINDER_3D -> {
                val ovalH = (shape.height * 0.24f).coerceAtLeast(8f)
                val bodyTop = shape.top + ovalH * 0.5f
                val bodyBottom = shape.bottom - ovalH * 0.5f
                if (shape.isFilled) {
                    drawRect(fillColor, Offset(shape.left, bodyTop), Size(shape.width, bodyBottom - bodyTop))
                    drawOval(fillColor, Offset(shape.left, shape.top), Size(shape.width, ovalH))
                    drawOval(fillColor, Offset(shape.left, shape.bottom - ovalH), Size(shape.width, ovalH))
                }
                drawOval(strokeColor, Offset(shape.left, shape.top), Size(shape.width, ovalH), style = strokeStyle)
                drawOval(strokeColor, Offset(shape.left, shape.bottom - ovalH), Size(shape.width, ovalH), style = strokeStyle)
                drawLine(strokeColor, Offset(shape.left, bodyTop), Offset(shape.left, bodyBottom), shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(shape.right, bodyTop), Offset(shape.right, bodyBottom), shape.strokeWidth, StrokeCap.Round)
            }

            ShapeType.STAR -> {
                val p = buildStarPathCompose(shape.left + shape.width * 0.5f, shape.top + shape.height * 0.5f, shape.width * 0.5f, shape.height * 0.5f)
                if (shape.isFilled) drawPath(p, fillColor, style = Fill)
                drawPath(p, strokeColor, style = strokeStyle)
            }

            ShapeType.COORDINATE_XY -> {
                val cx = shape.left + shape.width * 0.5f
                val cy = shape.top + shape.height * 0.5f
                // X ekseni & Y ekseni
                drawArrowCompose(shape.left, cy, shape.right, cy, strokeColor, strokeStyle, doubleHead = false)
                drawArrowCompose(cx, shape.bottom, cx, shape.top, strokeColor, strokeStyle, doubleHead = false)
                // Eksen çentikleri (tick marks)
                val tick = (min(shape.width, shape.height) * 0.035f).coerceIn(5f, 14f)
                val stepX = (shape.width * 0.14f).coerceAtLeast(24f)
                var x = cx + stepX
                while (x < shape.right - stepX * 0.6f) {
                    drawLine(strokeColor, Offset(x, cy - tick), Offset(x, cy + tick), shape.strokeWidth * 0.7f)
                    drawLine(strokeColor, Offset(cx - (x - cx), cy - tick), Offset(cx - (x - cx), cy + tick), shape.strokeWidth * 0.7f)
                    x += stepX
                }
                val stepY = (shape.height * 0.14f).coerceAtLeast(24f)
                var y = cy + stepY
                while (y < shape.bottom - stepY * 0.6f) {
                    drawLine(strokeColor, Offset(cx - tick, y), Offset(cx + tick, y), shape.strokeWidth * 0.7f)
                    drawLine(strokeColor, Offset(cx - tick, cy - (y - cy)), Offset(cx + tick, cy - (y - cy)), shape.strokeWidth * 0.7f)
                    y += stepY
                }
            }

            ShapeType.CONE_3D -> {
                val ovalH = (shape.height * 0.24f).coerceAtLeast(8f)
                val apex = Offset(shape.centerX, shape.top)
                val baseY = shape.bottom - ovalH * 0.5f
                if (shape.isFilled) {
                    val p = Path().apply {
                        moveTo(apex.x, apex.y)
                        lineTo(shape.right, baseY)
                        lineTo(shape.left, baseY)
                        close()
                    }
                    drawPath(p, fillColor, style = Fill)
                    drawOval(fillColor, Offset(shape.left, shape.bottom - ovalH), Size(shape.width, ovalH))
                }
                drawLine(strokeColor, apex, Offset(shape.left, baseY), shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, apex, Offset(shape.right, baseY), shape.strokeWidth, StrokeCap.Round)
                drawOval(strokeColor, Offset(shape.left, shape.bottom - ovalH), Size(shape.width, ovalH), style = strokeStyle)
            }

            ShapeType.PYRAMID_3D -> {
                val apex = Offset(shape.centerX, shape.top)
                val bl = Offset(shape.left, shape.bottom - shape.height * 0.12f)
                val br = Offset(shape.right - shape.width * 0.16f, shape.bottom)
                val backR = Offset(shape.right, shape.bottom - shape.height * 0.24f)
                val backL = Offset(shape.left + shape.width * 0.18f, shape.bottom - shape.height * 0.30f)
                if (shape.isFilled) {
                    val front = Path().apply {
                        moveTo(apex.x, apex.y); lineTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(backR.x, backR.y); close()
                    }
                    drawPath(front, fillColor, style = Fill)
                }
                val dashed = Stroke(width = shape.strokeWidth * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
                drawLine(strokeColor, apex, bl, shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, apex, br, shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, apex, backR, shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, bl, br, shape.strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, br, backR, shape.strokeWidth, StrokeCap.Round)
                drawPath(Path().apply { moveTo(apex.x, apex.y); lineTo(backL.x, backL.y); lineTo(bl.x, bl.y) }, strokeColor.copy(alpha = 0.65f), style = dashed)
                drawPath(Path().apply { moveTo(backL.x, backL.y); lineTo(backR.x, backR.y) }, strokeColor.copy(alpha = 0.65f), style = dashed)
            }

            ShapeType.TABLE_3X4, ShapeType.TABLE_4X4 -> {
                val rows = if (shape.type == ShapeType.TABLE_3X4) 3 else 4
                val cols = 4
                val rowH = shape.height / rows
                val colW = shape.width / cols
                // Başlık satırı hafif vurgu
                drawRect(
                    color = strokeColor.copy(alpha = 0.12f),
                    topLeft = Offset(shape.left, shape.top),
                    size = Size(shape.width, rowH)
                )
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(shape.left, shape.top),
                    size = Size(shape.width, shape.height),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = strokeStyle
                )
                for (r in 1 until rows) {
                    val y = shape.top + r * rowH
                    drawLine(strokeColor, Offset(shape.left, y), Offset(shape.right, y), shape.strokeWidth * 0.75f)
                }
                for (c in 1 until cols) {
                    val x = shape.left + c * colW
                    drawLine(strokeColor, Offset(x, shape.top), Offset(x, shape.bottom), shape.strokeWidth * 0.75f)
                }
            }
        }
    }

    private fun DrawScope.drawArrowCompose(
        x1: Float, y1: Float, x2: Float, y2: Float,
        color: androidx.compose.ui.graphics.Color,
        strokeStyle: Stroke,
        doubleHead: Boolean
    ) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        drawPath(path, color, style = strokeStyle)

        val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
        val len = hypot(x2 - x1, y2 - y1)
        val headLen = (len * 0.18f).coerceIn(18f, 44f)
        val wing = Math.toRadians(28.0)

        val head1 = Path().apply {
            moveTo(x2 - (headLen * cos(angle - wing)).toFloat(), y2 - (headLen * sin(angle - wing)).toFloat())
            lineTo(x2, y2)
            lineTo(x2 - (headLen * cos(angle + wing)).toFloat(), y2 - (headLen * sin(angle + wing)).toFloat())
        }
        drawPath(head1, color, style = Stroke(width = strokeStyle.width, cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (doubleHead) {
            val revAngle = angle + PI
            val head2 = Path().apply {
                moveTo(x1 - (headLen * cos(revAngle - wing)).toFloat(), y1 - (headLen * sin(revAngle - wing)).toFloat())
                lineTo(x1, y1)
                lineTo(x1 - (headLen * cos(revAngle + wing)).toFloat(), y1 - (headLen * sin(revAngle + wing)).toFloat())
            }
            drawPath(head2, color, style = Stroke(width = strokeStyle.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    private fun buildPolygonPathCompose(cx: Float, cy: Float, rx: Float, ry: Float, sides: Int): Path {
        val path = Path()
        for (i in 0 until sides) {
            val angle = -PI / 2.0 + i * 2.0 * PI / sides
            val x = cx + (rx * cos(angle)).toFloat()
            val y = cy + (ry * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun buildStarPathCompose(cx: Float, cy: Float, rx: Float, ry: Float): Path {
        val path = Path()
        val points = 5
        for (i in 0 until points * 2) {
            val rFactor = if (i % 2 == 0) 1.0f else 0.42f
            val angle = -PI / 2.0 + i * PI / points
            val x = cx + (rx * rFactor * cos(angle)).toFloat()
            val y = cy + (ry * rFactor * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    /** PDF ve Thumbnail için Android [AndroidCanvas] çizimi. */
    fun drawOnAndroidCanvas(canvas: AndroidCanvas, shape: NoteShape, layerOpacity: Float = 1f) {
        val hasRotation = shape.rotationDegrees != 0f
        if (hasRotation) {
            canvas.save()
            canvas.rotate(shape.rotationDegrees, shape.centerX, shape.centerY)
        }
        try {
            drawOnAndroidCanvasUnrotated(canvas, shape, layerOpacity)
        } finally {
            if (hasRotation) canvas.restore()
        }
    }

    private fun drawOnAndroidCanvasUnrotated(canvas: AndroidCanvas, shape: NoteShape, layerOpacity: Float) {
        val argb = shape.color.toArgb()
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(
                ((AndroidColor.alpha(argb) / 255f) * layerOpacity * 255).toInt().coerceIn(0, 255),
                AndroidColor.red(argb),
                AndroidColor.green(argb),
                AndroidColor.blue(argb)
            )
            strokeWidth = shape.strokeWidth
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (shape.isDashed) {
                val w = shape.strokeWidth.coerceAtLeast(2f)
                pathEffect = DashPathEffect(floatArrayOf(w * 3.2f, w * 2.2f), 0f)
            }
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(
                (shape.fillAlpha * layerOpacity * 255).toInt().coerceIn(0, 255),
                AndroidColor.red(argb),
                AndroidColor.green(argb),
                AndroidColor.blue(argb)
            )
            style = Paint.Style.FILL
        }

        val rect = RectF(shape.left, shape.top, shape.right, shape.bottom)

        when (shape.type) {
            ShapeType.LINE -> canvas.drawLine(shape.startX, shape.startY, shape.endX, shape.endY, strokePaint)
            ShapeType.ARROW_SINGLE -> drawArrowAndroid(canvas, shape.startX, shape.startY, shape.endX, shape.endY, strokePaint, false)
            ShapeType.ARROW_DOUBLE -> drawArrowAndroid(canvas, shape.startX, shape.startY, shape.endX, shape.endY, strokePaint, true)
            ShapeType.RECTANGLE -> {
                if (shape.isFilled) canvas.drawRect(rect, fillPaint)
                canvas.drawRect(rect, strokePaint)
            }
            ShapeType.ROUNDED_RECT -> {
                val r = min(shape.width, shape.height) * 0.16f
                if (shape.isFilled) canvas.drawRoundRect(rect, r, r, fillPaint)
                canvas.drawRoundRect(rect, r, r, strokePaint)
            }
            ShapeType.ELLIPSE -> {
                if (shape.isFilled) canvas.drawOval(rect, fillPaint)
                canvas.drawOval(rect, strokePaint)
            }
            ShapeType.TRIANGLE -> {
                val p = AndroidPath().apply {
                    moveTo(shape.left + shape.width * 0.5f, shape.top)
                    lineTo(shape.right, shape.bottom)
                    lineTo(shape.left, shape.bottom)
                    close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.RIGHT_TRIANGLE -> {
                val p = AndroidPath().apply {
                    moveTo(shape.left, shape.top)
                    lineTo(shape.left, shape.bottom)
                    lineTo(shape.right, shape.bottom)
                    close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.DIAMOND -> {
                val cx = shape.centerX
                val cy = shape.centerY
                val p = AndroidPath().apply {
                    moveTo(cx, shape.top); lineTo(shape.right, cy); lineTo(cx, shape.bottom); lineTo(shape.left, cy); close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.PENTAGON, ShapeType.HEXAGON -> {
                val sides = if (shape.type == ShapeType.PENTAGON) 5 else 6
                val p = AndroidPath()
                val rx = shape.width * 0.5f
                val ry = shape.height * 0.5f
                for (i in 0 until sides) {
                    val angle = -PI / 2.0 + i * 2.0 * PI / sides
                    val x = shape.centerX + (rx * cos(angle)).toFloat()
                    val y = shape.centerY + (ry * sin(angle)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.PARALLELOGRAM -> {
                val skew = shape.width * 0.22f
                val p = AndroidPath().apply {
                    moveTo(shape.left + skew, shape.top); lineTo(shape.right, shape.top)
                    lineTo(shape.right - skew, shape.bottom); lineTo(shape.left, shape.bottom); close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.TRAPEZOID -> {
                val inset = shape.width * 0.20f
                val p = AndroidPath().apply {
                    moveTo(shape.left + inset, shape.top); lineTo(shape.right - inset, shape.top)
                    lineTo(shape.right, shape.bottom); lineTo(shape.left, shape.bottom); close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.SPEECH_BUBBLE -> {
                val bodyBottom = shape.top + shape.height * 0.78f
                val p = AndroidPath().apply {
                    moveTo(shape.left + shape.width * 0.12f, shape.top)
                    lineTo(shape.right - shape.width * 0.12f, shape.top)
                    quadTo(shape.right, shape.top, shape.right, shape.top + shape.height * 0.12f)
                    lineTo(shape.right, bodyBottom - shape.height * 0.10f)
                    quadTo(shape.right, bodyBottom, shape.right - shape.width * 0.12f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.36f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.16f, shape.bottom)
                    lineTo(shape.left + shape.width * 0.20f, bodyBottom)
                    lineTo(shape.left + shape.width * 0.12f, bodyBottom)
                    quadTo(shape.left, bodyBottom, shape.left, bodyBottom - shape.height * 0.10f)
                    lineTo(shape.left, shape.top + shape.height * 0.12f)
                    quadTo(shape.left, shape.top, shape.left + shape.width * 0.12f, shape.top)
                    close()
                }
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.CUBE_3D -> {
                val dx = shape.width * 0.25f
                val dy = shape.height * 0.22f
                val frontRect = RectF(shape.left, shape.top + dy, shape.right - dx, shape.bottom)
                val backRect = RectF(shape.left + dx, shape.top, shape.right, shape.bottom - dy)
                if (shape.isFilled) canvas.drawRect(frontRect, fillPaint)
                canvas.drawRect(frontRect, strokePaint)
                canvas.drawRect(backRect, strokePaint)
                canvas.drawLine(frontRect.left, frontRect.top, backRect.left, backRect.top, strokePaint)
                canvas.drawLine(frontRect.right, frontRect.top, backRect.right, backRect.top, strokePaint)
                canvas.drawLine(frontRect.left, frontRect.bottom, backRect.left, backRect.bottom, strokePaint)
                canvas.drawLine(frontRect.right, frontRect.bottom, backRect.right, backRect.bottom, strokePaint)
            }
            ShapeType.CYLINDER_3D -> {
                val ovalH = (shape.height * 0.24f).coerceAtLeast(8f)
                val topOval = RectF(shape.left, shape.top, shape.right, shape.top + ovalH)
                val botOval = RectF(shape.left, shape.bottom - ovalH, shape.right, shape.bottom)
                if (shape.isFilled) {
                    canvas.drawRect(shape.left, topOval.centerY(), shape.right, botOval.centerY(), fillPaint)
                    canvas.drawOval(topOval, fillPaint)
                    canvas.drawOval(botOval, fillPaint)
                }
                canvas.drawOval(topOval, strokePaint)
                canvas.drawOval(botOval, strokePaint)
                canvas.drawLine(shape.left, topOval.centerY(), shape.left, botOval.centerY(), strokePaint)
                canvas.drawLine(shape.right, topOval.centerY(), shape.right, botOval.centerY(), strokePaint)
            }
            ShapeType.STAR -> {
                val p = AndroidPath()
                val cx = shape.left + shape.width * 0.5f
                val cy = shape.top + shape.height * 0.5f
                val rx = shape.width * 0.5f
                val ry = shape.height * 0.5f
                for (i in 0 until 10) {
                    val rFactor = if (i % 2 == 0) 1.0f else 0.42f
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val x = cx + (rx * rFactor * cos(angle)).toFloat()
                    val y = cy + (ry * rFactor * sin(angle)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                if (shape.isFilled) canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, strokePaint)
            }
            ShapeType.COORDINATE_XY -> {
                val cx = shape.left + shape.width * 0.5f
                val cy = shape.top + shape.height * 0.5f
                drawArrowAndroid(canvas, shape.left, cy, shape.right, cy, strokePaint, false)
                drawArrowAndroid(canvas, cx, shape.bottom, cx, shape.top, strokePaint, false)
            }
            ShapeType.CONE_3D -> {
                val ovalH = (shape.height * 0.24f).coerceAtLeast(8f)
                val baseY = shape.bottom - ovalH * 0.5f
                val botOval = RectF(shape.left, shape.bottom - ovalH, shape.right, shape.bottom)
                canvas.drawLine(shape.centerX, shape.top, shape.left, baseY, strokePaint)
                canvas.drawLine(shape.centerX, shape.top, shape.right, baseY, strokePaint)
                canvas.drawOval(botOval, strokePaint)
            }
            ShapeType.PYRAMID_3D -> {
                val ax = shape.centerX; val ay = shape.top
                val blx = shape.left; val bly = shape.bottom - shape.height * 0.12f
                val brx = shape.right - shape.width * 0.16f; val bry = shape.bottom
                val rx = shape.right; val ry = shape.bottom - shape.height * 0.24f
                canvas.drawLine(ax, ay, blx, bly, strokePaint)
                canvas.drawLine(ax, ay, brx, bry, strokePaint)
                canvas.drawLine(ax, ay, rx, ry, strokePaint)
                canvas.drawLine(blx, bly, brx, bry, strokePaint)
                canvas.drawLine(brx, bry, rx, ry, strokePaint)
            }
            ShapeType.TABLE_3X4, ShapeType.TABLE_4X4 -> {
                val rows = if (shape.type == ShapeType.TABLE_3X4) 3 else 4
                val cols = 4
                val rowH = shape.height / rows
                val colW = shape.width / cols
                canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
                for (r in 1 until rows) {
                    val y = shape.top + r * rowH
                    canvas.drawLine(shape.left, y, shape.right, y, strokePaint)
                }
                for (c in 1 until cols) {
                    val x = shape.left + c * colW
                    canvas.drawLine(x, shape.top, x, shape.bottom, strokePaint)
                }
            }
        }
    }

    private fun drawArrowAndroid(
        canvas: AndroidCanvas,
        x1: Float, y1: Float, x2: Float, y2: Float,
        paint: Paint,
        doubleHead: Boolean
    ) {
        canvas.drawLine(x1, y1, x2, y2, paint)
        val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
        val len = hypot(x2 - x1, y2 - y1)
        val headLen = (len * 0.18f).coerceIn(18f, 44f)
        val wing = Math.toRadians(28.0)

        val headPaint = Paint(paint).apply { pathEffect = null }
        val p1 = AndroidPath().apply {
            moveTo(x2 - (headLen * cos(angle - wing)).toFloat(), y2 - (headLen * sin(angle - wing)).toFloat())
            lineTo(x2, y2)
            lineTo(x2 - (headLen * cos(angle + wing)).toFloat(), y2 - (headLen * sin(angle + wing)).toFloat())
        }
        canvas.drawPath(p1, headPaint)

        if (doubleHead) {
            val rev = angle + PI
            val p2 = AndroidPath().apply {
                moveTo(x1 - (headLen * cos(rev - wing)).toFloat(), y1 - (headLen * sin(rev - wing)).toFloat())
                lineTo(x1, y1)
                lineTo(x1 - (headLen * cos(rev + wing)).toFloat(), y1 - (headLen * sin(rev + wing)).toFloat())
            }
            canvas.drawPath(p2, headPaint)
        }
    }
}
