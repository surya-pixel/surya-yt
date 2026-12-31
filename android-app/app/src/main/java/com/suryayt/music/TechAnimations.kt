package com.suryayt.music

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

val ObsidianBg = Color(0xFF121212)
val PanelSurface = Color(0xFF1A1A1A)
val GlassElevated = Color(0xFF262626)
val CyanSignal = Color(0xFF1ED760)
val VermilionGlow = Color(0xFFFF4D5E)
val AmberTelemetry = Color(0xFFF59E0B)
val TextBone = Color(0xFFFFFFFF)
val TextSlate = Color(0xFFB3B3B3)
val HairlineGlow = Color(0x1CFFFFFF)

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
fun rememberDominantColor(
    imageUrl: String?,
    fallback: Color = Color(0xFF282828)
): State<Color> {
    val context = LocalContext.current
    var target by remember(imageUrl) { mutableStateOf(fallback) }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            target = fallback
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(48, 48)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching fallback
                val bmp = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching fallback
                sampleVibrantTint(bmp, fallback)
            }.getOrDefault(fallback)
        }
        target = sampled
    }

    return animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 550),
        label = "dominantAlbumTint"
    )
}

private fun sampleVibrantTint(bitmap: Bitmap, fallback: Color): Color {
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    val w = bitmap.width
    val h = bitmap.height
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 12).coerceAtLeast(1)
    var x = 0
    while (x < w) {
        var y = 0
        while (y < h) {
            val px = bitmap.getPixel(x, y)
            val a = (px ushr 24) and 0xFF
            if (a > 200) {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val sat = maxC - minC
                if (maxC in 40..235 && sat >= 24) {
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
            }
            y += stepY
        }
        x += stepX
    }
    if (count == 0L) return fallback
    val avgR = (rSum / count).toInt().coerceIn(28, 175)
    val avgG = (gSum / count).toInt().coerceIn(28, 175)
    val avgB = (bSum / count).toInt().coerceIn(28, 175)
    return Color(avgR, avgG, avgB)
}

@Composable
fun LiveEqBars(
    isPlaying: Boolean,
    color: Color = CyanSignal,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "eqBars")
    val b1 by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq3"
    )

    val levels = if (isPlaying) listOf(b1, b2, b3) else listOf(0.45f, 0.75f, 0.35f)
    Canvas(modifier = modifier.size(16.dp, 14.dp)) {
        val gap = 2.dp.toPx()
        val bw = (size.width - gap * 2f) / 3f
        levels.forEachIndexed { idx, frac ->
            val h = size.height * frac
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * (bw + gap), size.height - h),
                size = Size(bw, h),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )
        }
    }
}

@Composable
fun SquareAlbumArt(
    thumbnailUrl: String?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(22.dp, RoundedCornerShape(14.dp), ambientColor = accentColor, spotColor = accentColor)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassElevated),
        contentAlignment = Alignment.Center
    ) {
        if (!thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = "Album Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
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
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val liveFraction = if (duration > 0f) (currentTime / duration).coerceIn(0f, 1f) else 0f
    val fraction = if (dragging) dragFraction else liveFraction

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    if (duration > 0f && size.width > 0) {
                        val tapped = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek(tapped * duration)
                    }
                }
            }
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (duration > 0f && size.width > 0) {
                            dragging = true
                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                        }
                    },
                    onDragEnd = {
                        if (dragging && duration > 0f) {
                            onSeek(dragFraction * duration)
                        }
                        dragging = false
                    },
                    onDragCancel = {
                        dragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        }
                    }
                )
            }
    ) {
        val trackHeight = 4.dp.toPx()
        val cy = size.height / 2f
        val top = cy - trackHeight / 2f
        drawRoundRect(
            color = Color(0x3DFFFFFF),
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        )
        val fillW = (size.width * fraction).coerceIn(0f, size.width)
        if (fillW > 0f) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(0f, top),
                size = Size(fillW, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
        }
        val thumbRadius = if (dragging) 7.5.dp.toPx() else 5.5.dp.toPx()
        drawCircle(
            color = Color.White,
            radius = thumbRadius,
            center = Offset(fillW.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius)), cy)
        )
    }
}

@Composable
fun PulsingStatusChip(
    isPlaying: Boolean,
    isBuffering: Boolean,
    quality: StreamQuality = PlaybackEngine.streamQuality,
    modifier: Modifier = Modifier
) {
    val label = when {
        isBuffering -> "Buffering"
        isPlaying -> quality.label
        else -> "Ready"
    }
    val dotColor = when {
        isBuffering -> AmberTelemetry
        isPlaying -> CyanSignal
        else -> TextSlate
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(GlassElevated)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = TextBone,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
