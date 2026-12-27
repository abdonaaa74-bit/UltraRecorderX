package com.ultrarecorder.x.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.hardware.DeviceCapabilities
import com.ultrarecorder.x.hardware.TelemetrySnapshot
import com.ultrarecorder.x.service.RecordStatus
import com.ultrarecorder.x.service.RecordingUiState
import com.ultrarecorder.x.ui.theme.*
import java.util.Locale

@Composable
fun DashboardScreen(
    capabilities: DeviceCapabilities,
    telemetry: TelemetrySnapshot,
    recordingState: RecordingUiState,
    onToggleRecord: () -> Unit,
    onToggleFloating: () -> Unit,
    onApplySmartSettings: () -> Unit
) {
    val context = LocalContext.current
    val settings by SettingsRepository.recorderSettings.collectAsState()
    val hasOverlayPerm = Settings.canDrawOverlays(context)
    val isRecording = recordingState.status == RecordStatus.RECORDING

    val pulseColor by animateColorAsState(
        targetValue = if (isRecording) RecordRed else ElectricBlue,
        label = "rec_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ULTRA RECORDER X",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "${capabilities.deviceModel} • ${capabilities.maxDisplayRefreshRate}Hz",
                    color = ElectricBlue,
                    fontSize = 12.sp
                )
            }
            Surface(
                color = if (isRecording) RecordRed.copy(alpha = 0.2f) else ElectricBlue.copy(alpha = 0.15f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (isRecording) "REC ${formatDuration(recordingState.elapsedSeconds)}" else "READY",
                    color = pulseColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Main Record Action Card
        GlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(pulseColor.copy(alpha = 0.35f), Color.Transparent)
                            )
                        )
                        .clickable { onToggleRecord() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(pulseColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            contentDescription = "Record",
                            tint = UltraBlack,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = if (isRecording) "Tap to Stop Recording" else "Tap to Start Recording",
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )

                Text(
                    text = "${settings.resolution.label} • ${settings.fps} FPS • ${settings.codec.label} • ${settings.bitrateMbps} Mbps",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Floating Recorder Quick Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Floating External Recorder",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (!hasOverlayPerm) {
                            "Overlay permission required to show over Free Fire"
                        } else if (recordingState.floatingServiceRunning) {
                            "Active over all apps & games"
                        } else {
                            "Tap to launch floating bubble"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = recordingState.floatingServiceRunning,
                    onCheckedChange = { onToggleFloating() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = UltraBlack,
                        checkedTrackColor = ElectricBlue
                    )
                )
            }
        }

        // Live Telemetry Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text("RAM", color = TextSecondary, fontSize = 11.sp)
                    Text(
                        "${telemetry.ramUsagePercent}%",
                        color = ElectricBlue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB", color = TextSecondary, fontSize = 10.sp)
                }
            }
            GlassCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text("TEMP", color = TextSecondary, fontSize = 11.sp)
                    Text(
                        "${telemetry.batteryTempC}°C",
                        color = if (telemetry.batteryTempC > 41f) RecordRed else ElectricBlue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Battery ${telemetry.batteryLevel}%", color = TextSecondary, fontSize = 10.sp)
                }
            }
            GlassCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text("CPU", color = TextSecondary, fontSize = 11.sp)
                    Text(
                        "${telemetry.cpuUsagePercent}%",
                        color = ElectricBlue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${capabilities.cpuCores} Cores", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }

        // Smart Auto-Optimize Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Smart Hardware Profile",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    val rec = capabilities.recommendedSettings
                    Text(
                        "Recommended: ${rec.resolution.label} @ ${rec.fps}FPS (${rec.codec.label})",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = onApplySmartSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = UltraBlack)
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (recordingState.lastSavedPath != null) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Last Saved: ${recordingState.lastSavedPath}",
                    color = ElectricBlue,
                    fontSize = 12.sp
                )
            }
        }

        if (recordingState.lastError != null) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Error: ${recordingState.lastError}",
                    color = RecordRed,
                    fontSize = 12.sp
                )
            }
        }
    }
}

fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
