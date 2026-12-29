package com.alum.app

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log

/** The phone's flashlight, dimmed where the hardware supports it (Android 13+ on some phones). */
class Torch(context: Context) {

    private val manager = context.getSystemService(CameraManager::class.java)
    private var cameraId: String? = null
    private var maxLevel = 1

    /** The step last sent to the hardware; 0 is off. */
    private var currentStep = 0

    init {
        try {
            cameraId = manager.cameraIdList
                .filter { hasFlash(it) }
                .let { ids -> ids.find { isBackFacing(it) } ?: ids.firstOrNull() }
            cameraId?.let { id ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    maxLevel = manager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                }
            }
        } catch (e: CameraAccessException) {
            Log.w(TAG, "Couldn't look up the flashlight", e)
        }
    }

    val isAvailable: Boolean get() = cameraId != null
    val canDim: Boolean get() = maxLevel > 1

    /** Follows [level] when dimmable. Otherwise stays off until the alarm [isDue]. */
    fun set(level: Float, isDue: Boolean) {
        val step = if (canDim) torchStep(level, maxLevel) else if (isDue) 1 else 0
        apply(step)
    }

    fun off() = apply(0)

    private fun apply(step: Int) {
        val id = cameraId ?: return
        if (step == currentStep) return
        try {
            if (step > 0 && canDim && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.turnOnTorchWithStrengthLevel(id, step)
            } else {
                manager.setTorchMode(id, step > 0)
            }
            currentStep = step
        } catch (e: CameraAccessException) {
            // Another app is using the camera. The next update tries again.
            Log.w(TAG, "Flashlight is busy", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Flashlight rejected step $step", e)
        }
    }

    private fun hasFlash(id: String) =
        manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

    private fun isBackFacing(id: String) =
        manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
            CameraCharacteristics.LENS_FACING_BACK

    private companion object {
        const val TAG = "Torch"
    }
}
