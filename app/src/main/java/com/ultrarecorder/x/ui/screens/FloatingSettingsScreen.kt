package com.ultrarecorder.x.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.ui.theme.*

@Composable
fun FloatingSettingsScreen(
    floatingRunning: Boolean,
    onToggleFloating: () -> Unit
) {
    val floatSettings by SettingsRepository.floatingSettings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Floating Icon Settings", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)

        GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating Recorder Bubble", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text("Show external record button over Free Fire & apps", color = TextSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = floatingRunning,
                    onCheckedChange = { onToggleFloating() },
                    colors = SwitchDefaults.colors(checkedThumbColor = UltraBlack, checkedTrackColor = ElectricBlue)
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hide Icon While Recording", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Use notification bar to stop recording", color = TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = floatSettings.hideWhileRecording,
                        onCheckedChange = { v ->
                            SettingsRepository.updateFloatingSettings { it.copy(hideWhileRecording = v) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = UltraBlack, checkedTrackColor = ElectricBlue)
                    )
                }

                HorizontalDivider(color = UltraGlass)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Timer Indicator", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Display elapsed MM:SS on floating bubble", color = TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = floatSettings.showMinimalIndicator,
                        onCheckedChange = { v ->
                            SettingsRepository.updateFloatingSettings { it.copy(showMinimalIndicator = v) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = UltraBlack, checkedTrackColor = ElectricBlue)
                    )
                }

                HorizontalDivider(color = UltraGlass)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Snap to Screen Edge", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Automatically dock bubble to left/right edge", color = TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = floatSettings.snapToEdge,
                        onCheckedChange = { v ->
                            SettingsRepository.updateFloatingSettings { it.copy(snapToEdge = v) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = UltraBlack, checkedTrackColor = ElectricBlue)
                    )
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bubble Opacity: ${(floatSettings.opacity * 100).toInt()}%", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = floatSettings.opacity,
                    onValueChange = { op ->
                        SettingsRepository.updateFloatingSettings { it.copy(opacity = op) }
                    },
                    valueRange = 0.3f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                )
            }
        }
    }
}
