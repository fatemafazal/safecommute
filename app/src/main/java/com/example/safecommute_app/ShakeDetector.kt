package com.example.safecommute_app

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * ShakeDetector class for detecting phone shake gestures
 * Uses accelerometer sensor to detect sudden movements
 * Suitable for triggering emergency SOS alerts
 */
class ShakeDetector(
    private val sensorManager: SensorManager,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {

    // Acceleration threshold for shake detection (m/s^2)
    // Adjust this value to make shake detection more/less sensitive
    private val SHAKE_THRESHOLD = 15.0f

    // Minimum time between shake detections (milliseconds)
    // Prevents multiple triggers from a single shake
    private val SHAKE_TIMEOUT = 1000L

    // Timestamp of the last detected shake
    private var lastShakeTime = 0L

    // Previous accelerometer values for calculating acceleration change
    private var lastX = 0f
    private var lastY = 0f
    private var lastZ = 0f

    // Flag to track if listener is registered
    private var isListening = false

    /**
     * Start listening for shake events
     * Registers the sensor listener with accelerometer sensor
     */
    fun start() {
        if (!isListening) {
            val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accelerometer != null) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
                isListening = true
            }
        }
    }

    /**
     * Stop listening for shake events
     * Unregisters the sensor listener
     */
    fun stop() {
        if (isListening) {
            sensorManager.unregisterListener(this)
            isListening = false
        }
    }

    /**
     * Called when sensor values change
     * Implements shake detection algorithm using acceleration threshold
     */
    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) {
            return
        }

        val currentTime = System.currentTimeMillis()

        // Check if enough time has passed since last shake detection
        if (currentTime - lastShakeTime > SHAKE_TIMEOUT) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            // Calculate acceleration change (difference from previous values)
            val deltaX = Math.abs(x - lastX)
            val deltaY = Math.abs(y - lastY)
            val deltaZ = Math.abs(z - lastZ)

            // Calculate total acceleration change
            val acceleration = Math.sqrt(
                (deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ).toDouble()
            ).toFloat()

            // Check if acceleration exceeds threshold
            if (acceleration > SHAKE_THRESHOLD) {
                // Shake detected - update timestamp and trigger callback
                lastShakeTime = currentTime
                onShakeDetected()
            }

            // Update previous values for next calculation
            lastX = x
            lastY = y
            lastZ = z
        }
    }

    /**
     * Called when sensor accuracy changes
     * Not used in simple shake detection implementation
     */
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not used in simple implementation
    }
}


