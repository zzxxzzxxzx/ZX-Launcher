package com.zzxxzzxxzx.zxlauncher.effects

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.SystemClock
import android.provider.MediaStore
import android.widget.Toast
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.lawnchair.LawnchairLauncher
import app.lawnchair.gestures.handlers.SleepGestureHandler
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.PanicLockManager
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import kotlin.math.sqrt
import kotlinx.coroutines.launch

/**
 * Listens to TYPE_ACCELEROMETER strictly between onResume() and onPause() of LawnchairLauncher
 * so it consumes zero battery while the screen is off or another app is in the foreground.
 */
@Keep
class ShakeActionController(
    private val launcher: LawnchairLauncher,
) : SensorEventListener {

    private val sensorManager: SensorManager? by lazy {
        launcher.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    private val cameraManager: CameraManager? by lazy {
        launcher.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }

    private var isRegistered = false
    private var screenOffReceiverRegistered = false
    private var torchCallbackRegistered = false
    private var isTorchOn = false
    private var cachedTorchCameraId: String? = null
    private var cachedConfig: ShakeActionConfig = ShakeActionConfig()

    private var lastShakeEventMs = 0L
    private var lastTriggerMs = 0L
    private var shakeCount = 0

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                unregisterSensor()
                unregisterTorchCallbackIfNeeded()
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == cachedTorchCameraId) {
                isTorchOn = enabled
            }
        }
    }

    fun onResume() {
        refreshForPowerState()
    }

    fun refreshForPowerState() {
        if (!launcher.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            unregisterSensor()
            unregisterScreenOffReceiver()
            unregisterTorchCallbackIfNeeded()
            return
        }
        val config = ZxEffectsStorage.ensureLoaded(launcher).shakeAction
        cachedConfig = config
        if (!config.enabled || config.action == ShakeActionType.NONE || SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            unregisterSensor()
            unregisterScreenOffReceiver()
            unregisterTorchCallbackIfNeeded()
            return
        }
        registerScreenOffReceiver()
        registerSensor()
        if (config.action == ShakeActionType.TOGGLE_FLASHLIGHT) {
            registerTorchCallbackIfNeeded()
        } else {
            unregisterTorchCallbackIfNeeded()
        }
    }

    fun onPause() {
        unregisterSensor()
        unregisterScreenOffReceiver()
        unregisterTorchCallbackIfNeeded()
    }

    fun onDestroy() {
        unregisterSensor()
        unregisterScreenOffReceiver()
        unregisterTorchCallbackIfNeeded()
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                launcher,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenOffReceiverRegistered = true
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return
        runCatching { launcher.unregisterReceiver(screenOffReceiver) }
        screenOffReceiverRegistered = false
    }

    private fun registerSensor() {
        if (isRegistered) return
        val sm = sensorManager ?: return
        runCatching {
            val accelerometer = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            sm.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            isRegistered = true
            shakeCount = 0
        }
    }

    private fun unregisterSensor() {
        if (!isRegistered) return
        runCatching { sensorManager?.unregisterListener(this) }
        isRegistered = false
        shakeCount = 0
    }

    private fun registerTorchCallbackIfNeeded() {
        if (torchCallbackRegistered) return
        val cm = cameraManager ?: return
        cachedTorchCameraId = resolveTorchCameraId(cm)
        if (cachedTorchCameraId != null) {
            runCatching {
                cm.registerTorchCallback(torchCallback, null)
                torchCallbackRegistered = true
            }
        }
    }

    private fun unregisterTorchCallbackIfNeeded() {
        if (!torchCallbackRegistered) return
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        torchCallbackRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        if (event.values == null || event.values.size < 3) return
        val config = cachedConfig
        if (!config.enabled || config.action == ShakeActionType.NONE) return

        val gX = event.values[0] / SensorManager.GRAVITY_EARTH
        val gY = event.values[1] / SensorManager.GRAVITY_EARTH
        val gZ = event.values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)

        // Map sensitivity [0.0..1.0] -> G-force threshold [3.2f..1.65f]
        val clampedSensitivity = config.sensitivity.coerceIn(0f, 1f)
        val threshold = 3.2f - (clampedSensitivity * 1.55f)

        if (gForce < threshold) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < COOLDOWN_MS) return

        val elapsedSinceLastPeak = now - lastShakeEventMs
        if (shakeCount > 0 && elapsedSinceLastPeak < MIN_PEAK_GAP_MS) {
            return
        }
        if (elapsedSinceLastPeak > SHAKE_WINDOW_MS) {
            shakeCount = 0
        }
        lastShakeEventMs = now
        shakeCount++

        if (shakeCount >= REQUIRED_SHAKE_PEAKS) {
            shakeCount = 0
            lastTriggerMs = now
            executeAction(config.action)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun executeAction(action: ShakeActionType) {
        if (launcher.isFinishing || launcher.isDestroyed) return
        when (action) {
            ShakeActionType.NONE -> Unit
            ShakeActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight()
            ShakeActionType.OPEN_CAMERA -> openCamera()
            ShakeActionType.LOCK_SCREEN -> lockScreen()
            ShakeActionType.GO_TO_FIRST_HOME -> goToFirstHomePage()
            ShakeActionType.PANIC_LOCK -> PanicLockManager.triggerPanicLock(launcher)
        }
    }

    private fun toggleFlashlight() {
        val cm = cameraManager ?: return
        val cameraId = cachedTorchCameraId ?: resolveTorchCameraId(cm).also { cachedTorchCameraId = it }
        if (cameraId == null) {
            Toast.makeText(launcher, R.string.zx_shake_flashlight_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        val nextState = !isTorchOn
        try {
            cm.setTorchMode(cameraId, nextState)
            isTorchOn = nextState
            Toast.makeText(
                launcher,
                if (nextState) R.string.zx_shake_flashlight_on else R.string.zx_shake_flashlight_off,
                Toast.LENGTH_SHORT,
            ).show()
        } catch (_: Exception) {
            Toast.makeText(launcher, R.string.zx_shake_flashlight_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openCamera() {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            launcher.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(launcher, R.string.zx_shake_camera_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun lockScreen() {
        launcher.lifecycleScope.launch {
            runCatching {
                SleepGestureHandler(launcher).onTrigger(launcher)
            }
        }
    }

    private fun goToFirstHomePage() {
        launcher.runOnUiThread {
            if (launcher.isDestroyed || launcher.isFinishing) return@runOnUiThread
            runCatching {
                if (!launcher.isInState(LauncherState.NORMAL)) {
                    launcher.stateManager.goToState(LauncherState.NORMAL)
                }
                launcher.workspace?.snapToPage(0)
            }
        }
    }

    private fun resolveTorchCameraId(cm: CameraManager): String? {
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    companion object {
        private const val SHAKE_WINDOW_MS = 500L
        private const val MIN_PEAK_GAP_MS = 100L
        private const val COOLDOWN_MS = 1200L
        private const val REQUIRED_SHAKE_PEAKS = 2
    }
}
