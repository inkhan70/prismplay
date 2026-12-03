package com.prismplay.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.prismplay.player.R
import com.prismplay.player.data.EqualizerState
import com.prismplay.player.data.PlayerPreferences
import com.prismplay.player.ui.components.FormatBadge
import com.prismplay.player.ui.components.SupportedFormatsSheet
import com.prismplay.player.ui.formatDuration
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    eqState: EqualizerState,
    preferences: PlayerPreferences,
    sleepTimerRemainingMs: Long?,
    onToggleEq: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetResumePlayback: (Boolean) -> Unit,
    onSetBackgroundAudio: (Boolean) -> Unit,
    onSetSeekIncrement: (Int) -> Unit,
    onSetDefaultSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFormatsSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "AUDIO DSP & ENGINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Studio & Preferences",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        // Equalizer Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("equalizer_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Equalizer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.equalizer_title),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (eqState.isSupported) stringResource(R.string.equalizer_subtitle)
                                    else "Start playing any audio or video to bind the live DSP session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = eqState.isEnabled,
                            onCheckedChange = onToggleEq,
                            modifier = Modifier.testTag("eq_enable_switch")
                        )
                    }

                    if (eqState.presetNames.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            eqState.presetNames.forEachIndexed { index, name ->
                                FilterChip(
                                    selected = eqState.selectedPresetIndex == index,
                                    onClick = { onSelectEqPreset(index) },
                                    enabled = eqState.isEnabled,
                                    label = { Text(name) }
                                )
                            }
                        }
                    }

                    if (eqState.bands.isNotEmpty()) {
                        eqState.bands.forEach { band ->
                            val freqLabel = if (band.centerFreqHz >= 1000) {
                                "${(band.centerFreqHz / 1000f).let { "%.1f".format(it) }} kHz"
                            } else {
                                "${band.centerFreqHz} Hz"
                            }
                            val dbVal = band.levelMillibels / 100f
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(freqLabel, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = "%+.1f dB".format(dbVal),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = band.levelMillibels.toFloat(),
                                    onValueChange = { onBandLevelChange(band.index, it.roundToInt()) },
                                    valueRange = band.minMillibels.toFloat()..band.maxMillibels.toFloat(),
                                    enabled = eqState.isEnabled
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // Bass Boost & Loudness
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bass Boost", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${(eqState.bassBoostStrength / 10)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = eqState.bassBoostStrength.toFloat(),
                            onValueChange = { onBassBoostChange(it.roundToInt()) },
                            valueRange = 0f..1000f,
                            enabled = eqState.isEnabled
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Loudness Enhancer", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "+${"%.1f".format(eqState.loudnessGainMb / 100f)} dB",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = eqState.loudnessGainMb.toFloat(),
                            onValueChange = { onLoudnessChange(it.roundToInt()) },
                            valueRange = 0f..1500f,
                            enabled = eqState.isEnabled
                        )
                    }
                }
            }
        }

        // Sleep Timer Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(stringResource(R.string.sleep_timer_title), style = MaterialTheme.typography.titleMedium)
                        }
                        if (sleepTimerRemainingMs != null) {
                            FormatBadge(
                                label = "Paused in ${formatDuration(sleepTimerRemainingMs)}",
                                accent = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
                        options.forEach { (mins, label) ->
                            FilterChip(
                                selected = (mins == null && sleepTimerRemainingMs == null),
                                onClick = { onSetSleepTimer(mins) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Playback Preferences Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Playback Engine", style = MaterialTheme.typography.titleLarge)

                    PreferenceSwitchRow(
                        icon = Icons.Filled.Restore,
                        title = "Auto-Resume Position",
                        subtitle = "Continue local videos and audiobooks where you left off",
                        checked = preferences.resumePlayback,
                        onCheckedChange = onSetResumePlayback
                    )
                    HorizontalDivider()
                    PreferenceSwitchRow(
                        icon = Icons.Filled.Headphones,
                        title = "Background Video Audio",
                        subtitle = "Keep playing audio when minimizing video to background",
                        checked = preferences.backgroundAudioEnabled,
                        onCheckedChange = onSetBackgroundAudio
                    )
                    HorizontalDivider()
                    PreferenceSwitchRow(
                        icon = Icons.Filled.DarkMode,
                        title = "Cinema Obsidian Dark Theme",
                        subtitle = "Deep studio contrast optimized for HDR & OLED screens",
                        checked = preferences.darkTheme,
                        onCheckedChange = onSetDarkTheme
                    )
                    HorizontalDivider()

                    // Seek step selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Double-Tap Seek Step", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = preferences.seekIncrementSeconds == sec,
                                onClick = { onSetSeekIncrement(sec) },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    HorizontalDivider()

                    // Default Speed selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Default Speed", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(preferences.defaultSpeed - spd) < 0.01f,
                                onClick = { onSetDefaultSpeed(spd) },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                }
            }
        }

        // Supported Formats Info Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showFormatsSheet = true }
                    .testTag("supported_formats_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.supported_formats_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "HEVC, AV1, VP9, MKV, MP4, FLAC, Opus, HLS, DASH, RTSP, SRT/ASS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showFormatsSheet) {
        SupportedFormatsSheet(onDismiss = { showFormatsSheet = false })
    }
}

@Composable
private fun PreferenceSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
