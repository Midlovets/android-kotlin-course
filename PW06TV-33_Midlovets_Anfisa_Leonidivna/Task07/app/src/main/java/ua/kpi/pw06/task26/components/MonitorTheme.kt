package ua.kpi.pw06.task26.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import ua.kpi.pw06.task26.data.ThemeMode
import ua.kpi.pw06.task26.model.Level

class StatusColors(val ok: Color, val warn: Color, val crit: Color)

private val LightStatus = StatusColors(Color(0xFF1E9E5A), Color(0xFFE0A100), Color(0xFFD93025))
private val DarkStatus = StatusColors(Color(0xFF4CD08A), Color(0xFFFFC857), Color(0xFFFF6B5E))

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@Composable
fun Level.color(): Color {
    val c = LocalStatusColors.current
    return when (this) {
        Level.OK -> c.ok
        Level.WARN -> c.warn
        Level.CRIT -> c.crit
    }
}

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2F5BEA),
    background = Color(0xFFF2F5FB),
    surface = Color(0xFFF2F5FB),
    surfaceVariant = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1B1F2A),
    onSurface = Color(0xFF1B1F2A),
    outline = Color(0xFFB5BCCB)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    background = Color(0xFF10141C),
    surface = Color(0xFF10141C),
    surfaceVariant = Color(0xFF1B2230),
    onBackground = Color(0xFFE6E9F0),
    onSurface = Color(0xFFE6E9F0),
    outline = Color(0xFF3A4255)
)

/** Light or dark scheme; the colours fade smoothly when the choice changes. */
@Composable
fun MonitorTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val target = if (dark) DarkScheme else LightScheme
    val spec = tween<Color>(450)
    val background by animateColorAsState(target.background, spec, label = "background")
    val card by animateColorAsState(target.surfaceVariant, spec, label = "card")
    val text by animateColorAsState(target.onBackground, spec, label = "text")
    val scheme = target.copy(
        background = background, surface = background, surfaceVariant = card,
        onBackground = text, onSurface = text
    )
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
