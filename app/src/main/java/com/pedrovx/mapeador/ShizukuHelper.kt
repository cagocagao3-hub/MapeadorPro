package com.pedrovx.mapeador

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice

object ShizukuHelper {

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun checkPeripheralsConnected(context: Context): Pair<Boolean, Boolean> {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val deviceIds = inputManager.inputDeviceIds
        var hasRealKeyboard = false
        var hasRealMouse = false

        for (id in deviceIds) {
            val device = inputManager.getInputDevice(id) ?: continue
            if (device.isVirtual) continue
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !device.isExternal) continue

            val sources = device.sources
            if ((sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            ) {
                hasRealKeyboard = true
            }
            if ((sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                hasRealMouse = true
            }
        }
        return Pair(hasRealKeyboard, hasRealMouse)
    }

    // Injeção de Toque instantânea via ADB/Shizuku Shell
    fun injectTap(x: Int, y: Int) {
        try {
            Runtime.getRuntime().exec(arrayOf("sh", "-c", "input tap $x $y"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Injeção de Mouse Look / Giro de Câmera 360 fluido
    fun injectSwipe(startX: Float, startY: Float, endX: Float, endY: Float) {
        try {
            Runtime.getRuntime().exec(arrayOf("sh", "-c", "input swipe ${startX.toInt()} ${startY.toInt()} ${endX.toInt()} ${endY.toInt()} 15"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
