package com.soundscapes.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.soundscapes.app.model.Soundscape
import com.soundscapes.app.ui.theme.LiquidGlassIconButton
import com.soundscapes.app.ui.theme.LiquidGlassModalSurface
import com.soundscapes.app.ui.theme.LiquidGlassSurface

/**
 * Tablet-proportioned Liquid Glass dialog for setting or canceling a Sleep Timer
 * using the unified 5m–2h slider with smooth audio fade-out over the final 15 seconds.
 */
@Composable
fun SleepTimerDialog(
    soundscape: Soundscape,
    remainingSeconds: Int?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMinutes by remember { mutableIntStateOf(30) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassModalSurface(
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            tintColor = soundscape.primaryColor,
            borderAlpha = 0.36f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = soundscape.highlightColor
                        )
                        Column {
                            Text(
                                text = "Sleep Timer",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Audio fades softly before pausing",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close sleep timer",
                        onClick = onDismiss,
                        size = 44.dp,
                        iconSize = 20.dp
                    )
                }

                if (remainingSeconds != null && remainingSeconds > 0) {
                    Spacer(modifier = Modifier.height(20.dp))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        tintColor = soundscape.accentColor,
                        surfaceAlpha = 0.22f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = formatCountdown(remainingSeconds),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = soundscape.highlightColor
                                )
                            }
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onSelectMinutes(null)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(18.dp),
                                tintColor = Color.White,
                                surfaceAlpha = 0.16f
                            ) {
                                Text(
                                    text = "Cancel Timer",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                DurationIntervalSlider(
                    label = "Sleep After",
                    minutes = selectedMinutes,
                    accentColor = soundscape.highlightColor,
                    onMinutesChange = { selectedMinutes = it }
                )

                Spacer(modifier = Modifier.height(22.dp))

                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            onSelectMinutes(selectedMinutes)
                            onDismiss()
                        },
                    shape = RoundedCornerShape(22.dp),
                    tintColor = soundscape.accentColor,
                    surfaceAlpha = 0.34f,
                    borderAlpha = 0.50f
                ) {
                    Text(
                        text = "Start Sleep Timer · ${formatDurationLabel(selectedMinutes)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 15.dp)
                    )
                }
            }
        }
    }
}
