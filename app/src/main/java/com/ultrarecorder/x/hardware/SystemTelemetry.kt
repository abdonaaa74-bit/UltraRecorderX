package com.ultrarecorder.x.hardware

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.io.RandomAccessFile

data class TelemetrySnapshot(
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val ramUsagePercent: Int,
    val batteryLevel: Int,
    val batteryTempC: Float,
    val isCharging: Boolean,
    val cpuUsagePercent: Int,
    val freeStorageGb: Double
)

object SystemTelemetry {
    private var lastCpuTotal: Long = 0L
    private var lastCpuIdle: Long = 0L

    fun capture(context: Context): TelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = if (totalMb > 0) ((usedMb * 100) / totalMb).toInt() else 0

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10.0f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cpuPct = readCpuUsagePercent()

        val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val stat = StatFs(moviesDir.path)
        val freeBytes = stat.availableBytes
        val freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0)

        return TelemetrySnapshot(
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramUsagePercent = ramPct,
            batteryLevel = batteryPct,
            batteryTempC = tempC,
            isCharging = isCharging,
            cpuUsagePercent = cpuPct,
            freeStorageGb = freeGb
        )
    }

    private fun readCpuUsagePercent(): Int {
        return try {
            RandomAccessFile("/proc/stat", "r").use { reader ->
                val line = reader.readLine() ?: return 0
                val toks = line.trim().split(Regex("\\s+"))
                if (toks.size < 5) return 0
                val user = toks[1].toLong()
                val nice = toks[2].toLong()
                val system = toks[3].toLong()
                val idle = toks[4].toLong()
                val iowait = toks.getOrNull(5)?.toLongOrNull() ?: 0L
                val irq = toks.getOrNull(6)?.toLongOrNull() ?: 0L
                val softirq = toks.getOrNull(7)?.toLongOrNull() ?: 0L

                val total = user + nice + system + idle + iowait + irq + softirq
                val diffTotal = total - lastCpuTotal
                val diffIdle = idle - lastCpuIdle

                lastCpuTotal = total
                lastCpuIdle = idle

                if (diffTotal <= 0) 0 else (((diffTotal - diffIdle) * 100) / diffTotal).toInt().coerceIn(0, 100)
            }
        } catch (_: Exception) {
            0
        }
    }
}
