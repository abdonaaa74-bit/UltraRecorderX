package com.ultrarecorder.x

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ultrarecorder.x.data.SettingsRepository
import com.ultrarecorder.x.hardware.DeviceCapabilityDetector
import com.ultrarecorder.x.hardware.SystemTelemetry
import com.ultrarecorder.x.service.FloatingRecorderService
import com.ultrarecorder.x.service.RecordStatus
import com.ultrarecorder.x.service.RecordingStateHolder
import com.ultrarecorder.x.service.ScreenRecordService
import com.ultrarecorder.x.ui.screens.*
import com.ultrarecorder.x.ui.theme.*
import kotlinx.coroutines.delay

enum class AppScreen(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Default.Home),
    GAMING("Gaming", Icons.Default.SportsEsports),
    LIBRARY("Videos", Icons.Default.VideoLibrary),
    RECORD_SETTINGS("Video", Icons.Default.Tune),
    AUDIO_SETTINGS("Audio", Icons.Default.Mic),
    FLOATING_SETTINGS("Floating", Icons.Default.ControlCamera),
    DEVICE_INFO("Device", Icons.Default.Memory)
}

class MainActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_RESULT_DATA, result.data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNecessaryPermissions()

        setContent {
            UltraRecorderXTheme {
                val context = LocalContext.current
                val capabilities = remember { DeviceCapabilityDetector.detect(context) }
                var telemetry by remember { mutableStateOf(SystemTelemetry.capture(context)) }
                val recState by RecordingStateHolder.state.collectAsState()
                var currentScreen by remember { mutableStateOf(AppScreen.DASHBOARD) }

                LaunchedEffect(Unit) {
                    while (true) {
                        telemetry = SystemTelemetry.capture(context)
                        delay(2000L)
                    }
                }

                val toggleRecord: () -> Unit = {
                    if (recState.status == RecordStatus.RECORDING) {
                        startService(Intent(context, ScreenRecordService::class.java).apply {
                            action = ScreenRecordService.ACTION_STOP
                        })
                    } else {
                        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        projectionLauncher.launch(mgr.createScreenCaptureIntent())
                    }
                }

                val toggleFloating: () -> Unit = {
                    if (!Settings.canDrawOverlays(context)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        startActivity(intent)
                    } else if (recState.floatingServiceRunning) {
                        stopService(Intent(context, FloatingRecorderService::class.java))
                    } else {
                        startService(Intent(context, FloatingRecorderService::class.java))
                    }
                }

                val ensureFloatingActive: () -> Unit = {
                    if (Settings.canDrawOverlays(context) && !recState.floatingServiceRunning) {
                        startService(Intent(context, FloatingRecorderService::class.java))
                    }
                }

                Scaffold(
                    containerColor = UltraBlack,
                    bottomBar = {
                        NavigationBar(
                            containerColor = UltraSurface,
                            tonalElevation = 0.dp
                        ) {
                            AppScreen.entries.forEach { screen ->
                                NavigationBarItem(
                                    selected = currentScreen == screen,
                                    onClick = { currentScreen = screen },
                                    icon = { Icon(screen.icon, contentDescription = screen.label) },
                                    label = { Text(screen.label, fontSize = 9.sp, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricBlue,
                                        selectedTextColor = ElectricBlue,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.15f)
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(UltraBlack)
                            .padding(innerPadding)
                    ) {
                        when (currentScreen) {
                            AppScreen.DASHBOARD -> DashboardScreen(
                                capabilities = capabilities,
                                telemetry = telemetry,
                                recordingState = recState,
                                onToggleRecord = toggleRecord,
                                onToggleFloating = toggleFloating,
                                onApplySmartSettings = {
                                    SettingsRepository.updateRecorderSettings { capabilities.recommendedSettings }
                                }
                            )
                            AppScreen.GAMING -> GamingModeScreen(
                                capabilities = capabilities,
                                telemetry = telemetry,
                                onEnsureFloatingActive = ensureFloatingActive
                            )
                            AppScreen.LIBRARY -> VideoLibraryScreen()
                            AppScreen.RECORD_SETTINGS -> RecordingSettingsScreen(capabilities = capabilities)
                            AppScreen.AUDIO_SETTINGS -> AudioSettingsScreen()
                            AppScreen.FLOATING_SETTINGS -> FloatingSettingsScreen(
                                floatingRunning = recState.floatingServiceRunning,
                                onToggleFloating = toggleFloating
                            )
                            AppScreen.DEVICE_INFO -> DeviceInfoScreen(
                                capabilities = capabilities,
                                telemetry = telemetry
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestNecessaryPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
