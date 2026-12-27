package com.ultrarecorder.x.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.ultrarecorder.x.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

class FloatingRecorderService : Service() {

    companion object {
        const val ACTION_SHOW = "com.ultrarecorder.x.floating.SHOW"
        const val ACTION_HIDE = "com.ultrarecorder.x.floating.HIDE"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private var rootView: LinearLayout? = null
    private var dotView: View? = null
    private var labelView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createFloatingView()
        RecordingStateHolder.setFloatingRunning(true)

        scope.launch {
            combine(
                RecordingStateHolder.state,
                SettingsRepository.floatingSettings
            ) { recState, floatSettings ->
                recState to floatSettings
            }.collect { (recState, floatSettings) ->
                updateFloatingAppearance(recState, floatSettings)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> stopSelf()
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingView() {
        val density = resources.displayMetrics.density
        val sizePx = (56 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding((12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 100f * density
                setColor(Color.parseColor("#E60A0E17"))
                setStroke((2 * density).toInt(), Color.parseColor("#00E5FF"))
            }
            elevation = 12f * density
        }

        val dot = View(this).apply {
            val dSize = (14 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(dSize, dSize)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00E5FF"))
            }
        }

        val label = TextView(this).apply {
            text = "REC"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding((8 * density).toInt(), 0, 0, 0)
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FF2E54"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding((12 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    stopSelf()
                }
                true
            }
        }

        container.addView(dot)
        container.addView(label)
        container.addView(closeBtn)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            sizePx.coerceAtLeast(WindowManager.LayoutParams.WRAP_CONTENT),
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 300
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onFloatingButtonClicked()
                    } else if (SettingsRepository.floatingSettings.value.snapToEdge) {
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + container.width / 2 < screenW / 2) 16 else screenW - container.width - 16
                        windowManager.updateViewLayout(container, params)
                    }
                    true
                }
                else -> false
            }
        }

        rootView = container
        dotView = dot
        labelView = label
        layoutParams = params

        windowManager.addView(container, params)
    }

    private fun onFloatingButtonClicked() {
        val currentStatus = RecordingStateHolder.state.value.status
        if (currentStatus == RecordStatus.RECORDING) {
            val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_STOP
            }
            startService(stopIntent)
        } else {
            val permIntent = Intent(this, ProjectionPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(permIntent)
        }
    }

    private fun updateFloatingAppearance(
        recState: RecordingUiState,
        floatSettings: com.ultrarecorder.x.data.FloatingSettings
    ) {
        val container = rootView ?: return
        val dot = dotView ?: return
        val label = labelView ?: return

        val isRec = recState.status == RecordStatus.RECORDING
        container.alpha = floatSettings.opacity

        if (isRec && floatSettings.hideWhileRecording) {
            container.visibility = View.GONE
            return
        } else {
            container.visibility = View.VISIBLE
        }

        val dotBg = dot.background as? GradientDrawable
        val containerBg = container.background as? GradientDrawable
        val density = resources.displayMetrics.density

        if (isRec) {
            dotBg?.setColor(Color.parseColor("#FF2E54"))
            containerBg?.setStroke((2 * density).toInt(), Color.parseColor("#FF2E54"))
            val m = recState.elapsedSeconds / 60
            val s = recState.elapsedSeconds % 60
            label.text = if (floatSettings.showMinimalIndicator) {
                String.format(Locale.US, "%02d:%02d", m, s)
            } else {
                "STOP"
            }
        } else {
            dotBg?.setColor(Color.parseColor("#00E5FF"))
            containerBg?.setStroke((2 * density).toInt(), Color.parseColor("#00E5FF"))
            label.text = "REC"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        RecordingStateHolder.setFloatingRunning(false)
        rootView?.let { runCatching { windowManager.removeView(it) } }
        rootView = null
        scope.cancel()
    }
}
