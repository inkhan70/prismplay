package com.prismplay.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import com.prismplay.player.data.DecoderStats
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.ui.components.FormatBadge
import com.prismplay.player.ui.formatDuration
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracksAndSubtitlesSheet(
    player: Player?,
    onPickExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Audio & Subtitle Tracks",
                style = MaterialTheme.typography.headlineSmall
            )

            if (player == null) {
                Text("Player not connected.", style = MaterialTheme.typography.bodyMedium)
            } else {
                val tracks = player.currentTracks
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

                // Audio Tracks
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Audio Tracks", style = MaterialTheme.typography.titleMedium)
                }

                if (audioGroups.isEmpty()) {
                    Text(
                        text = "No alternate audio tracks detected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    audioGroups.forEachIndexed { gIdx, group ->
                        for (tIdx in 0 until group.length) {
                            val fmt = group.getTrackFormat(tIdx)
                            val selected = group.isTrackSelected(tIdx)
                            val supported = group.isTrackSupported(tIdx)
                            val lang = fmt.language?.let { Locale.forLanguageTag(it).displayName }
                                ?.takeIf { it.isNotBlank() } ?: "Audio Track ${gIdx + 1}"
                            val detail = buildString {
                                fmt.sampleMimeType?.let { append(it.substringAfter('/')) }
                                if (fmt.channelCount > 0) append(" · ${fmt.channelCount}ch")
                                if (fmt.sampleRate > 0) append(" · ${fmt.sampleRate / 1000} kHz")
                            }
                            ListItem(
                                headlineContent = { Text(fmt.label ?: lang) },
                                supportingContent = { if (detail.isNotBlank()) Text(detail) },
                                trailingContent = {
                                    if (selected) {
                                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = supported) {
                                        player.trackSelectionParameters = player.trackSelectionParameters
                                            .buildUpon()
                                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                                            .build()
                                    }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Subtitle Tracks
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.ClosedCaption, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Subtitles / Captions", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = onPickExternalSubtitle) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Load .SRT/.VTT")
                    }
                }

                val isTextDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                ListItem(
                    headlineContent = { Text("Subtitles Off") },
                    trailingContent = {
                        if (isTextDisabled || textGroups.none { it.isSelected }) {
                            Icon(Icons.Filled.Check, contentDescription = "Off", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                        }
                )

                textGroups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val selected = !isTextDisabled && group.isTrackSelected(tIdx)
                        val lang = fmt.language?.let { Locale.forLanguageTag(it).displayName }
                            ?.takeIf { it.isNotBlank() } ?: "Subtitle ${gIdx + 1}"
                        ListItem(
                            headlineContent = { Text(fmt.label ?: lang) },
                            supportingContent = { Text(fmt.sampleMimeType ?: "Text Track") },
                            trailingContent = {
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                                        .build()
                                }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecInspectorSheet(
    item: MediaItemRecord,
    stats: DecoderStats,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Stream & Codec Inspector", style = MaterialTheme.typography.headlineSmall)
                FormatBadge(label = item.containerLabel)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InspectorRow("Title", item.title)
                    InspectorRow("Container / Protocol", item.containerLabel)
                    if (stats.videoMime.isNotBlank()) {
                        HorizontalDivider()
                        InspectorRow("Video Codec", stats.videoMime)
                        if (stats.videoResolution.isNotBlank()) InspectorRow("Resolution", stats.videoResolution)
                        if (stats.frameRate > 0f) InspectorRow("Frame Rate", "${"%.2f".format(stats.frameRate)} fps")
                        if (stats.videoBitrateKbps > 0) InspectorRow("Video Bitrate", "${stats.videoBitrateKbps} kbps")
                    }
                    if (stats.audioMime.isNotBlank()) {
                        HorizontalDivider()
                        InspectorRow("Audio Codec", stats.audioMime)
                        if (stats.audioSampleRateHz > 0) InspectorRow("Sample Rate", "${stats.audioSampleRateHz} Hz")
                        if (stats.audioChannels > 0) InspectorRow("Channels", "${stats.audioChannels}")
                        if (stats.audioBitrateKbps > 0) InspectorRow("Audio Bitrate", "${stats.audioBitrateKbps} kbps")
                    }
                }
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedAndTimerSheet(
    currentSpeed: Float,
    sleepTimerRemainingMs: Long?,
    onSelectSpeed: (Float) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Playback Speed", style = MaterialTheme.typography.headlineSmall)
                FormatBadge(label = "${"%.2f".format(currentSpeed)}x")
            }

            Slider(
                value = currentSpeed,
                onValueChange = onSelectSpeed,
                valueRange = 0.25f..2.5f
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                    FilterChip(
                        selected = kotlin.math.abs(currentSpeed - speed) < 0.03f,
                        onClick = { onSelectSpeed(speed) },
                        label = { Text("${speed}x") }
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sleep Timer", style = MaterialTheme.typography.titleMedium)
                if (sleepTimerRemainingMs != null) {
                    FormatBadge(
                        label = formatDuration(sleepTimerRemainingMs),
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
                    FilterChip(
                        selected = mins == null && sleepTimerRemainingMs == null,
                        onClick = { onSelectSleepTimer(mins) },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
