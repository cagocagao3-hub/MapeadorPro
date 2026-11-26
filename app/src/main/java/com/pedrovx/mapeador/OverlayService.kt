package com.pedrovx.mapeador

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootLayout: FrameLayout
    private var isEditMode = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        rootLayout = FrameLayout(this)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        setupTopMenu()
        windowManager.addView(rootLayout, params)
    }

    private fun setupTopMenu() {
        val menuBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#CC1E1E1E"))
            setPadding(16, 8, 16, 8)
        }

        val btnAddKey = Button(this).apply {
            text = "+ Botão"
            setOnClickListener { addControlView(ControlType.BUTTON, KeyEvent.KEYCODE_Q, "Q") }
        }

        val btnAddJoy = Button(this).apply {
            text = "+ Joystick"
            setOnClickListener { addControlView(ControlType.JOYSTICK, KeyEvent.KEYCODE_W, "WASD") }
        }

        val btnAddMouse = Button(this).apply {
            text = "+ Mira"
            setOnClickListener { addControlView(ControlType.MOUSE_LOOK, KeyEvent.KEYCODE_F1, "MIRA") }
        }

        val btnSens = Button(this).apply {
            text = "Sensi X/Y"
            setOnClickListener { showSensDialog() }
        }

        val btnToggleMode = Button(this).apply {
            text = "Salvar/Jogar"
            setBackgroundColor(Color.parseColor("#00C853"))
            setOnClickListener {
                isEditMode = !isEditMode
                text = if (isEditMode) "Salvar/Jogar" else "Editar HUD"
                updateOverlayFlags()
            }
        }

        menuBar.addView(btnAddKey)
        menuBar.addView(btnAddJoy)
        menuBar.addView(btnAddMouse)
        menuBar.addView(btnSens)
        menuBar.addView(btnToggleMode)

        val menuParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        rootLayout.addView(menuBar, menuParams)
    }

    private fun addControlView(type: ControlType, defaultKey: Int, labelText: String) {
        val size = if (type == ControlType.JOYSTICK) 240 else 120
        val control = MappedControl(
            id = System.currentTimeMillis().toString(),
            type = type,
            keyCode = defaultKey,
            label = labelText,
            x = 400f,
            y = 400f,
            size = size
        )
        MapperConfig.controls.add(control)

        val btnView = TextView(this).apply {
            text = control.label
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#88000000"))
                setStroke(4, if (type == ControlType.MOUSE_LOOK) Color.CYAN else Color.GREEN)
            }
        }

        val lp = FrameLayout.LayoutParams(size, size).apply {
            leftMargin = control.x.toInt()
            topMargin = control.y.toInt()
        }

        var dX = 0f
        var dY = 0f

        btnView.setOnTouchListener { v, event ->
            if (!isEditMode) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    val newX = event.rawX + dX
                    val newY = event.rawY + dY
                    v.animate().x(newX).y(newY).setDuration(0).start()
                    control.x = newX
                    control.y = newY
                }
            }
            true
        }

        btnView.setOnClickListener {
            if (isEditMode && type == ControlType.BUTTON) {
                promptKeySelection(control, btnView)
            }
        }

        rootLayout.addView(btnView, lp)
    }

    private fun promptKeySelection(control: MappedControl, view: TextView) {
        Toast.makeText(this, "Pressione qualquer tecla no teclado físico...", Toast.LENGTH_LONG).show()
        view.isFocusableInTouchMode = true
        view.requestFocus()
        view.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                control.keyCode = keyCode
                control.label = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                view.text = control.label
                Toast.makeText(this, "Tecla definida: ${control.label}", Toast.LENGTH_SHORT).show()
                true
            } else false
        }
    }

    private fun showSensDialog() {
        MapperConfig.sensX += 0.5f
        if (MapperConfig.sensX > 5.0f) MapperConfig.sensX = 1.0f
        Toast.makeText(this, "Sensi X: ${MapperConfig.sensX} | Sensi Y: ${MapperConfig.sensY}", Toast.LENGTH_SHORT).show()
    }

    private fun updateOverlayFlags() {
        val params = rootLayout.layoutParams as WindowManager.LayoutParams
        if (isEditMode) {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            // Modo Jogo: permite que os toques na tela passem direto para o jogo abaixo
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        windowManager.updateViewLayout(rootLayout, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        windowManager.removeView(rootLayout)
    }
}
