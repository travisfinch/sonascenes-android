package com.soundscapes.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.soundscapes.app.ui.theme.LiquidGlassModalSurface
import com.soundscapes.app.ui.theme.LiquidGlassSurface

/**
 * Tablet Ambient Display, Standby & Auto-Switch Scene settings dialog.
 */
@Composable
fun SoundControlDialog(
    soundscape: Soundscape,
    showAmbientClock: Boolean,
    dimDisplayMode: Boolean,
    keepScreenOn: Boolean,
    pinScreenEnabled: Boolean,
    autoSwitchEnabled: Boolean,
    autoSwitchIntervalMinutes: Int,
    autoSwitchRemainingSeconds: Int?,
    autoSwitchScenicOnly: Boolean,
    autoSwitchShuffle: Boolean,
    onShowClockChange: (Boolean) -> Unit,
    onDimDisplayChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onPinScreenChange: (Boolean) -> Unit,
    onAutoSwitchEnabledChange: (Boolean) -> Unit,
    onAutoSwitchIntervalChange: (Int) -> Unit,
    onAutoSwitchScenicOnlyChange: (Boolean) -> Unit,
    onAutoSwitchShuffleChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassModalSurface(
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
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
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = soundscape.highlightColor
                        )
                        Column {
                            Text(
                                text = "Display Settings",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Customize ambient clock, standby & auto-switch",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close display settings",
                        onClick = onDismiss,
                        size = 44.dp,
                        iconSize = 20.dp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                SettingToggleRow(
                    title = "Ambient Clock",
                    subtitle = "Display live time & date over full-screen visuals",
                    checked = showAmbientClock,
                    accentColor = soundscape.highlightColor,
                    onCheckedChange = onShowClockChange
                )

                Spacer(modifier = Modifier.height(16.dp))

                SettingToggleRow(
                    title = "Nightstand Dimming",
                    subtitle = "Soften display luminance for dark bedrooms",
                    checked = dimDisplayMode,
                    accentColor = soundscape.highlightColor,
                    onCheckedChange = onDimDisplayChange
                )

                Spacer(modifier = Modifier.height(16.dp))

                SettingToggleRow(
                    title = "Keep Tablet Awake",
                    subtitle = "Prevent screen sleep while visuals are open",
                    checked = keepScreenOn,
                    accentColor = soundscape.highlightColor,
                    onCheckedChange = onKeepScreenOnChange
                )

                Spacer(modifier = Modifier.height(16.dp))

                SettingToggleRow(
                    title = "Pin Screen",
                    subtitle = "Lock Home & app switching via Android App Pinning",
                    checked = pinScreenEnabled,
                    accentColor = soundscape.highlightColor,
                    onCheckedChange = onPinScreenChange
                )

                Spacer(modifier = Modifier.height(18.dp))

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Spacer(modifier = Modifier.height(18.dp))

                SettingToggleRow(
                    title = "Auto-Switch Scene",
                    subtitle = "Crossfade scenes on a timer (disables sound blending)",
                    checked = autoSwitchEnabled,
                    accentColor = soundscape.highlightColor,
                    onCheckedChange = onAutoSwitchEnabledChange
                )

                AnimatedVisibility(
                    visible = autoSwitchEnabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                    ) {
                        if (autoSwitchRemainingSeconds != null && autoSwitchRemainingSeconds > 0) {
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
                                    Text(
                                        text = "Next Scene In",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.80f)
                                    )
                                    Text(
                                        text = formatCountdown(autoSwitchRemainingSeconds),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = soundscape.highlightColor
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }

                        DurationIntervalSlider(
                            label = "Switch Every",
                            minutes = autoSwitchIntervalMinutes,
                            accentColor = soundscape.highlightColor,
                            onMinutesChange = onAutoSwitchIntervalChange
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SegmentedOptionRow(
                            label = "Scenes",
                            leftOption = "9 Scenic",
                            rightOption = "All 12",
                            leftSelected = autoSwitchScenicOnly,
                            accentColor = soundscape.highlightColor,
                            onSelectLeft = { onAutoSwitchScenicOnlyChange(true) },
                            onSelectRight = { onAutoSwitchScenicOnlyChange(false) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        SegmentedOptionRow(
                            label = "Order",
                            leftOption = "In Order",
                            rightOption = "Shuffle",
                            leftSelected = !autoSwitchShuffle,
                            accentColor = soundscape.highlightColor,
                            onSelectLeft = { onAutoSwitchShuffleChange(false) },
                            onSelectRight = { onAutoSwitchShuffleChange(true) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedOptionRow(
    label: String,
    leftOption: String,
    rightOption: String,
    leftSelected: Boolean,
    accentColor: Color,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit
) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionPill(
                text = leftOption,
                selected = leftSelected,
                accentColor = accentColor,
                onClick = onSelectLeft
            )
            OptionPill(
                text = rightOption,
                selected = !leftSelected,
                accentColor = accentColor,
                onClick = onSelectRight
            )
        }
    }
}

@Composable
private fun OptionPill(
    text: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    LiquidGlassSurface(
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        tintColor = if (selected) accentColor else Color.White,
        surfaceAlpha = if (selected) 0.34f else 0.10f,
        borderAlpha = if (selected) 0.56f else 0.22f
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.68f)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0D16),
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.30f)
            )
        )
    }
}
