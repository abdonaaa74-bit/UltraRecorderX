package com.ultrarecorder.x.hardware

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import com.ultrarecorder.x.data.RecorderSettings
import com.ultrarecorder.x.data.ResolutionPreset
import com.ultrarecorder.x.data.VideoCodecType
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class EncoderDetail(
    val name: String,
    val mimeType: String,
    val isHardwareAccelerated: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxFpsAt1080p: Int
)

data class DeviceCapabilities(
    val deviceModel: String,
    val androidVersion: String,
    val cpuCores: Int,
    val totalRamGb: Double,
    val screenWidth: Int,
    val screenHeight: Int,
    val maxDisplayRefreshRate: Int,
    val supportedRefreshRates: List<Int>,
    val supportedResolutions: List<ResolutionPreset>,
    val supportedFpsOptions: List<Int>,
    val h264HardwareSupported: Boolean,
    val h265HardwareSupported: Boolean,
    val encoders: List<EncoderDetail>,
    val recommendedSettings: RecorderSettings
)

object DeviceCapabilityDetector {

    fun detect(context: Context): DeviceCapabilities {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)

        val supportedModes = display?.supportedModes ?: emptyArray()
        val refreshRates = supportedModes
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()
            .ifEmpty { listOf(60) }

        val maxRefresh = refreshRates.maxOrNull() ?: 60

        val currentMode = display?.mode
        val rawW = currentMode?.physicalWidth ?: context.resources.displayMetrics.widthPixels
        val rawH = currentMode?.physicalHeight ?: context.resources.displayMetrics.heightPixels
        val shortEdge = min(rawW, rawH)
        val longEdge = max(rawW, rawH)

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)

        val encoders = inspectEncoders()
        val h264Hw = encoders.any { it.mimeType == "video/avc" && it.isHardwareAccelerated }
        val h265Hw = encoders.any { it.mimeType == "video/hevc" && it.isHardwareAccelerated }

        val maxEncoderShortEdge = encoders.maxOfOrNull { min(it.maxWidth, it.maxHeight) } ?: 1080
        val maxEncoderLongEdge = encoders.maxOfOrNull { max(it.maxWidth, it.maxHeight) } ?: 1920

        val supportedResolutions = ResolutionPreset.entries.filter { preset ->
            preset.shortEdge <= max(shortEdge, 1080) &&
                preset.shortEdge <= maxEncoderShortEdge &&
                preset.longEdge <= maxEncoderLongEdge
        }.ifEmpty { listOf(ResolutionPreset.HD_720P) }

        val candidateFps = listOf(30, 60, 90, 120, 180)
        val supportedFps = candidateFps.filter { fps ->
            fps <= maxRefresh
        }.ifEmpty { listOf(30, 60) }

        val recommendedRes = when {
            totalRamGb >= 7.5 && supportedResolutions.contains(ResolutionPreset.FHD_1080P) -> ResolutionPreset.FHD_1080P
            totalRamGb >= 5.5 && supportedResolutions.contains(ResolutionPreset.FHD_1080P) -> ResolutionPreset.FHD_1080P
            else -> ResolutionPreset.HD_720P
        }

        val recommendedFps = when {
            totalRamGb >= 7.5 && supportedFps.contains(90) -> 90
            supportedFps.contains(60) -> 60
            else -> supportedFps.last()
        }

        val recommendedCodec = if (h265Hw && totalRamGb >= 6.0) VideoCodecType.H265 else VideoCodecType.H264
        val recommendedBitrate = when (recommendedRes) {
            ResolutionPreset.UHD_4K -> 36
            ResolutionPreset.QHD_1440P -> 24
            ResolutionPreset.FHD_1080P -> if (recommendedFps >= 90) 20 else 16
            ResolutionPreset.HD_720P -> 10
        }

        return DeviceCapabilities(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamGb = totalRamGb,
            screenWidth = rawW,
            screenHeight = rawH,
            maxDisplayRefreshRate = maxRefresh,
            supportedRefreshRates = refreshRates,
            supportedResolutions = supportedResolutions,
            supportedFpsOptions = supportedFps,
            h264HardwareSupported = h264Hw,
            h265HardwareSupported = h265Hw,
            encoders = encoders,
            recommendedSettings = RecorderSettings(
                resolution = recommendedRes,
                fps = recommendedFps,
                bitrateMbps = recommendedBitrate,
                codec = recommendedCodec
            )
        )
    }

    private fun inspectEncoders(): List<EncoderDetail> {
        val list = mutableListOf<EncoderDetail>()
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        for (info in codecList.codecInfos) {
            if (!info.isEncoder) continue
            for (type in info.supportedTypes) {
                if (type.equals("video/avc", ignoreCase = true) ||
                    type.equals("video/hevc", ignoreCase = true)
                ) {
                    val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
                    val videoCaps = caps.videoCapabilities ?: continue
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated
                    } else {
                        !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                            !info.name.startsWith("c2.android.", ignoreCase = true)
                    }
                    val maxW = videoCaps.supportedWidths.upper
                    val maxH = videoCaps.supportedHeights.upper
                    val fps1080 = runCatching {
                        videoCaps.getSupportedFrameRatesFor(1920, 1080).upper.roundToInt()
                    }.getOrElse { 60 }

                    list.add(
                        EncoderDetail(
                            name = info.name,
                            mimeType = type.lowercase(),
                            isHardwareAccelerated = isHw,
                            maxWidth = maxW,
                            maxHeight = maxH,
                            maxFpsAt1080p = fps1080
                        )
                    )
                }
            }
        }
        return list
    }
}
