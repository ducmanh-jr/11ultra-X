package com.ducmanh.ultra11x.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import com.ducmanh.ultra11x.data.RearBatteryState
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlin.math.abs

class RearToolsController(private val context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var backCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == backCameraId) {
                RearHubRepository.setTorchEnabled(enabled)
            }
        }
    }

    fun register() {
        backCameraId = findBackFlashCameraId()
        try {
            cameraManager.registerTorchCallback(torchCallback, null)
        } catch (_: Exception) {
        }
        refreshBattery()
    }

    fun unregister() {
        try {
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    fun toggleTorch() {
        val camId = backCameraId ?: findBackFlashCameraId()?.also { backCameraId = it } ?: return
        val next = !RearHubRepository.torchEnabled.value
        try {
            cameraManager.setTorchMode(camId, next)
            RearHubRepository.setTorchEnabled(next)
        } catch (_: Exception) {
        }
    }

    fun refreshBattery() {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val rawVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val voltageMv = if (rawVoltage > 100_000) rawVoltage / 1000f else rawVoltage.toFloat()

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (abs(rawCurrent) > 20_000) rawCurrent / 1000f else rawCurrent.toFloat()
        val watts = (abs(currentMa) * voltageMv) / 1_000_000f

        RearHubRepository.setBatteryState(
            RearBatteryState(
                levelPercent = pct,
                isCharging = isCharging,
                wattageWatts = watts,
                tempCelsius = tempTenths / 10f
            )
        )
    }

    private fun findBackFlashCameraId(): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                facing == CameraCharacteristics.LENS_FACING_BACK && hasFlash
            }
        } catch (_: Exception) {
            null
        }
    }
}
