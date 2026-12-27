package com.ultrarecorder.x.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultrarecorder.x.data.ResolutionPreset
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.data.VideoCodecType
import com.ultrarecorder.x.hardware.DeviceCapabilities
import com.ultrarecorder.x.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingSettingsScreen(capabilities: DeviceCapabilities) {
    val settings by SettingsRepository.recorderSettings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Recording Settings",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        // Resolution
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Resolution (Hardware Supported)", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResolutionPreset.entries.forEach { preset ->
                        val supported = capabilities.supportedResolutions.contains(preset)
                        FilterChip(
                            selected = settings.resolution == preset,
                            onClick = {
                                if (supported) {
                                    SettingsRepository.updateRecorderSettings { it.copy(resolution = preset) }
                                }
                            },
                            enabled = supported,
                            label = {
                                Text(if (supported) preset.label else "${preset.label} (N/A)")
                            }
                        )
                    }
                }
            }
        }

        // FPS
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Frame Rate (Max Display: ${capabilities.maxDisplayRefreshRate}Hz)",
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90, 120, 180).forEach { fps ->
                        val supported = capabilities.supportedFpsOptions.contains(fps)
                        FilterChip(
                            selected = settings.fps == fps,
                            onClick = {
                                if (supported) {
                                    SettingsRepository.updateRecorderSettings { it.copy(fps = fps) }
                                }
                            },
                            enabled = supported,
                            label = {
                                Text(if (supported) "$fps FPS" else "$fps FPS (N/A)")
                            }
                        )
                    }
                }
            }
        }

        // Video Codec
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Hardware Video Encoder", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VideoCodecType.entries.forEach { codec ->
                        val isHw = if (codec == VideoCodecType.H264) {
                            capabilities.h264HardwareSupported
                        } else {
                            capabilities.h265HardwareSupported
                        }
                        FilterChip(
                            selected = settings.codec == codec,
                            onClick = {
                                SettingsRepository.updateRecorderSettings { it.copy(codec = codec) }
                            },
                            label = {
                                Text("${codec.label}${if (isHw) " • HW" else " • SW"}")
                            }
                        )
                    }
                }
            }
        }

        // Bitrate
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Video Bitrate: ${settings.bitrateMbps} Mbps", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = settings.bitrateMbps.toFloat(),
                    onValueChange = { valMbps ->
                        SettingsRepository.updateRecorderSettings { it.copy(bitrateMbps = valMbps.toInt()) }
                    },
                    valueRange = 4f..50f,
                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                )
            }
        }
    }
}
