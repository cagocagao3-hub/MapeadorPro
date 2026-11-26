package com.pedrovx.mapeador

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import android.text.InputType

class MainActivity : AppCompatActivity() {
    private lateinit var serviceStatus: TextView
    private lateinit var selectedGame: TextView
    private lateinit var mappingList: LinearLayout
    private lateinit var emptyMappings: TextView
    private var selectedPackage: String? = null
    private var selectedName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        serviceStatus = findViewById(R.id.serviceStatus)
        selectedGame = findViewById(R.id.selectedGame)
        mappingList = findViewById(R.id.mappingList)
        emptyMappings = findViewById(R.id.emptyMappings)

        findViewById<Button>(R.id.enableService).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.selectGame).setOnClickListener { chooseGame() }
        findViewById<Button>(R.id.launchGame).setOnClickListener { launchGame() }
        findViewById<Button>(R.id.addMapping).setOnClickListener { addMappingDialog() }
        renderMappings()
    }

    override fun onResume() {
        super.onResume()
        val enabled = isServiceEnabled()
        serviceStatus.text = if (enabled) "SERVIÇO ATIVO" else "SERVIÇO OFF"
        serviceStatus.setTextColor(if (enabled) 0xFF39F27A.toInt() else 0xFFFF7777.toInt())
    }

    private fun isServiceEnabled(): Boolean {
        val expected = "$packageName/${MapperAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, true) }
    }

    private fun chooseGame() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
        if (apps.isEmpty()) {
            Toast.makeText(this, "Nenhum aplicativo inicializável encontrado.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = apps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Escolher jogo ou aplicativo")
            .setItems(labels) { _, which ->
                selectedPackage = apps[which].packageName
                selectedName = labels[which]
                selectedGame.text = "$selectedName\n$selectedPackage"
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun launchGame() {
        if (!isServiceEnabled()) {
            Toast.makeText(this, "Ative primeiro o serviço de acessibilidade.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val pkg = selectedPackage
        if (pkg == null) {
            Toast.makeText(this, "Escolha um jogo primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            Toast.makeText(this, "Não foi possível abrir este aplicativo.", Toast.LENGTH_SHORT).show()
        } else startActivity(launch)
    }

    private fun addMappingDialog() {
        val keys = listOf(
            "A" to KeyEvent.KEYCODE_A, "D" to KeyEvent.KEYCODE_D,
            "S" to KeyEvent.KEYCODE_S, "W" to KeyEvent.KEYCODE_W,
            "Q" to KeyEvent.KEYCODE_Q, "E" to KeyEvent.KEYCODE_E,
            "R" to KeyEvent.KEYCODE_R, "F" to KeyEvent.KEYCODE_F,
            "1" to KeyEvent.KEYCODE_1, "2" to KeyEvent.KEYCODE_2,
            "3" to KeyEvent.KEYCODE_3, "ESPAÇO" to KeyEvent.KEYCODE_SPACE,
            "SHIFT ESQ." to KeyEvent.KEYCODE_SHIFT_LEFT,
            "CTRL ESQ." to KeyEvent.KEYCODE_CTRL_LEFT
        )
        val keyNames = keys.map { it.first }.toTypedArray()
        var selected = 0
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 0)
        }
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, keyNames)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { selected = position }
        }
        val xInput = EditText(this).apply {
            hint = "Posição X (0 a 100%)"; inputType = InputType.TYPE_CLASS_NUMBER
            setText("50")
        }
        val yInput = EditText(this).apply {
            hint = "Posição Y (0 a 100%)"; inputType = InputType.TYPE_CLASS_NUMBER
            setText("50")
        }
        layout.addView(TextView(this).apply { text = "Tecla física" })
        layout.addView(spinner)
        layout.addView(xInput)
        layout.addView(yInput)
        AlertDialog.Builder(this).setTitle("Novo mapeamento").setView(layout)
            .setPositiveButton("Salvar") { _, _ ->
                val x = xInput.text.toString().toIntOrNull()
                val y = yInput.text.toString().toIntOrNull()
                if (x == null || y == null || x !in 0..100 || y !in 0..100) {
                    Toast.makeText(this, "Informe coordenadas entre 0 e 100.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val list = MappingStore.load(this)
                val key = keys[selected]
                list.removeAll { it.keyCode == key.second }
                list.add(KeyMapping(key.second, key.first, x, y))
                MappingStore.save(this, list)
                renderMappings()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun renderMappings() {
        val mappings = MappingStore.load(this)
        mappingList.removeAllViews()
        emptyMappings.visibility = if (mappings.isEmpty()) View.VISIBLE else View.GONE
        mappings.forEach { mapping ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(14, 12, 8, 12)
                setBackgroundColor(0xFF111A15.toInt())
            }
            val label = TextView(this).apply {
                text = "${mapping.keyLabel}     X ${mapping.xPercent}%  •  Y ${mapping.yPercent}%"
                setTextColor(0xFFF2FFF6.toInt())
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val remove = Button(this).apply {
                text = "REMOVER"
                textSize = 10f
                setTextColor(0xFFFF9999.toInt())
                setOnClickListener {
                    val updated = MappingStore.load(this@MainActivity).filterNot { it.keyCode == mapping.keyCode }
                    MappingStore.save(this@MainActivity, updated)
                    renderMappings()
                }
            }
            row.addView(label)
            row.addView(remove)
            val params = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }
            mappingList.addView(row, params)
        }
    }
}
