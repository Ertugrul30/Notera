package com.inknote.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inknote.app.data.preferences.StartupAnimationStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Notera v1.1.2 — 4 farklı (~1.5 saniyelik) Google Material Design 3 açılış animasyonu:
 * 1. [StartupAnimationStyle.SIGNATURE_INK] — Mürekkep İmzası
 * 2. [StartupAnimationStyle.PAPER_BLOOM] — Açılan Defter
 * 3. [StartupAnimationStyle.BLUEPRINT_NIB] — Vektör Çizim
 * 4. [StartupAnimationStyle.INK_DROP] — Mürekkep Damlası
 */
@Composable
fun StartupSplashOverlay(
    style: StartupAnimationStyle = StartupAnimationStyle.SIGNATURE_INK
) {
    var visible by remember { mutableStateOf(true) }
    val pMain = remember { Animatable(0f) }
    val pSecondary = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.72f) }

    LaunchedEffect(style) {
        when (style) {
            StartupAnimationStyle.SIGNATURE_INK -> {
                launch { logoScale.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
                launch { pMain.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
                delay(180L)
                launch { pSecondary.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
                delay(300L)
                textAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                delay(300L)
            }
            StartupAnimationStyle.PAPER_BLOOM -> {
                launch { logoScale.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
                launch { pMain.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }
                delay(120L)
                launch { pSecondary.animateTo(1f, tween(560, easing = FastOutSlowInEasing)) }
                delay(340L)
                textAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                delay(320L)
            }
            StartupAnimationStyle.BLUEPRINT_NIB -> {
                launch { logoScale.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
                launch { pSecondary.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                launch { pMain.animateTo(1f, tween(780, easing = FastOutSlowInEasing)) }
                delay(480L)
                textAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                delay(300L)
            }
            StartupAnimationStyle.INK_DROP -> {
                // Damla düşüşü -> halka dalgası -> logo açılışı
                pSecondary.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                launch { logoScale.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
                launch { pMain.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
                delay(240L)
                textAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                delay(260L)
            }
        }
        visible = false
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onBg = MaterialTheme.colorScheme.onBackground
    val surfaceBg = MaterialTheme.colorScheme.surface

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(340, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.04f, animationSpec = tween(340, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            // 3. Konsept: Hafif kareli kağıt arka planı
            if (style == StartupAnimationStyle.BLUEPRINT_NIB) {
                Canvas(modifier = Modifier.fillMaxSize().alpha(pSecondary.value * 0.22f)) {
                    val step = 28.dp.toPx()
                    var x = step
                    while (x < size.width) {
                        drawLine(primaryColor, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(primaryColor, Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (style) {
                    StartupAnimationStyle.SIGNATURE_INK -> {
                        Box(
                            modifier = Modifier
                                .size(98.dp)
                                .scale(logoScale.value)
                                .clip(RoundedCornerShape(28.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF0B57D0), Color(0xFF1E3A8A)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(76.dp)) {
                                drawNoteraNib(pMain.value, Color.White, Color(0xFF7DD3FC))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        // Akıcı kaligrafi mürekkep dalgası
                        Canvas(modifier = Modifier.width(190.dp).height(24.dp)) {
                            val progress = pSecondary.value.coerceIn(0f, 1f)
                            if (progress > 0.005f && size.width > 1f && size.height > 1f) {
                                val wave = Path().apply {
                                    moveTo(size.width * 0.05f, size.height * 0.62f)
                                    quadraticTo(size.width * 0.25f, size.height * 0.12f, size.width * 0.48f, size.height * 0.56f)
                                    quadraticTo(size.width * 0.72f, size.height * 0.96f, size.width * 0.95f, size.height * 0.45f)
                                }
                                val pm = PathMeasure().apply { setPath(wave, false) }
                                val seg = Path()
                                val len = pm.length * progress
                                if (len > 0.5f && pm.getSegment(0f, len, seg, true)) {
                                    drawPath(
                                        path = seg,
                                        color = primaryColor,
                                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    StartupAnimationStyle.PAPER_BLOOM -> {
                        Box(
                            modifier = Modifier.size(136.dp, 114.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val fan = pSecondary.value
                            // Sol açılan yaprak
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = primaryContainer,
                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.28f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(78.dp, 94.dp)
                                    .offset(x = (-24 * fan).dp)
                                    .rotate(-14f * fan)
                                    .alpha(fan)
                            ) {}
                            // Sağ açılan yaprak
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = surfaceBg,
                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.28f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(78.dp, 94.dp)
                                    .offset(x = (24 * fan).dp)
                                    .rotate(14f * fan)
                                    .alpha(fan)
                            ) {}
                            // Merkez Notera rozeti
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .scale(logoScale.value)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(74.dp)) {
                                    drawNoteraNib(pMain.value, Color.White, Color(0xFF38BDF8))
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    StartupAnimationStyle.BLUEPRINT_NIB -> {
                        Box(
                            modifier = Modifier
                                .size(106.dp)
                                .scale(logoScale.value)
                                .clip(RoundedCornerShape(30.dp))
                                .background(surfaceBg)
                                .border(2.dp, primaryColor.copy(alpha = 0.45f), RoundedCornerShape(30.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(80.dp)) {
                                drawNoteraNib(pMain.value, onBg, primaryColor)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    StartupAnimationStyle.INK_DROP -> {
                        Box(
                            modifier = Modifier.size(130.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Düşen damla
                            if (pSecondary.value < 0.99f) {
                                Box(
                                    modifier = Modifier
                                        .offset(y = (-56 * (1f - pSecondary.value)).dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(primaryColor)
                                )
                            }
                            // Genişleyen Material You halkaları
                            if (pMain.value > 0f) {
                                val rAlpha = (1f - pMain.value).coerceIn(0f, 0.55f)
                                Box(
                                    modifier = Modifier
                                        .size((60 + 70 * pMain.value).dp)
                                        .clip(CircleShape)
                                        .border(2.dp, primaryColor.copy(alpha = rAlpha), CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size((96.dp))
                                        .scale(logoScale.value)
                                        .alpha(pMain.value.coerceIn(0f, 1f))
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(Brush.linearGradient(listOf(Color(0xFF0B57D0), Color(0xFF004A77)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(74.dp)) {
                                        drawNoteraNib(pMain.value, Color.White, Color(0xFFA8C7FA))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }

                // Sade, yalnızca 'Notera' başlığı
                Text(
                    text = "Notera",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = onBg,
                    modifier = Modifier.alpha(textAlpha.value)
                )
            }
        }
    }
}

private fun DrawScope.drawNoteraNib(progress: Float, nibColor: Color, accentColor: Color) {
    if (size.minDimension <= 1f) return
    val s = size.minDimension / 108f
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.005f) return
    val fullNib = Path().apply {
        moveTo(54f * s, 23f * s)
        lineTo(75f * s, 54f * s)
        lineTo(66f * s, 81f * s)
        lineTo(42f * s, 81f * s)
        lineTo(33f * s, 54f * s)
        close()
    }
    val measure = PathMeasure().apply { setPath(fullNib, false) }
    val animatedNib = Path()
    val stopD = measure.length * p
    if (stopD > 0.5f && measure.getSegment(0f, stopD, animatedNib, true)) {
        drawPath(
            path = animatedNib,
            color = nibColor,
            style = Stroke(width = 4.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    if (p > 0.35f) {
        val sub = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
        drawLine(
            color = nibColor.copy(alpha = sub),
            start = Offset(54f * s, 23f * s),
            end = Offset(54f * s, 23f * s + 14f * s * sub),
            strokeWidth = 3.6f * s,
            cap = StrokeCap.Round
        )
        drawLine(
            color = nibColor.copy(alpha = sub),
            start = Offset(41f * s, 85f * s),
            end = Offset(41f * s + 26f * s * sub, 85f * s),
            strokeWidth = 4.0f * s,
            cap = StrokeCap.Round
        )
        val aPath = Path().apply {
            moveTo(45f * s, 70f * s)
            lineTo(54f * s, 45f * s)
            lineTo(63f * s, 70f * s)
        }
        drawPath(
            path = aPath,
            color = accentColor.copy(alpha = sub),
            style = Stroke(width = 4.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = accentColor.copy(alpha = sub),
            start = Offset(48f * s, 62f * s),
            end = Offset(60f * s, 62f * s),
            strokeWidth = 4.0f * s,
            cap = StrokeCap.Round
        )
    }
}
