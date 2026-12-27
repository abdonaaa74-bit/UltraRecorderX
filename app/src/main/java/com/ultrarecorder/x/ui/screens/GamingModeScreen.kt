package com.ultrarecorder.x.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultrarecorder.x.data.ResolutionPreset
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.hardware.DeviceCapabilities
import com.ultrarecorder.x.hardware.TelemetrySnapshot
import com.ultrarecorder.x.ui.theme.*

@Composable
fun GamingModeScreen(
    capabilities: DeviceCapabilities,
    telemetry: TelemetrySnapshot,
    onEnsureFloatingActive: () -> Unit
) {
    val context = LocalContext.current
    val gamingSettings by SettingsRepository.gamingSettings.collectAsState()
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val ffPackage = remember {
        val pm = context.packageManager
        when {
            pm.getLaunchIntentForPackage("com.dts.freefiremax") != null -> "com.dts.freefiremax"
            pm.getLaunchIntentForPackage("com.dts.freefireth") != null -> "com.dts.freefireth"
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Free Fire Gaming Mode",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        // Live Performance Telemetry
        GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Live Game Telemetry", color = ElectricBlue, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CPU Load: ${telemetry.cpuUsagePercent}%", color = TextPrimary, fontSize = 13.sp)
                    Text("RAM: ${telemetry.ramUsagePercent}%", color = TextPrimary, fontSize = 13.sp)
                    Text(
                        "Temp: ${telemetry.batteryTempC}°C",
                        color = if (telemetry.batteryTempC > 41f) RecordRed else ElectricBlue,
                        fontSize = 13.sp
                    )
                }
                Text(
                    "Display Target: ${capabilities.maxDisplayRefreshRate}Hz • Free Storage: ${"%.1f".format(telemetry.freeStorageGb)} GB",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Toggles
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GamingToggleRow(
                    title = "Free Fire Low-Latency Profile",
                    subtitle = "1080p/720p Hardware VBR, 1s keyframe interval, zero-copy surface",
                    checked = gamingSettings.freeFireOptimized,
                    onCheckedChange = { checked ->
                        SettingsRepository.updateGamingSettings { it.copy(freeFireOptimized = checked) }
                        if (checked) {
                            val targetFps = if (capabilities.supportedFpsOptions.contains(90)) 90 else 60
                            SettingsRepository.updateRecorderSettings {
                                it.copy(
                                    resolution = if (capabilities.totalRamGb < 6.0) ResolutionPreset.HD_720P else ResolutionPreset.FHD_1080P,
                                    fps = targetFps,
                                    bitrateMbps = 16
                                )
                            }
                            statusMessage = "Free Fire profile applied (${targetFps} FPS)"
                        }
                    }
                )
                HorizontalDivider(color = UltraGlass)
                GamingToggleRow(
                    title = "Auto-Trim Background Memory",
                    subtitle = "Releases UI caches before launching game",
                    checked = gamingSettings.autoTrimMemory,
                    onCheckedChange = { checked ->
                        SettingsRepository.updateGamingSettings { it.copy(autoTrimMemory = checked) }
                    }
                )
                HorizontalDivider(color = UltraGlass)
                GamingToggleRow(
                    title = "Thermal Throttle Guard",
                    subtitle = "Warn if battery temperature exceeds 42°C",
                    checked = gamingSettings.thermalThrottleGuard,
                    onCheckedChange = { checked ->
                        SettingsRepository.updateGamingSettings { it.copy(thermalThrottleGuard = checked) }
                    }
                )
            }
        }

        // Launch Free Fire
        Button(
            onClick = {
                onEnsureFloatingActive()
                if (gamingSettings.autoTrimMemory) {
                    System.gc()
                }
                if (ffPackage != null) {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(ffPackage)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                    }
                } else {
                    statusMessage = "Free Fire is not installed on this device. Floating Recorder is ready for any game."
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = UltraBlack)
        ) {
            Text(
                text = if (ffPackage != null) "LAUNCH FREE FIRE + FLOATING RECORDER" else "START FLOATING GAME RECORDER",
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (statusMessage != null) {
            Text(statusMessage!!, color = ElectricBlue, fontSize = 12.sp)
        }
    }
}

@Composable
private fun GamingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = UltraBlack, checkedTrackColor = ElectricBlue)
        )
    }
}
