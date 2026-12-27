package com.ultrarecorder.x.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.ultrarecorder.x.MainActivity
import com.ultrarecorder.x.R
import com.ultrarecorder.x.data.AudioSourceType
import com.ultrarecorder.x.data.RecorderSettings
import com.ultrarecorder.x.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ScreenRecordService : Service() {

    companion object {
        const val ACTION_START = "com.ultrarecorder.x.action.START_RECORDING"
        const val ACTION_STOP = "com.ultrarecorder.x.action.STOP_RECORDING"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private const val CHANNEL_ID = "ultra_recorder_channel"
        private const val NOTIF_ID = 1001
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isRecording = AtomicBoolean(false)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var mediaMuxer: MediaMuxer? = null
    private var inputSurface: Surface? = null

    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false
    private val muxerLock = Any()

    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var outputFilePath: String = ""

    private var timerJob: Job? = null
    private var videoDrainJob: Job? = null
    private var audioJob: Job? = null

    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (isRecording.get()) return START_NOT_STICKY
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    startForegroundWithType()
                    startRecording(resultCode, resultData)
                } else {
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                stopRecording()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithType() {
        val notification = buildNotification("Recording in progress...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMicPerm) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIF_ID, notification, type)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(resultCode: Int, resultData: Intent) {
        try {
            val settings = SettingsRepository.recorderSettings.value
            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = projectionManager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection is null")
            mediaProjection = projection

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (isRecording.get()) {
                        stopRecording()
                    }
                }
            }, null)

            val (width, height, density) = computeTargetDimensions(settings)
            prepareOutputMuxer()

            // Video Encoder
            val videoFormat = MediaFormat.createVideoFormat(settings.codec.mimeType, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, settings.bitrateMbps * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, settings.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val vEncoder = MediaCodec.createEncoderByType(settings.codec.mimeType)
            vEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = vEncoder.createInputSurface()
            vEncoder.start()
            videoEncoder = vEncoder

            // Audio Encoder (only if enabled AND AudioRecord initializes)
            var useAudio = settings.audioSource != AudioSourceType.NONE
            if (useAudio) {
                useAudio = setupAudioPipeline(settings, projection)
            }

            virtualDisplay = projection.createVirtualDisplay(
                "UltraRecorderX_Display",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                null
            )

            isRecording.set(true)
            RecordingStateHolder.setRecording(true)
            startTimer()
            startVideoDrainLoop(vEncoder, hasAudio = useAudio)
        } catch (e: Exception) {
            RecordingStateHolder.setError(e.message ?: "Failed to start recording")
            stopRecording()
        }
    }

    private fun computeTargetDimensions(settings: RecorderSettings): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val isLandscape = metrics.widthPixels > metrics.heightPixels
        val targetW = if (isLandscape) settings.resolution.longEdge else settings.resolution.shortEdge
        val targetH = if (isLandscape) settings.resolution.shortEdge else settings.resolution.longEdge
        // Ensure even dimensions for hardware encoders
        val evenW = targetW and 1.inv()
        val evenH = targetH and 1.inv()
        return Triple(evenW, evenH, metrics.densityDpi)
    }

    private fun prepareOutputMuxer() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "UltraRec_$timestamp.mp4"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/UltraRecorder")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry")
            outputUri = uri
            outputPfd = contentResolver.openFileDescriptor(uri, "rw")
                ?: throw IllegalStateException("Failed to open FileDescriptor")
            mediaMuxer = MediaMuxer(outputPfd!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            outputFilePath = "Movies/UltraRecorder/$fileName"
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "UltraRecorder"
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            outputFilePath = file.absolutePath
            mediaMuxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        }
    }

    @SuppressLint("MissingPermission")
    private fun setupAudioPipeline(settings: RecorderSettings, projection: MediaProjection): Boolean {
        val sampleRate = settings.audioSampleRate
        val channelConfig = AudioFormat.CHANNEL_IN_STEREO
        val audioFormat = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat).coerceAtLeast(4096)

        val needMic = settings.audioSource == AudioSourceType.MIC ||
            settings.audioSource == AudioSourceType.INTERNAL_AND_MIC
        val needInternal = (settings.audioSource == AudioSourceType.INTERNAL ||
            settings.audioSource == AudioSourceType.INTERNAL_AND_MIC) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        if (needMic) {
            val rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    minBuf * 2
                )
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                rec.startRecording()
                micRecord = rec
            } else {
                rec?.release()
            }
        }

        if (needInternal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rec = runCatching {
                val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()

                AudioRecord.Builder()
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(audioFormat)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelConfig)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setAudioPlaybackCaptureConfig(playbackConfig)
                    .build()
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                rec.startRecording()
                internalRecord = rec
            } else {
                rec?.release()
            }
        }

        if (micRecord == null && internalRecord == null) {
            return false
        }

        val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, settings.audioBitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
        }

        val aEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        aEncoder.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        aEncoder.start()
        audioEncoder = aEncoder

        audioJob = serviceScope.launch(Dispatchers.IO) {
            val bufferSize = 2048
            val micBuf = ByteArray(bufferSize)
            val intBuf = ByteArray(bufferSize)
            val mixedBuf = ByteArray(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            val startNs = System.nanoTime()

            while (isActive && isRecording.get()) {
                val micBytes = micRecord?.read(micBuf, 0, bufferSize) ?: 0
                val intBytes = internalRecord?.read(intBuf, 0, bufferSize) ?: 0
                val bytesRead = maxOf(micBytes, intBytes)

                if (bytesRead > 0) {
                    if (micBytes > 0 && intBytes > 0) {
                        // Mix 16-bit PCM samples with clamping
                        var i = 0
                        while (i + 1 < bytesRead) {
                            val s1 = ((micBuf[i + 1].toInt() shl 8) or (micBuf[i].toInt() and 0xFF)).toShort().toInt()
                            val s2 = ((intBuf[i + 1].toInt() shl 8) or (intBuf[i].toInt() and 0xFF)).toShort().toInt()
                            val sum = (s1 + s2).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            mixedBuf[i] = (sum and 0xFF).toByte()
                            mixedBuf[i + 1] = ((sum shr 8) and 0xFF).toByte()
                            i += 2
                        }
                    } else if (intBytes > 0) {
                        System.arraycopy(intBuf, 0, mixedBuf, 0, intBytes)
                    } else {
                        System.arraycopy(micBuf, 0, mixedBuf, 0, micBytes)
                    }

                    val inIndex = aEncoder.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuffer = aEncoder.getInputBuffer(inIndex)
                        inBuffer?.clear()
                        inBuffer?.put(mixedBuf, 0, bytesRead)
                        val ptsUs = (System.nanoTime() - startNs) / 1000L
                        aEncoder.queueInputBuffer(inIndex, 0, bytesRead, ptsUs, 0)
                    }
                }

                drainEncoder(aEncoder, bufferInfo, isVideo = false, hasAudio = true)
            }
        }
        return true
    }

    private fun startVideoDrainLoop(vEncoder: MediaCodec, hasAudio: Boolean) {
        videoDrainJob = serviceScope.launch(Dispatchers.IO) {
            val bufferInfo = MediaCodec.BufferInfo()
            while (isActive && isRecording.get()) {
                drainEncoder(vEncoder, bufferInfo, isVideo = true, hasAudio = hasAudio)
            }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        isVideo: Boolean,
        hasAudio: Boolean
    ) {
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 5_000)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val muxer = mediaMuxer ?: return
                        if (isVideo) {
                            videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                        } else {
                            audioTrackIndex = muxer.addTrack(encoder.outputFormat)
                        }
                        val ready = if (hasAudio) {
                            videoTrackIndex >= 0 && audioTrackIndex >= 0
                        } else {
                            videoTrackIndex >= 0
                        }
                        if (ready && !muxerStarted) {
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                }
                outIndex >= 0 -> {
                    val encodedData: ByteBuffer? = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        synchronized(muxerLock) {
                            if (muxerStarted) {
                                val track = if (isVideo) videoTrackIndex else audioTrackIndex
                                if (track >= 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    mediaMuxer?.writeSampleData(track, encodedData, bufferInfo)
                                }
                            }
                        }
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var sec = 0L
            while (isActive && isRecording.get()) {
                RecordingStateHolder.updateElapsed(sec)
                updateNotification("Recording • ${formatTime(sec)}")
                delay(1000L)
                sec++
            }
        }
    }

    private fun stopRecording() {
        if (!isRecording.getAndSet(false)) {
            stopSelf()
            return
        }

        timerJob?.cancel()
        videoDrainJob?.cancel()
        audioJob?.cancel()

        runCatching { micRecord?.stop(); micRecord?.release() }
        micRecord = null
        runCatching { internalRecord?.stop(); internalRecord?.release() }
        internalRecord = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { videoEncoder?.signalEndOfInputStream() }
        runCatching { videoEncoder?.stop(); videoEncoder?.release() }
        videoEncoder = null

        runCatching { audioEncoder?.stop(); audioEncoder?.release() }
        audioEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                runCatching { mediaMuxer?.stop() }
            }
            runCatching { mediaMuxer?.release() }
            mediaMuxer = null
            muxerStarted = false
            videoTrackIndex = -1
            audioTrackIndex = -1
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            outputUri?.let { uri ->
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { contentResolver.update(uri, values, null, null) }
            }
            runCatching { outputPfd?.close() }
            outputPfd = null
        }

        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        if (outputFilePath.isNotEmpty()) {
            RecordingStateHolder.setLastSaved(outputFilePath)
        }
        RecordingStateHolder.setRecording(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ULTRA RECORDER X",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active screen recording status"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ULTRA RECORDER X")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_record_tile)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun updateNotification(contentText: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(contentText))
    }

    private fun formatTime(seconds: Long): String {
        val m = seconds / 60
        val s = seconds % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
