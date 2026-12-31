package com.example.vision

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class DeviceTiltState(
    val pitchDegrees: Float = 0f,     // Deviation from vertical upright (0° = straight vertical)
    val rollDegrees: Float = 0f,      // Side-to-side tilt (0° = level horizon)
    val isLevel: Boolean = true,
    val sensorAvailable: Boolean = true,
) {
    val statusLabel: String
        get() = when {
            !sensorAvailable -> "Manual Level"
            isLevel -> "Level Locked"
            abs(pitchDegrees) > 6f -> if (pitchDegrees > 0) "Tilt Phone Up" else "Tilt Phone Down"
            else -> "Straighten Horizon"
        }
}

fun observeDeviceTilt(context: Context): Flow<DeviceTiltState> = callbackFlow {
    val appContext = context.applicationContext
    val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    if (sensorManager == null || accelerometer == null) {
        trySend(DeviceTiltState(isLevel = true, sensorAvailable = false))
        awaitClose { }
        return@callbackFlow
    }

    val displayManager = appContext.getSystemService(DisplayManager::class.java)
    var smoothedPitch = 0f
    var smoothedRoll = 0f
    val alpha = 0.22f

    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val rotation = displayManager
                ?.getDisplay(Display.DEFAULT_DISPLAY)
                ?.rotation ?: Surface.ROTATION_0

            val rawX = event.values[0]
            val rawY = event.values[1]
            val rawZ = event.values[2]

            val (x, y) = when (rotation) {
                Surface.ROTATION_90 -> -rawY to rawX
                Surface.ROTATION_180 -> -rawX to -rawY
                Surface.ROTATION_270 -> rawY to -rawX
                else -> rawX to rawY
            }

            val normXY = sqrt(x * x + y * y).coerceAtLeast(0.001f)
            // When held vertically upright for a selfie, z ≈ 0 and y ≈ 9.81
            val pitch = Math.toDegrees(atan2(rawZ.toDouble(), normXY.toDouble())).toFloat()
            val roll = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()

            smoothedPitch = smoothedPitch + alpha * (pitch - smoothedPitch)
            smoothedRoll = smoothedRoll + alpha * (roll - smoothedRoll)

            val level = abs(smoothedPitch) <= 6.0f && abs(smoothedRoll) <= 5.0f
            trySend(
                DeviceTiltState(
                    pitchDegrees = smoothedPitch,
                    rollDegrees = smoothedRoll,
                    isLevel = level,
                    sensorAvailable = true,
                )
            )
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
    awaitClose { sensorManager.unregisterListener(listener) }
}
