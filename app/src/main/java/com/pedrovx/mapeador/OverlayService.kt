package com.pedrovx.mapeador

import android.app.AlertDialog
import android.app.Service
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {

    companion object {
        var instance: OverlayService? = null
    }

    private lateinit var windowManager: WindowManager
    private lateinit var hudContainer: FrameLayout
    private lateinit var hudParams: WindowManager.LayoutParams

    private lateinit var floatingBubble: TextView
    private lateinit var bubbleParams: WindowManager.LayoutParams

    private lateinit var controlPanel: LinearLayout
    private lateinit var customCursorView: View
    private var isPanelOpen = false
    private var isEditMode = false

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
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        // Cursor Gamer Personalizado (Seta Neon)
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
                lineTo(0f, 42f)
                lineTo(12f, 32f)
                lineTo(22f, 48f)
                lineTo(28f, 44f)
                lineTo(18f, 28f)
                lineTo(32f, 28f)
                close()
            }

            override fun onDraw(canvas: Canvas) {
                canvas.drawPath(arrowPath, paintFill)
                canvas.drawPath(arrowPath, paintStroke)
            }
        }.apply {
            layoutParams = FrameLayout.LayoutParams(60, 60)
            x = 500f
            y = 500f
        }

        // Captura movimento do mouse na camada quando em modo jogo
        hudContainer.setOnGenericMotionListener { _, event ->
            if (!isEditMode && event.action == MotionEvent.ACTION_HOVER_MOVE) {
                val dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
                val dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)

                if (MapperConfig.isMouseSuspended) {
                    // Move a seta visual personalizada na tela
                    customCursorView.x = (customCursorView.x + dx).coerceIn(0f, hudContainer.width - 50f)
                    customCursorView.y = (customCursorView.y + dy).coerceIn(0f, hudContainer.height - 50f)
                } else {
                    // Manda para o motor de câmera 360° (Mouse Look)
                    TouchInjectorService.instance?.processMouseLookDelta(dx, dy)
                }
                true
            } else if (!isEditMode && event.action == MotionEvent.ACTION_BUTTON_PRESS) {
                TouchInjectorService.instance?.handleMouseButton(event.actionButton)
                true
            } else {
                false
            }
        }

        hudContainer.addView(customCursorView)
        setupControlPanel()
        windowManager.addView(hudContainer, hudParams)
    }

    // Bolinha Flutuante Minimizável (Igual GG Mouse Pro / Panda)
    private fun setupFloatingBubble() {
        floatingBubble = TextView(this).apply {
            text = "🎮"
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60F172A"))
                setStroke(4, Color.parseColor("#00E676"))
            }
        }

        bubbleParams = WindowManager.LayoutParams(
            115, 115,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 120
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isClick = false

        floatingBubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = bubbleParams.x
                    initialY = bubbleParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isClick = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) isClick = false
                    bubbleParams.x = initialX + dx
                    bubbleParams.y = initialY + dy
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
        controlPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F20F172A"))
            setPadding(24, 24, 24, 24)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20F172A"))
                cornerRadius = 24f
                setStroke(3, Color.parseColor("#00E676"))
            }
        }

        val title = TextView(this).apply {
            text = "⚙️ PAINEL MAPPINGS PRO"
            setTextColor(Color.parseColor("#00E676"))
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }

        val rowButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val btnAddKey = createMiniButton("+ Botão") {
            setEditMode(true)
            createControlOnScreen(
                MappedControl(System.currentTimeMillis().toString(), ControlType.BUTTON, KeyEvent.KEYCODE_Q, false, "Q", 450f, 350f, 110)
            )
        }

        val btnAddJoy = createMiniButton("+ Analógico") {
            setEditMode(true)
            createControlOnScreen(
                MappedControl(System.currentTimeMillis().toString(), ControlType.JOYSTICK, KeyEvent.KEYCODE_W, false, "WASD", 200f, 500f, 230)
            )
        }

        val btnAddMira = createMiniButton("+ Mouse Look") {
            setEditMode(true)
            createControlOnScreen(
                MappedControl(System.currentTimeMillis().toString(), ControlType.MOUSE_LOOK, MapperConfig.suspendKeyCode, false, "MIRA", 750f, 350f, 130)
            )
        }

        rowButtons.addView(btnAddKey)
        rowButtons.addView(btnAddJoy)
        rowButtons.addView(btnAddMira)

        // Controles de Sensibilidade X e Y
        val txtSensX = TextView(this).apply {
            text = "Sensi X (Horizontal): ${String.format("%.1f", MapperConfig.sensX)}"
            setTextColor(Color.WHITE)
            setPadding(0, 16, 0, 4)
        }
        val seekSensX = SeekBar(this).apply {
            max = 80
            progress = (MapperConfig.sensX * 10).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    MapperConfig.sensX = (p.coerceAtLeast(1)) / 10f
                    txtSensX.text = "Sensi X (Horizontal): ${String.format("%.1f", MapperConfig.sensX)}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val txtSensY = TextView(this).apply {
            text = "Sensi Y (Vertical): ${String.format("%.1f", MapperConfig.sensY)}"
            setTextColor(Color.WHITE)
            setPadding(0, 12, 0, 4)
        }
        val seekSensY = SeekBar(this).apply {
            max = 80
            progress = (MapperConfig.sensY * 10).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    MapperConfig.sensY = (p.coerceAtLeast(1)) / 10f
                    txtSensY.text = "Sensi Y (Vertical): ${String.format("%.1f", MapperConfig.sensY)}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        // Tecla de Suspensão do Mouse
        val btnSuspendKey = createMiniButton("Tecla Suspender: ${KeyEvent.keyCodeToString(MapperConfig.suspendKeyCode).removePrefix("KEYCODE_")}") {
            promptSuspendKeyChange(it as Button)
        }

        // Botões inferiores: Salvar & Minimizar / Encerrar HUD
        val rowActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 0)
        }

        val btnSavePlay = Button(this).apply {
            text = "✅ SALVAR E JOGAR"
            setBackgroundColor(Color.parseColor("#00C853"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                MapperConfig.saveConfig(this@OverlayService)
                setEditMode(false)
                toggleControlPanel()
                Toast.makeText(this@OverlayService, "Configuração salva! Bom jogo!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnCloseHud = Button(this).apply {
            text = "❌ FECHAR"
            setBackgroundColor(Color.parseColor("#D50000"))
            setTextColor(Color.WHITE)
            setOnClickListener { stopSelf() }
        }

        rowActions.addView(btnSavePlay)
        rowActions.addView(btnCloseHud)

        controlPanel.addView(title)
        controlPanel.addView(rowButtons)
        controlPanel.addView(txtSensX)
        controlPanel.addView(seekSensX)
        controlPanel.addView(txtSensY)
        controlPanel.addView(seekSensY)
        controlPanel.addView(btnSuspendKey)
        controlPanel.addView(rowActions)

        val panelLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        hudContainer.addView(controlPanel, panelLp)
    }

    private fun createMiniButton(label: String, onClick: (View) -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E293B"))
            setOnClickListener(onClick)
        }
    }

    private fun toggleControlPanel() {
        isPanelOpen = !isPanelOpen
        controlPanel.visibility = if (isPanelOpen) View.VISIBLE else View.GONE
        setEditMode(isPanelOpen)
    }

    private fun setEditMode(edit: Boolean) {
        isEditMode = edit
        if (edit) {
            hudParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            hudParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        windowManager.updateViewLayout(hudContainer, hudParams)
    }

    private fun renderSavedControls() {
        for (c in MapperConfig.controls.toList()) {
            drawControlView(c)
        }
    }

    private fun createControlOnScreen(control: MappedControl) {
        MapperConfig.controls.add(control)
        drawControlView(control)
    }

    private fun drawControlView(control: MappedControl) {
        val btnView = TextView(this).apply {
            text = control.label
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#990F172A"))
                val borderColor = when (control.type) {
                    ControlType.MOUSE_LOOK -> Color.CYAN
                    ControlType.JOYSTICK -> Color.YELLOW
                    ControlType.BUTTON -> Color.parseColor("#00E676")
                }
                setStroke(4, borderColor)
            }
        }

        val lp = FrameLayout.LayoutParams(control.size, control.size).apply {
            leftMargin = control.x.toInt()
            topMargin = control.y.toInt()
        }

        var dX = 0f
        var dY = 0f
        var moved = false

        btnView.setOnTouchListener { v, event ->
            if (!isEditMode) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    moved = true
                    val newX = event.rawX + dX
                    val newY = event.rawY + dY
                    v.x = newX
                    v.y = newY
                    control.x = newX
                    control.y = newY
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && control.type == ControlType.BUTTON) {
                        promptInputBinding(control, btnView)
                    }
                }
            }
            false
        }

        // Segurar no botão permite excluir da tela
        btnView.setOnLongClickListener {
            if (isEditMode) {
                val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Excluir Botão")
                    .setMessage("Deseja remover o botão '${control.label}'?")
                    .setPositiveButton("Excluir") { _, _ ->
                        MapperConfig.controls.remove(control)
                        hudContainer.removeView(btnView)
                        MapperConfig.saveConfig(this)
                    }
                    .setNegativeButton("Cancelar", null)
                    .create()
                dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                dialog.show()
                true
            } else false
        }

        hudContainer.addView(btnView, lp)
    }

    // Captura qualquer tecla do teclado OU clique do mouse para vincular ao botão
    private fun promptInputBinding(control: MappedControl, btnView: TextView) {
        val captureBox = TextView(this).apply {
            text = "⌨️ / 🖱️ Pressione qualquer TECLA do teclado\nou CLIQUE algum botão do mouse..."
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            isFocusableInTouchMode = true
        }

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Mapear Botão")
            .setView(captureBox)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)

        // Escuta Teclado
        dialog.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                control.isMouseButton = false
                control.inputCode = keyCode
                control.label = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                btnView.text = control.label
                dialog.dismiss()
                true
            } else false
        }

        // Escuta Botões do Mouse
        captureBox.setOnGenericMotionListener { _, event ->
            if (event.action == MotionEvent.ACTION_BUTTON_PRESS) {
                control.isMouseButton = true
                control.inputCode = event.actionButton
                control.label = MapperConfig.getMouseButtonName(event.actionButton)
                btnView.text = control.label
                dialog.dismiss()
                true
            } else false
        }

        dialog.show()
        captureBox.requestFocus()
    }

    private fun promptSuspendKeyChange(btn: Button) {
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Tecla de Suspensão")
            .setMessage("Aperte a tecla no teclado para suspender/liberar o mouse (Ex: F1, TAB, ALT)...")
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dialog.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                MapperConfig.suspendKeyCode = keyCode
                val name = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                btn.text = "Tecla Suspender: $name"
                dialog.dismiss()
                true
            } else false
        }
        dialog.show()
    }

    fun updateCursorState() {
        customCursorView.visibility = if (MapperConfig.isMouseSuspended) View.VISIBLE else View.INVISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        windowManager.removeView(hudContainer)
        windowManager.removeView(floatingBubble)
    }
}
