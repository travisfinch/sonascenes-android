package com.soundscapes.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.soundscapes.app.ui.theme.LiquidGlassSurface
import com.soundscapes.app.ui.visuals.SoundscapeCardArtwork
import kotlin.math.roundToInt

/**
 * Tablet-proportioned Liquid Glass dialog for Two-Sound Blending:
 * lets users layer any second soundscape underneath the primary soundscape
 * and dial the equal-power balance seamlessly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundBlendDialog(
    primarySoundscape: Soundscape,
    secondarySoundscape: Soundscape?,
    blendMix: Float,
    onSelectSecondary: (Soundscape?) -> Unit,
    onBlendMixChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSecondary = secondarySoundscape?.takeIf { it != primarySoundscape }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        com.soundscapes.app.ui.theme.LiquidGlassModalSurface(
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            tintColor = primarySoundscape.primaryColor,
            borderAlpha = 0.38f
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
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = primarySoundscape.highlightColor
                        )
                        Column {
                            Text(
                                text = "Blend a Second Sound",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Layer another atmosphere alongside ${primarySoundscape.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close sound blend",
                        onClick = onDismiss,
                        size = 44.dp,
                        iconSize = 20.dp
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Active Blend Balance Slider (shown when a second layer is selected)
                if (activeSecondary != null) {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        tintColor = activeSecondary.accentColor,
                        surfaceAlpha = 0.20f,
                        borderAlpha = 0.36f
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            val secPct = (blendMix * 100f).roundToInt()
                            val priPct = 100 - secPct
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${primarySoundscape.title} $priPct%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = primarySoundscape.highlightColor
                                )
                                Text(
                                    text = "${activeSecondary.title} $secPct%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = activeSecondary.highlightColor
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Slider(
                                value = blendMix,
                                onValueChange = onBlendMixChange,
                                valueRange = 0.08f..0.92f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = activeSecondary.highlightColor,
                                    inactiveTrackColor = primarySoundscape.highlightColor.copy(alpha = 0.45f)
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                // Off / Single Sound pill + all 11 other soundscapes as tappable chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isSingle = activeSecondary == null
                    LiquidGlassSurface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onSelectSecondary(null) },
                        shape = RoundedCornerShape(22.dp),
                        tintColor = if (isSingle) primarySoundscape.accentColor else Color.White,
                        surfaceAlpha = if (isSingle) 0.32f else 0.14f,
                        borderAlpha = if (isSingle) 0.56f else 0.26f
                    ) {
                        Text(
                            text = "None (Single)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSingle) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    Soundscape.all
                        .filter { it != primarySoundscape }
                        .forEach { candidate ->
                            val selected = candidate == activeSecondary
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable {
                                        onSelectSecondary(if (selected) null else candidate)
                                    },
                                shape = RoundedCornerShape(22.dp),
                                tintColor = if (selected) candidate.accentColor else candidate.primaryColor,
                                surfaceAlpha = if (selected) 0.34f else 0.16f,
                                borderAlpha = if (selected) 0.60f else 0.28f
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        start = 10.dp,
                                        end = 16.dp,
                                        top = 9.dp,
                                        bottom = 9.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.dp,
                                                color = Color.White.copy(alpha = 0.45f),
                                                shape = CircleShape
                                            )
                                    ) {
                                        SoundscapeCardArtwork(soundscape = candidate)
                                    }
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                }
            }
        }
    }
}
