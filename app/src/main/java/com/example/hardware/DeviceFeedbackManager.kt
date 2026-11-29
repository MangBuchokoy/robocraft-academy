package com.example.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.sqrt

class DeviceFeedbackManager(context: Context) {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var listener: SensorEventListener? = null
    private var lastTriggerMs: Long = 0L

    val hasAccelerometer: Boolean get() = accelerometer != null

    fun startAccelerometer(onDisturbance: (lateralG: Float, verticalShakeG: Float) -> Unit) {
        val sm = sensorManager ?: return
        val sensor = accelerometer ?: return
        stopAccelerometer()

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax = event.values.getOrNull(0) ?: 0f
                val ay = event.values.getOrNull(1) ?: 0f
                val az = event.values.getOrNull(2) ?: 0f
                val totalMag = sqrt(ax * ax + ay * ay + az * az)
                val shakeDelta = (totalMag - SensorManager.GRAVITY_EARTH).coerceIn(-12f, 12f)
                val lateralTilt = (ax / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                onDisturbance(lateralTilt, shakeDelta)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = sensorListener
        sm.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stopAccelerometer() {
        val sm = sensorManager ?: return
        listener?.let { sm.unregisterListener(it) }
        listener = null
    }

    fun pulseImpact(heavy: Boolean = false) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 90L) return
        lastTriggerMs = now

        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val duration = if (heavy) 55L else 22L
            val amplitude = if (heavy) 210 else 110
            vib.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(if (heavy) 55L else 22L)
        }
    }

    fun pulseSuccess() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0L, 28L, 45L, 45L)
            val amplitudes = intArrayOf(0, 120, 0, 190)
            vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(60L)
        }
    }
}
