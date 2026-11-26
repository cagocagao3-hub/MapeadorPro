package com.pedrovx.mapeador

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.view.InputDevice
import rikka.shizuku.Shizuku

object ShizukuHelper {

    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return if (isShizukuAvailable()) {
            try {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            } catch (e: Exception) {
                false
            }
        } else {
            false
        }
    }

    fun requestPermission() {
        if (isShizukuAvailable() && !hasPermission()) {
            try {
                Shizuku.requestPermission(0)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Verifica se há Mouse e Teclado conectados via OTG/Bluetooth
    fun checkPeripheralsConnected(context: Context): Pair<Boolean, Boolean> {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val deviceIds = inputManager.inputDeviceIds
        var hasKeyboard = false
        var hasMouse = false

        for (id in deviceIds) {
            val device = inputManager.getInputDevice(id) ?: continue
            val sources = device.sources
            
            // Verifica se tem teclado completo
            if ((sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD && !device.isVirtual) {
                hasKeyboard = true
            }
            // Verifica se tem mouse
            if ((sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE && !device.isVirtual) {
                hasMouse = true
            }
        }
        return Pair(hasKeyboard, hasMouse)
    }

    fun injectTap(x: Int, y: Int) {
        if (!hasPermission()) return
        try {
            Shizuku.newProcess(arrayOf("sh", "-c", "input tap $x $y"), null, null).waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Movimento do Mouse Look (Giro de câmera ultra-rápido via eventos do Linux)
    fun injectMouseMove(dx: Float, dy: Float) {
        if (!hasPermission()) return
        try {
            val moveX = (dx * MapperConfig.sensX).toInt()
            val moveY = (dy * MapperConfig.sensY).toInt()
            // Injeta o movimento relativo no event driver do touchscreen/mouse virtual
            Shizuku.newProcess(arrayOf("sh", "-c", "input swipe 500 500 ${500 + moveX} ${500 + moveY} 10"), null, null).waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
