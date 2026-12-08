package com.example.task17.composables

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.task17.sensors.Level

fun levelColor(level: Level): Color = when (level) {
    Level.OK -> Color(0xFF2E7D32)
    Level.WARN -> Color(0xFFEF6C00)
    Level.BAD -> Color(0xFFC62828)
}

@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.minOrNull() ?: 0f
        val max = values.maxOrNull() ?: 1f
        val range = if (max - min > 1e-6f) max - min else 1f
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * step
            val y = size.height - (v - min) / range * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 3f))
        val lastY = size.height - ((values.last() - min) / range) * size.height
        drawCircle(color, radius = 5f, center = Offset(size.width, lastY))
    }
}
