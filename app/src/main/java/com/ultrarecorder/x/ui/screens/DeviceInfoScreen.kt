package com.ultrarecorder.x.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultrarecorder.x.hardware.DeviceCapabilities
import com.ultrarecorder.x.hardware.TelemetrySnapshot
import com.ultrarecorder.x.ui.theme.*

@Composable
fun DeviceInfoScreen(
    capabilities: DeviceCapabilities,
    telemetry: TelemetrySnapshot
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Device & Performance Info", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Hardware Overview", color = ElectricBlue, fontWeight = FontWeight.Bold)
                InfoLine("Model", capabilities.deviceModel)
                InfoLine("OS", capabilities.androidVersion)
                InfoLine("CPU Cores", "${capabilities.cpuCores}")
                InfoLine("Total RAM", "${"%.2f".format(capabilities.totalRamGb)} GB")
                InfoLine("Display", "${capabilities.screenWidth}x${capabilities.screenHeight} @ ${capabilities.maxDisplayRefreshRate}Hz")
                InfoLine("Refresh Rates", capabilities.supportedRefreshRates.joinToString(", ") { "${it}Hz" })
                InfoLine("Free Storage", "${"%.2f".format(telemetry.freeStorageGb)} GB")
                InfoLine("Battery", "${telemetry.batteryLevel}% • ${telemetry.batteryTempC}°C")
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hardware Video Encoders", color = ElectricBlue, fontWeight = FontWeight.Bold)
                capabilities.encoders.forEach { enc ->
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            "${enc.name} (${enc.mimeType})",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${if (enc.isHardwareAccelerated) "Hardware" else "Software"} • Max ${enc.maxWidth}x${enc.maxHeight} • ${enc.maxFpsAt1080p}fps@1080p",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondary, fontSize = 13.sp)
        Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
