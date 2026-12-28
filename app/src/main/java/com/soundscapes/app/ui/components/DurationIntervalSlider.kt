package com.soundscapes.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt

/**
 * Shared 5-minute to 2-hour duration slider used by both Sleep Timer and Auto-Switch Scene
 * for consistent typography, smooth tick-free track styling, and scale labels.
 */
@Composable
fun DurationIntervalSlider(
    label: String,
    minutes: Int,
    accentColor: Color,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = (((minutes / 5f).roundToInt()) * 5).coerceIn(5, 120)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.84f)
            )
            Text(
                text = formatDurationLabel(clamped),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor
            )
        }

        Slider(
            value = clamped.toFloat(),
            onValueChange = { raw ->
                val snapped = (((raw / 5f).roundToInt()) * 5).coerceIn(5, 120)
                if (snapped != clamped) {
                    onMinutesChange(snapped)
                }
            },
            valueRange = 5f..120f,
            steps = 22,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "5m",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f)
            )
            Text(
                text = "1h",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f)
            )
            Text(
                text = "2h",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f)
            )
        }
    }
}

fun formatDurationLabel(minutes: Int): String {
    val hrs = minutes / 60
    val mins = minutes % 60
    return when {
        hrs == 0 -> "$mins min"
        mins == 0 -> "$hrs hr"
        else -> "$hrs hr $mins min"
    }
}
