package com.suryayt.music

import androidx.compose.animation.core.*
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

val ObsidianBg = Color(0xFF07080D)
val PanelSurface = Color(0xFF10131C)
val GlassElevated = Color(0xFF161B28)
val CyanSignal = Color(0xFF00F0FF)
val VermilionGlow = Color(0xFFFF4D2E)
val AmberTelemetry = Color(0xFFF59E0B)
val TextBone = Color(0xFFF3F5F9)
val TextSlate = Color(0xFF8E96AA)
val HairlineGlow = Color(0x2200F0FF)

@Composable
fun CyberWaveBackground(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "bgWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (isPlaying) 3200 else 7500, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val amp by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.35f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "waveAmp"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseY = h * 0.22f

        // Subtle telemetry grid hairlines
        val step = 56.dp.toPx()
        var x = 0f
        while (x < w) {
            drawLine(
                color = Color(0x0AFFFFFF),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1f
            )
            x += step
        }

        // Dual animated signal waves
        val path1 = Path()
        val path2 = Path()
        val samples = 60
        for (i in 0..samples) {
            val frac = i / samples.toFloat()
            val px = frac * w
            val y1 = baseY + sin(frac * 5.2f + phase) * 26.dp.toPx() * amp
            val y2 = baseY + 18.dp.toPx() + sin(frac * 3.8f - phase * 1.3f) * 20.dp.toPx() * amp
            if (i == 0) {
                path1.moveTo(px, y1)
                path2.moveTo(px, y2)
            } else {
                path1.lineTo(px, y1)
                path2.lineTo(px, y2)
            }
        }
        drawPath(path1, color = CyanSignal.copy(alpha = 0.14f), style = Stroke(width = 2.dp.toPx()))
        drawPath(path2, color = VermilionGlow.copy(alpha = 0.12f), style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
fun OrbitalSpectrumDeck(
    thumbnailUrl: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "deck")
    val discAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "discRotation"
    )
    val hudSweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "hudSweep"
    )
    val pulseScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = AnimRepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val waveClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "spectrumClock"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(196.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer segmented HUD arcs
                drawArc(
                    color = CyanSignal.copy(alpha = if (isPlaying) 0.75f else 0.25f),
                    startAngle = hudSweep,
                    sweepAngle = 84f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    topLeft = Offset(center.x - radius + 6f, center.y - radius + 6f),
                    size = Size((radius - 6f) * 2f, (radius - 6f) * 2f)
                )
                drawArc(
                    color = VermilionGlow.copy(alpha = if (isPlaying) 0.8f else 0.25f),
                    startAngle = hudSweep + 180f,
                    sweepAngle = 68f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    topLeft = Offset(center.x - radius + 6f, center.y - radius + 6f),
                    size = Size((radius - 6f) * 2f, (radius - 6f) * 2f)
                )
                drawCircle(
                    color = Color(0x22FFFFFF),
                    radius = radius - 16.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .size(146.dp)
                    .scale(if (isPlaying) pulseScale else 1f)
                    .rotate(if (isPlaying) discAngle else 0f)
                    .clip(CircleShape)
                    .background(GlassElevated)
                    .border(2.dp, CyanSignal.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = "Track Artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ObsidianBg)
                        .border(2.dp, VermilionGlow, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 26-band animated spectrum visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 16.dp)
        ) {
            val barCount = 26
            val gap = 4.dp.toPx()
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            for (i in 0 until barCount) {
                val energy = if (isPlaying) {
                    val harmonic = abs(sin(waveClock + i * 0.45f) * 0.65f + sin(waveClock * 1.7f - i * 0.3f) * 0.35f)
                    (0.18f + harmonic * 0.82f).coerceIn(0.15f, 1f)
                } else if (isBuffering) {
                    0.22f + 0.25f * abs(sin(waveClock + i * 0.6f))
                } else {
                    0.12f
                }
                val barH = size.height * energy
                val x = i * (barWidth + gap)
                val y = size.height - barH
                val barColor = if (i % 2 == 0) CyanSignal else VermilionGlow
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(barColor, barColor.copy(alpha = 0.35f))
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun WaveformSeekBar(
    currentTime: Float,
    duration: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = if (duration > 0f) (currentTime / duration).coerceIn(0f, 1f) else 0f
    val bars = 38

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    if (duration > 0f && size.width > 0) {
                        val tapped = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek(tapped * duration)
                    }
                }
            }
    ) {
        val gap = 3.dp.toPx()
        val bw = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val pos = i / bars.toFloat()
            val profile = 0.32f + 0.68f * abs(sin(i * 0.58f + 0.4f))
            val bh = size.height * profile
            val top = (size.height - bh) / 2f
            val active = pos <= fraction
            drawRoundRect(
                color = if (active) CyanSignal else Color(0x33FFFFFF),
                topLeft = Offset(i * (bw + gap), top),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
fun PulsingStatusChip(
    isPlaying: Boolean,
    isBuffering: Boolean,
    quality: StreamQuality = PlaybackEngine.streamQuality,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "led")
    val ledAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), AnimRepeatMode.Reverse),
        label = "ledAlpha"
    )

    val (label, color) = when {
        isBuffering -> "SYNCING STREAM" to AmberTelemetry
        isPlaying -> "LIVE // ${quality.badge}" to CyanSignal
        else -> "DECK STANDBY" to TextSlate
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(GlassElevated)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(if (isPlaying || isBuffering) ledAlpha else 0.7f)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun BootSplashOverlay(visible: Boolean) {
    if (!visible) return
    val infinite = rememberInfiniteTransition(label = "boot")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "bootSweep"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = CyanSignal,
                        startAngle = sweep,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = VermilionGlow,
                        startAngle = sweep + 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "YT",
                    color = TextBone,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "surya-yt",
                color = TextBone,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "INITIALIZING AUDIO MATRIX...",
                color = CyanSignal,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
    }
}
