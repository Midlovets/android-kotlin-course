package ua.kpi.pw06.task21.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task21.model.IndicatorSpec
import ua.kpi.pw06.task21.model.Status
import ua.kpi.pw06.task21.model.Trend
import ua.kpi.pw06.task21.model.statusOf
import kotlin.math.abs

fun statusColor(status: Status): Color = when (status) {
    Status.OK -> Color(0xFF16A34A)
    Status.WARNING -> Color(0xFFF59E0B)
    Status.CRITICAL -> Color(0xFFDC2626)
}

/**
 * Remembers a reference value and reports the direction of change once the value
 * has moved by more than 2 % of the scale, so the arrow does not flicker on noise.
 */
@Composable
fun rememberTrend(value: Float, range: Float): Trend {
    var reference by remember { mutableFloatStateOf(value) }
    var trend by remember { mutableStateOf(Trend.FLAT) }
    LaunchedEffect(value) {
        val delta = value - reference
        if (abs(delta) > range * 0.02f) {
            trend = if (delta > 0f) Trend.UP else Trend.DOWN
            reference = value
        }
    }
    return trend
}

@Composable
fun AnimatedIndicator(
    spec: IndicatorSpec,
    value: Float,
    selected: Boolean,
    onSelect: () -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val status = statusOf(spec.id, value)
    val fraction = ((value - spec.min) / (spec.max - spec.min)).coerceIn(0f, 1f)

    // Bar length, displayed number and colour all animate towards the new target.
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "fraction"
    )
    val animatedValue by animateFloatAsState(value, tween(600), label = "value")
    val barColor by animateColorAsState(statusColor(status), tween(500), label = "color")
    val borderColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        tween(250), label = "border"
    )

    // A critical bar pulses to attract attention.
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    val fillAlpha = if (status == Status.CRITICAL) pulseAlpha else 1f

    val trend = rememberTrend(value, spec.max - spec.min)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val markColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(spec.title, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when (trend) {
                        Trend.UP -> "▲ "
                        Trend.DOWN -> "▼ "
                        Trend.FLAT -> ""
                    },
                    color = barColor,
                    fontSize = 12.sp
                )
                Text(
                    text = "%.1f %s".format(animatedValue, spec.unit),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(26.dp)
                // Tap selects the indicator and opens its details.
                .pointerInput(spec.id) { detectTapGestures { onSelect() } }
                // Horizontal drag sets the value of editable indicators.
                .pointerInput(spec.id, spec.editable) {
                    if (spec.editable) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val f = (change.position.x / size.width).coerceIn(0f, 1f)
                            onValueChange(spec.min + f * (spec.max - spec.min))
                        }
                    }
                }
        ) {
            val corner = CornerRadius(size.height / 2f)
            drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
            val w = size.width * animatedFraction
            if (w > 0f) {
                drawRoundRect(
                    color = barColor.copy(alpha = fillAlpha),
                    size = Size(w, size.height),
                    cornerRadius = corner
                )
            }
            // Thin ticks mark the values where the status changes.
            for (m in spec.marks) {
                val x = size.width * (m - spec.min) / (spec.max - spec.min)
                drawLine(
                    color = markColor,
                    start = Offset(x, size.height * 0.15f),
                    end = Offset(x, size.height * 0.85f),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }
    }
}
