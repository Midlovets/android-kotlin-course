package ua.kpi.pw06.task22.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task22.model.SystemType

fun systemColor(s: SystemType): Color = when (s) {
    SystemType.LIGHTING -> Color(0xFFF59E0B)
    SystemType.HVAC -> Color(0xFF2563EB)
    SystemType.SOCKETS -> Color(0xFF7C3AED)
    SystemType.VENTILATION -> Color(0xFF0D9488)
}

@Composable
fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        fontSize = 13.sp,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(if (selected) accent else Color.Transparent, shape)
            .border(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
