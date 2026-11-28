package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DayChipColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

suspend fun playMeowSound(enabled: Boolean) {
    if (!enabled) return
    withContext(Dispatchers.Default) {
        try {
            val sampleRate = 22050
            val durationSec = 0.42f
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val progress = i.toFloat() / count
                val freq = if (progress < 0.35f) {
                    680.0 + (1120.0 - 680.0) * (progress / 0.35)
                } else {
                    1120.0 - (1120.0 - 520.0) * ((progress - 0.35) / 0.65)
                }
                val env = when {
                    progress < 0.08f -> progress / 0.08f
                    progress > 0.72f -> (1f - progress) / 0.28f
                    else -> 1f
                }.coerceIn(0f, 1f)
                phase += 2.0 * PI * freq / sampleRate
                // Warm cat-like blend of fundamental + gentle 2nd harmonic
                val wave = 0.7 * sin(phase) + 0.25 * sin(2.0 * phase)
                samples[i] = (wave * env * 0.32 * Short.MAX_VALUE).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            kotlinx.coroutines.delay(480)
            track.release()
        } catch (_: Exception) {
            // AudioTrack may be unavailable in headless tests
        }
    }
}

@Immutable
private data class ConfettiPiece(
    val xFraction: Float,
    val speedFactor: Float,
    val startDelayFraction: Float,
    val color: Color,
    val spinDeg: Float,
)

@Composable
fun ConfettiOverlay(
    triggerCount: Int,
    modifier: Modifier = Modifier,
) {
    if (triggerCount <= 0) return

    val pieces = remember(triggerCount) {
        val colors = DayChipColors.take(5)
        List(32) { idx ->
            ConfettiPiece(
                xFraction = Random.nextFloat(),
                speedFactor = 0.75f + Random.nextFloat() * 0.5f,
                startDelayFraction = Random.nextFloat() * 0.22f,
                color = colors[idx % colors.size],
                spinDeg = 360f + Random.nextFloat() * 540f,
            )
        }
    }

    val progress = remember(triggerCount) { Animatable(0f) }
    var visible by remember(triggerCount) { mutableStateOf(true) }

    LaunchedEffect(triggerCount) {
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1750, easing = LinearEasing),
        )
        visible = false
    }

    if (!visible) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val rectW = 9.dp.toPx()
        val rectH = 14.dp.toPx()
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        pieces.forEach { piece ->
            val localP = ((p - piece.startDelayFraction) / (1f - piece.startDelayFraction))
                .coerceIn(0f, 1f)
            if (localP > 0f && localP < 1f) {
                val x = piece.xFraction * size.width
                val y = -rectH + localP * (size.height + rectH * 2) * piece.speedFactor
                val alpha = if (localP > 0.85f) (1f - localP) / 0.15f else 1f
                rotate(degrees = localP * piece.spinDeg, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = piece.color.copy(alpha = alpha.coerceIn(0f, 1f)),
                        topLeft = Offset(x - rectW / 2f, y - rectH / 2f),
                        size = Size(rectW, rectH),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}

@Immutable
data class PawBurst(
    val id: Long,
    val xPx: Float,
    val yPx: Float,
)

@Composable
fun PawTrailOverlay(
    bursts: List<PawBurst>,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val driftY = with(density) { 58.dp.toPx() }
    val driftX = with(density) { 14.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        bursts.forEach { burst ->
            androidx.compose.runtime.key(burst.id) {
                val anim = remember { Animatable(0f) }
                LaunchedEffect(burst.id) {
                    launch {
                        anim.animateTo(1f, tween(800, easing = LinearEasing))
                    }
                }
                val t = anim.value
                if (t < 1f) {
                    Text(
                        text = "🐾",
                        fontSize = 18.sp,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (burst.xPx + driftX * t).roundToInt(),
                                    y = (burst.yPx - driftY * t).roundToInt(),
                                )
                            }
                            .scale(1f - 0.65f * t)
                            .rotate(28f * t)
                            .alpha(1f - t),
                    )
                }
            }
        }
    }
}
