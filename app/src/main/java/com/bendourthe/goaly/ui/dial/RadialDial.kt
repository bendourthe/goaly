package com.bendourthe.goaly.ui.dial

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bendourthe.goaly.R
import com.bendourthe.goaly.domain.model.AccentKey
import com.bendourthe.goaly.domain.model.ThemeMode
import com.bendourthe.goaly.domain.scoring.DialSegment
import com.bendourthe.goaly.domain.scoring.ScoreStatus
import com.bendourthe.goaly.ui.components.MonoText
import com.bendourthe.goaly.ui.theme.AccentPalette
import com.bendourthe.goaly.ui.theme.GoalyMotion
import com.bendourthe.goaly.ui.theme.GoalyTheme
import com.bendourthe.goaly.ui.theme.GoalyType
import com.bendourthe.goaly.ui.theme.LocalGoalyColors
import com.bendourthe.goaly.ui.theme.LocalReduceMotion
import kotlin.math.hypot
import kotlin.math.roundToInt

private val STROKE = 14.dp
private val SHIELD_GAP = 10.dp
private val SHIELD_STROKE = 1.5.dp
private val TICK_LENGTH = 6.dp

/**
 * The weekly control dial: one arc per category with a muted track, an accent fill that springs
 * to its new value, a hairline tick at the floor, and a titanium ring in Floor Mode.
 */
@Composable
fun RadialDial(
    segments: List<DialSegment>,
    overall: Float,
    statusLabel: String,
    isFloorMode: Boolean,
    onSegmentTap: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGoalyColors.current
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val reduceMotion = LocalReduceMotion.current
    val fills: List<State<Float>> = segments.map { segment ->
        key(segment.categoryId) {
            animateFloatAsState(segment.fill.coerceIn(0f, 1f), GoalyMotion.arcSpring(reduceMotion), label = "segmentFill")
        }
    }
    val shieldAlpha by animateFloatAsState(if (isFloorMode) 1f else 0f, GoalyMotion.arcSpring(reduceMotion), label = "shield")
    val percent by animateFloatAsState(overall.coerceIn(0f, 1f), GoalyMotion.arcSpring(reduceMotion), label = "overall")
    val arcs = DialGeometry.arcs(segments.size)
    val description = segments.map { segmentDescription(it) }.joinToString("; ")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(segments) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outer = minOf(cx, cy)
                        val distance = hypot(offset.x - cx, offset.y - cy)
                        if (distance in outer * 0.55f..outer) {
                            DialGeometry.segmentAt(DialGeometry.angleOf(offset.x, offset.y, cx, cy), segments.size)
                                ?.let { onSegmentTap(segments[it].categoryId) }
                        }
                    }
                },
        ) {
            val stroke = STROKE.toPx()
            val shieldGap = SHIELD_GAP.toPx()
            val radius = size.minDimension / 2f - stroke / 2f - shieldGap - SHIELD_STROKE.toPx()
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2, radius * 2)

            if (arcs.isEmpty()) {
                drawCircle(colors.hairline, radius, center, style = Stroke(width = 1.dp.toPx()))
            }
            arcs.forEachIndexed { index, arc ->
                val segment = segments[index]
                val accent = AccentPalette.color(segment.accentKey, colors.isDark)
                drawArc(colors.mutedGrid, arc.startDegrees, arc.sweepDegrees, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                if (!segment.isScored) {
                    drawArc(colors.hairline, arc.startDegrees, arc.sweepDegrees, false, topLeft, arcSize, style = Stroke(1.dp.toPx()))
                }
                val fill = fills[index].value
                if (fill > 0f) {
                    drawArc(accent, arc.startDegrees, arc.sweepDegrees * fill, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                }
                segment.floorMark?.let { mark ->
                    val angle = arc.startDegrees + arc.sweepDegrees * mark
                    rotate(angle + 90f, center) {
                        val inner = center.y - radius - stroke / 2f - TICK_LENGTH.toPx() / 2f
                        drawLine(tickColor, Offset(center.x, inner), Offset(center.x, inner + stroke + TICK_LENGTH.toPx()), strokeWidth = 1.5.dp.toPx())
                    }
                }
            }
            if (shieldAlpha > 0f) {
                drawCircle(colors.shieldRing.copy(alpha = shieldAlpha), radius + stroke / 2f + shieldGap, center, style = Stroke(SHIELD_STROKE.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(statusLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MonoText(stringResource(R.string.dial_percent, (percent * 100).roundToInt()), style = GoalyType.metricLarge)
            Text(stringResource(if (isFloorMode) R.string.dial_of_floor else R.string.dial_of_target), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun segmentDescription(segment: DialSegment): String =
    if (!segment.isScored) {
        stringResource(R.string.dial_cd_unscored, segment.name)
    } else {
        stringResource(R.string.dial_cd_segment, segment.name, segment.progress, segment.goal, stringResource(statusLabel(segment.status)))
    }

fun statusLabel(status: ScoreStatus): Int = when (status) {
    ScoreStatus.TARGET_MET -> R.string.status_target
    ScoreStatus.FLOOR_MET -> R.string.status_floor_shield
    ScoreStatus.IN_PROGRESS -> R.string.status_in_progress
    ScoreStatus.MISSED -> R.string.status_missed
    ScoreStatus.NOT_SCORED -> R.string.status_not_scored
}

private fun previewSegments(count: Int): List<DialSegment> {
    val accents = AccentKey.entries
    return (0 until count).map { i ->
        val fill = ((i * 37) % 100) / 100f
        DialSegment(i.toLong(), "C$i", accents[i % accents.size], fill, if (i % 2 == 0) 0.4f else null, ScoreStatus.IN_PROGRESS, 1, 3)
    }
}

@Composable
private fun DialPreview(count: Int, mode: ThemeMode, floor: Boolean = false) = GoalyTheme(mode) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        RadialDial(previewSegments(count), overall = 0.42f, statusLabel = "In progress", isFloorMode = floor, onSegmentTap = {})
    }
}

@Preview(name = "Dial 0", widthDp = 280, showBackground = true, backgroundColor = 0xFF0A0C0F)
@Composable private fun Dial0() = DialPreview(0, ThemeMode.DARK)

@Preview(name = "Dial 1", widthDp = 280, showBackground = true, backgroundColor = 0xFF0A0C0F)
@Composable private fun Dial1() = DialPreview(1, ThemeMode.DARK)

@Preview(name = "Dial 3 floor", widthDp = 280, showBackground = true, backgroundColor = 0xFF0A0C0F)
@Composable private fun Dial3() = DialPreview(3, ThemeMode.DARK, floor = true)

@Preview(name = "Dial 8 light", widthDp = 280, showBackground = true, backgroundColor = 0xFFF6F5F2)
@Composable private fun Dial8() = DialPreview(8, ThemeMode.LIGHT)

@Preview(name = "Dial 12", widthDp = 280, showBackground = true, backgroundColor = 0xFF0A0C0F)
@Composable private fun Dial12() = DialPreview(12, ThemeMode.DARK)
