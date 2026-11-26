package com.pedrovx.mapeador

import android.app.AlertDialog
import android.app.Service
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*
import kotlin.math.cos
import kotlin.math.sin

class OverlayService : Service() {

    companion object {
        var instance: OverlayService? = null
    }

    private lateinit var windowManager: WindowManager
    private lateinit var hudContainer: FrameLayout
    private lateinit var hudParams: WindowManager.LayoutParams

    private lateinit var floatingBubble: TextView
    private lateinit var bubbleParams: WindowManager.LayoutParams

    private lateinit var controlPanel: GridLayout
    private lateinit var customCursorView: View

    private var isPanelOpen = false
    private var isEditMode = true 
    private val activeKeys = mutableSetOf<Int>()

    private var currentAimX = 500f
    private var currentAimY = 500f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        MapperConfig.loadConfig(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        setupHudLayer()
        setupFloatingBubble()
        renderSavedControls()
    }

    private fun setupHudLayer() {
        hudContainer = FrameLayout(this)
        
        hudParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )

        customCursorView = object : View(this) {
            private val paintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00E676")
                style = Paint.Style.FILL
            }
            private val paintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            private val arrowPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(0f, 44f)
                lineTo(13f, 33f)
                lineTo(23f, 50f)
                lineTo(29f, 46f)
                lineTo(19f, 29f)
                lineTo(34f, 29f)
                close()
            }

            override fun onDraw(canvas: Canvas) {
                canvas.drawPath(arrowPath, paintFill)
                canvas.drawPath(arrowPath, paintStroke)
            }
        }.apply {
            layoutParams = FrameLayout.LayoutParams(54, 54)
            x = 500f
            y = 500f
            visibility = View.VISIBLE
        }

        hudContainer.setOnKeyListener { _, keyCode, event ->
            handlePhysicalKeyEvent(keyCode, event.action)
            true
        }

        hudContainer.setOnGenericMotionListener { _, event ->
            if (!isEditMode) {
                if (event.action == MotionEvent.ACTION_HOVER_MOVE || event.action == MotionEvent.ACTION_MOVE) {
                    val dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
                    val dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)

                    if (MapperConfig.isMouseSuspended) {
                        val maxW = (hudContainer.width - 60).toFloat()
                        val maxH = (hudContainer.height - 60).toFloat()
                        
                        var newX = customCursorView.x + (dx * 1.5f)
                        var newY = customCursorView.y + (dy * 1.5f)

                        if (newX < 0f) newX = 0f else if (newX > maxW) newX = maxW
                        if (newY < 0f) newY = 0f else if (newY > maxH) newY = maxH

                        customCursorView.x = newX
                        customCursorView.y = newY
                    } else {
                        processMouseLook(dx, dy)
                    }
                    true
                } else if (event.action == MotionEvent.ACTION_BUTTON_PRESS) {
                    handleMouseButtonAction(event.actionButton)
                    true
                } else false
            } else false
        }

        hudContainer.addView(customCursorView)
        setupControlPanel()
        windowManager.addView(hudContainer, hudParams)
    }

    fun updateCursorState() {
        customCursorView.visibility = if (MapperConfig.isMouseSuspended || isEditMode) View.VISIBLE else View.INVISIBLE
    }

    private fun handlePhysicalKeyEvent(keyCode: Int, action: Int) {
        if (action == KeyEvent.ACTION_DOWN) {
            if (keyCode == MapperConfig.suspendKeyCode) {
                MapperConfig.isMouseSuspended = !MapperConfig.isMouseSuspended
                updateCursorState()
                return
            }

            if (!activeKeys.contains(keyCode)) {
                activeKeys.add(keyCode)
                triggerKeyAction(keyCode, true)
            }
        } else if (action == KeyEvent.ACTION_UP) {
            activeKeys.remove(keyCode)
            triggerKeyAction(keyCode, false)
        }
    }

    private fun triggerKeyAction(keyCode: Int, isDown: Boolean) {
        if (keyCode in listOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D)) {
            processJoystick()
            return
        }

        if (isDown) {
            val btn = MapperConfig.controls.find { !it.isMouseButton && it.inputCode == keyCode && it.type == ControlType.BUTTON }
            if (btn != null) {
                ShizukuHelper.injectTap(btn.x + (btn.size / 2f), btn.y + (btn.size / 2f))
            }
        }
    }

    private fun handleMouseButtonAction(buttonState: Int) {
        val btn = MapperConfig.controls.find { it.isMouseButton && it.inputCode == buttonState && it.type == ControlType.BUTTON }
        if (btn != null) {
            ShizukuHelper.injectTap(btn.x + (btn.size / 2f), btn.y + (btn.size / 2f))
        }
    }

    private fun processJoystick() {
        val joy = MapperConfig.controls.find { it.type == ControlType.JOYSTICK } ?: return
        val cx = joy.x + (joy.size / 2f)
        val cy = joy.y + (joy.size / 2f)
        val radius = joy.size * 0.4f

        var dx = 0f
        var dy = 0f
        if (activeKeys.contains(KeyEvent.KEYCODE_W)) dy -= 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_S)) dy += 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_A)) dx -= 1f
        if (activeKeys.contains(KeyEvent.KEYCODE_D)) dx += 1f

        if (dx == 0f && dy == 0f) return

        val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
        val tx = cx + (cos(angle) * radius).toFloat()
        val ty = cy + (sin(angle) * radius).toFloat()

        ShizukuHelper.injectSwipe(cx, cy, tx, ty)
    }

    private fun processMouseLook(dx: Float, dy: Float) {
        val look = MapperConfig.controls.find { it.type == ControlType.MOUSE_LOOK } ?: return
        val bx = look.x + (look.size / 2f)
        val by = look.y + (look.size / 2f)

        if (currentAimX == 500f && currentAimY == 500f) {
            currentAimX = bx
            currentAimY = by
        }

        val nx = currentAimX + (dx * MapperConfig.sensX)
        val ny = currentAimY + (dy * MapperConfig.sensY)

        if (kotlin.math.abs(nx - bx) > 300f || kotlin.math.abs(ny - by) > 300f) {
            currentAimX = bx
            currentAimY = by
            return
        }

        ShizukuHelper.injectSwipe(currentAimX, currentAimY, nx, ny)
        currentAimX = nx
        currentAimY = ny
    }

    private fun setupFloatingBubble() {
        floatingBubble = TextView(this).apply {
            text = "⚡"
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6090D16"))
                setStroke(3, Color.parseColor("#00E676"))
            }
        }

        bubbleParams = WindowManager.LayoutParams(
            100, 100,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 150
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var isClick = true

        floatingBubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = bubbleParams.x
                    initY = bubbleParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    isClick = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) isClick = false
                    bubbleParams.x = initX + dx
                    bubbleParams.y = initY + dy
                    windowManager.updateViewLayout(floatingBubble, bubbleParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isClick) toggleControlPanel()
                    true
                }
                else -> false
            }
        }
        windowManager.addView(floatingBubble, bubbleParams)
    }

    private fun setupControlPanel() {
        controlPanel = GridLayout(this).apply {
            columnCount = 2
            rowCount = 3
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5090D16"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#00E676"))
            }
            setPadding(24, 24, 24, 24)
            visibility = View.VISIBLE
        }

        controlPanel.addView(createGridButton("🚪 Sair") { stopSelf() })
        controlPanel.addView(createGridButton("➕ Adicionar Botão") { showAddComponentDialog() })
        controlPanel.addView(createGridButton("💾 Salvar & Jogar") {
            MapperConfig.saveConfig(this@OverlayService)
            setEditMode(false)
            toggleControlPanel()
            Toast.makeText(this@OverlayService, "Modo Jogo Ativo!", Toast.LENGTH_SHORT).show()
        })
        controlPanel.addView(createGridButton("⚙️ Sensi X/Y") { showSensDialog() })
        controlPanel.addView(createGridButton("🎯 Tecla Suspender") { promptSuspendKey() })

        val lp = FrameLayout.LayoutParams(650, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        hudContainer.addView(controlPanel, lp)
    }

    private fun createGridButton(label: String, onClick: (View) -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E293B"))
            setOnClickListener(onClick)
            setPadding(16, 20, 16, 20)
            layoutParams = GridLayout.LayoutParams().apply {
                width = 300
                height = GridLayout.LayoutParams.WRAP_CONTENT
                setMargins(10, 10, 10, 10)
            }
        }
    }

    private fun showAddComponentDialog() {
        val options = arrayOf("➕ Botão Simples", "🕹️ Analógico WASD", "🎯 Mouse Look (Mira)")
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Adicionar Componente")
            .setItems(options) { _, which ->
                setEditMode(true)
                toggleControlPanel()
                when (which) {
                    0 -> createControl(MappedControl(System.currentTimeMillis().toString(), ControlType.BUTTON, KeyEvent.KEYCODE_Q, false, "Q", 500f, 400f, 100))
                    1 -> createControl(MappedControl(System.currentTimeMillis().toString(), ControlType.JOYSTICK, KeyEvent.KEYCODE_W, false, "WASD", 200f, 500f, 220))
                    2 -> createControl(MappedControl(System.currentTimeMillis().toString(), ControlType.MOUSE_LOOK, MapperConfig.suspendKeyCode, false, "MIRA", 700f, 350f, 120))
                }
            }
            .create()
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dialog.show()
    }

    private fun showSensDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 30, 40, 10)
        }

        val txtX = TextView(this).apply { text = "Sensi X: ${MapperConfig.sensX}"; setTextColor(Color.WHITE) }
        val seekX = SeekBar(this).apply {
            max = 70
            progress = (MapperConfig.sensX * 10).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, b: Boolean) {
                    MapperConfig.sensX = (p.coerceAtLeast(1)) / 10f
                    txtX.text = "Sensi X: ${MapperConfig.sensX}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val txtY = TextView(this).apply { text = "Sensi Y: ${MapperConfig.sensY}"; setTextColor(Color.WHITE); setPadding(0, 20, 0, 0) }
        val seekY = SeekBar(this).apply {
            max = 70
            progress = (MapperConfig.sensY * 10).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, b: Boolean) {
                    MapperConfig.sensY = (p.coerceAtLeast(1)) / 10f
                    txtY.text = "Sensi Y: ${MapperConfig.sensY}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        layout.addView(txtX)
        layout.addView(seekX)
        layout.addView(txtY)
        layout.addView(seekY)

        val dlg = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Ajustar Sensibilidade")
            .setView(layout)
            .setPositiveButton("OK", null)
            .create()
        dlg.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dlg.show()
    }

    private fun toggleControlPanel() {
        isPanelOpen = !isPanelOpen
        controlPanel.visibility = if (isPanelOpen) View.VISIBLE else View.GONE
        setEditMode(isPanelOpen)
    }

    private fun setEditMode(edit: Boolean) {
        isEditMode = edit
        if (edit) {
            hudParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            hudParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        windowManager.updateViewLayout(hudContainer, hudParams)
        updateCursorState()
    }

    private fun renderSavedControls() {
        for (c in MapperConfig.controls.toList()) {
            drawControl(c)
        }
    }

    private fun createControl(c: MappedControl) {
        MapperConfig.controls.add(c)
        drawControl(c)
    }

    private fun drawControl(c: MappedControl) {
        val view = TextView(this).apply {
            text = c.label
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#99090D16"))
                val strokeColor = when (c.type) {
                    ControlType.MOUSE_LOOK -> Color.CYAN
                    ControlType.JOYSTICK -> Color.YELLOW
                    ControlType.BUTTON -> Color.parseColor("#00E676")
                }
                setStroke(4, strokeColor)
            }
        }

        val lp = FrameLayout.LayoutParams(c.size, c.size).apply {
            leftMargin = c.x.toInt()
            topMargin = c.y.toInt()
        }

        var dX = 0f
        var dY = 0f
        var moved = false

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    moved = true
                    val nx = event.rawX + dX
                    val ny = event.rawY + dY
                    v.x = nx
                    v.y = ny
                    c.x = nx
                    c.y = ny
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        promptKeyCapture(c, view)
                    } else {
                        MapperConfig.saveConfig(this)
                    }
                    true
                }
                else -> false
            }
        }

        view.setOnLongClickListener {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Excluir Botão")
                .setMessage("Deseja apagar o botão '${c.label}'?")
                .setPositiveButton("Excluir") { _, _ ->
                    MapperConfig.controls.remove(c)
                    hudContainer.removeView(view)
                    MapperConfig.saveConfig(this)
                    Toast.makeText(this, "Botão removido!", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancelar", null)
                .show()
            true
        }

        hudContainer.addView(view, lp)
    }

    private fun promptKeyCapture(c: MappedControl, view: TextView) {
        val box = TextView(this).apply {
            text = "⌨️ Pressione uma tecla no teclado\nou clique com o mouse..."
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            isFocusableInTouchMode = true
        }

        val dlg = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Vincular Tecla")
            .setView(box)
            .setNegativeButton("Cancelar", null)
            .create()

        dlg.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dlg.setOnKeyListener { _, code, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                c.isMouseButton = false
                c.inputCode = code
                c.label = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
                view.text = c.label
                MapperConfig.saveConfig(this)
                dlg.dismiss()
                true
            } else false
        }

        box.setOnGenericMotionListener { _, event ->
            if (event.action == MotionEvent.ACTION_BUTTON_PRESS) {
                c.isMouseButton = true
                c.inputCode = event.actionButton
                c.label = MapperConfig.getMouseButtonName(event.actionButton)
                view.text = c.label
                MapperConfig.saveConfig(this)
                dlg.dismiss()
                true
            } else false
        }

        dlg.show()
        box.requestFocus()
    }

    private fun promptSuspendKey() {
        val dlg = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Tecla de Suspensão")
            .setMessage("Pressione a tecla desejada no teclado (Ex: F1, TAB)...")
            .setNegativeButton("Cancelar", null)
            .create()

        dlg.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dlg.setOnKeyListener { _, code, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                MapperConfig.suspendKeyCode = code
                val name = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
                Toast.makeText(this, "Tecla de suspensão definida: $name", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
                true
            } else false
        }
        dlg.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        windowManager.removeView(hudContainer)
        windowManager.removeView(floatingBubble)
    }
}
