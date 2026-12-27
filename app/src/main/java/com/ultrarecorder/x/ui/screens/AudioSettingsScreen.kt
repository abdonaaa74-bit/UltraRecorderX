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
import com.ultrarecorder.x.data.AudioSourceType
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.ui.theme.*

@Composable
fun AudioSettingsScreen() {
    val settings by SettingsRepository.recorderSettings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Audio Settings", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Audio Source", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                AudioSourceType.entries.forEach { src ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(src.label, color = TextPrimary, fontSize = 14.sp)
                        RadioButton(
                            selected = settings.audioSource == src,
                            onClick = {
                                SettingsRepository.updateRecorderSettings { it.copy(audioSource = src) }
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = ElectricBlue)
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sample Rate: ${settings.audioSampleRate} Hz", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(44100, 48000).forEach { sr ->
                        FilterChip(
                            selected = settings.audioSampleRate == sr,
                            onClick = {
                                SettingsRepository.updateRecorderSettings { it.copy(audioSampleRate = sr) }
                            },
                            label = { Text("${sr / 1000.0} kHz") }
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Audio Bitrate: ${settings.audioBitrateKbps} kbps", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(128, 192, 320).forEach { kbps ->
                        FilterChip(
                            selected = settings.audioBitrateKbps == kbps,
                            onClick = {
                                SettingsRepository.updateRecorderSettings { it.copy(audioBitrateKbps = kbps) }
                            },
                            label = { Text("$kbps kbps") }
                        )
                    }
                }
            }
        }
    }
}
