package com.ultrarecorder.x.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ResolutionPreset(val label: String, val shortEdge: Int, val longEdge: Int) {
    HD_720P("720p HD", 720, 1280),
    FHD_1080P("1080p FHD", 1080, 1920),
    QHD_1440P("1440p 2K", 1440, 2560),
    UHD_4K("2160p 4K", 2160, 3840)
}

enum class VideoCodecType(val label: String, val mimeType: String) {
    H264("H.264 (AVC)", "video/avc"),
    H265("H.265 (HEVC)", "video/hevc")
}

enum class AudioSourceType(val label: String) {
    NONE("No Audio"),
    MIC("Microphone Only"),
    INTERNAL("Internal Audio (Android 10+)"),
    INTERNAL_AND_MIC("Internal + Microphone")
}

data class RecorderSettings(
    val resolution: ResolutionPreset = ResolutionPreset.FHD_1080P,
    val fps: Int = 60,
    val bitrateMbps: Int = 16,
    val codec: VideoCodecType = VideoCodecType.H264,
    val audioSource: AudioSourceType = AudioSourceType.INTERNAL_AND_MIC,
    val audioSampleRate: Int = 48000,
    val audioBitrateKbps: Int = 192,
    val countdownSeconds: Int = 3
)

data class FloatingSettings(
    val enabled: Boolean = true,
    val hideWhileRecording: Boolean = false,
    val showMinimalIndicator: Boolean = true,
    val opacity: Float = 0.92f,
    val sizeDp: Int = 56,
    val snapToEdge: Boolean = true
)

data class GamingModeSettings(
    val freeFireOptimized: Boolean = true,
    val lowOverheadUi: Boolean = true,
    val autoTrimMemory: Boolean = true,
    val thermalThrottleGuard: Boolean = true
)

object SettingsRepository {
    private const val PREFS_NAME = "ultra_recorder_x_prefs"
    private lateinit var prefs: SharedPreferences

    private val _recorderSettings = MutableStateFlow(RecorderSettings())
    val recorderSettings: StateFlow<RecorderSettings> = _recorderSettings.asStateFlow()

    private val _floatingSettings = MutableStateFlow(FloatingSettings())
    val floatingSettings: StateFlow<FloatingSettings> = _floatingSettings.asStateFlow()

    private val _gamingSettings = MutableStateFlow(GamingModeSettings())
    val gamingSettings: StateFlow<GamingModeSettings> = _gamingSettings.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        val resName = prefs.getString("res", ResolutionPreset.FHD_1080P.name) ?: ResolutionPreset.FHD_1080P.name
        val codecName = prefs.getString("codec", VideoCodecType.H264.name) ?: VideoCodecType.H264.name
        val audioName = prefs.getString("audio_src", AudioSourceType.INTERNAL_AND_MIC.name) ?: AudioSourceType.INTERNAL_AND_MIC.name

        _recorderSettings.value = RecorderSettings(
            resolution = runCatching { ResolutionPreset.valueOf(resName) }.getOrDefault(ResolutionPreset.FHD_1080P),
            fps = prefs.getInt("fps", 60),
            bitrateMbps = prefs.getInt("bitrate_mbps", 16),
            codec = runCatching { VideoCodecType.valueOf(codecName) }.getOrDefault(VideoCodecType.H264),
            audioSource = runCatching { AudioSourceType.valueOf(audioName) }.getOrDefault(AudioSourceType.INTERNAL_AND_MIC),
            audioSampleRate = prefs.getInt("audio_sr", 48000),
            audioBitrateKbps = prefs.getInt("audio_kbps", 192),
            countdownSeconds = prefs.getInt("countdown", 3)
        )

        _floatingSettings.value = FloatingSettings(
            enabled = prefs.getBoolean("float_enabled", true),
            hideWhileRecording = prefs.getBoolean("float_hide_rec", false),
            showMinimalIndicator = prefs.getBoolean("float_min_ind", true),
            opacity = prefs.getFloat("float_opacity", 0.92f),
            sizeDp = prefs.getInt("float_size", 56),
            snapToEdge = prefs.getBoolean("float_snap", true)
        )

        _gamingSettings.value = GamingModeSettings(
            freeFireOptimized = prefs.getBoolean("gm_ff", true),
            lowOverheadUi = prefs.getBoolean("gm_low_ui", true),
            autoTrimMemory = prefs.getBoolean("gm_trim_mem", true),
            thermalThrottleGuard = prefs.getBoolean("gm_thermal", true)
        )
    }

    fun updateRecorderSettings(transform: (RecorderSettings) -> RecorderSettings) {
        val updated = transform(_recorderSettings.value)
        _recorderSettings.value = updated
        prefs.edit()
            .putString("res", updated.resolution.name)
            .putInt("fps", updated.fps)
            .putInt("bitrate_mbps", updated.bitrateMbps)
            .putString("codec", updated.codec.name)
            .putString("audio_src", updated.audioSource.name)
            .putInt("audio_sr", updated.audioSampleRate)
            .putInt("audio_kbps", updated.audioBitrateKbps)
            .putInt("countdown", updated.countdownSeconds)
            .apply()
    }

    fun updateFloatingSettings(transform: (FloatingSettings) -> FloatingSettings) {
        val updated = transform(_floatingSettings.value)
        _floatingSettings.value = updated
        prefs.edit()
            .putBoolean("float_enabled", updated.enabled)
            .putBoolean("float_hide_rec", updated.hideWhileRecording)
            .putBoolean("float_min_ind", updated.showMinimalIndicator)
            .putFloat("float_opacity", updated.opacity)
            .putInt("float_size", updated.sizeDp)
            .putBoolean("float_snap", updated.snapToEdge)
            .apply()
    }

    fun updateGamingSettings(transform: (GamingModeSettings) -> GamingModeSettings) {
        val updated = transform(_gamingSettings.value)
        _gamingSettings.value = updated
        prefs.edit()
            .putBoolean("gm_ff", updated.freeFireOptimized)
            .putBoolean("gm_low_ui", updated.lowOverheadUi)
            .putBoolean("gm_trim_mem", updated.autoTrimMemory)
            .putBoolean("gm_thermal", updated.thermalThrottleGuard)
            .apply()
    }
}
