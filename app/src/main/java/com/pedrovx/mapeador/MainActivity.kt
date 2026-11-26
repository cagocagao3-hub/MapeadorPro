package com.pedrovx.mapeador

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var lblMouse: TextView
    private lateinit var lblKeyboard: TextView
    private lateinit var btnStartGame: Button
    private var selectedAppPackage: String? = null
    private var selectedAppName: String = "Free Fire / Jogo"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        lblMouse = findViewById(R.id.lblMouseStatus)
        lblKeyboard = findViewById(R.id.lblKeyboardStatus)
        btnStartGame = findViewById(R.id.btnStartGame)

        btnStartGame.setOnClickListener {
            val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
            val overlayOk = Settings.canDrawOverlays(this)

            if (!overlayOk) {
                Toast.makeText(this, "⚠️ Conceda a permissão de sobreposição de tela nas configurações!", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return@setOnClickListener
            }

            if (selectedAppPackage == null) {
                openGameSelector()
            } else {
                launchSelectedGame()
            }
        }

        findViewById<Button>(R.id.navShizuku).setOnClickListener {
            val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (intent != null) startActivity(intent)
            else Toast.makeText(this, "App Shizuku não encontrado!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.navSettings).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "Permissões OK! Pronto para jogar.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openGameSelector() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        val names = apps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("🎮 Selecionar Jogo")
            .setItems(names) { _, i ->
                val app = apps[i]
                selectedAppPackage = app.packageName
                selectedAppName = pm.getApplicationLabel(app).toString()
                btnStartGame.text = "Jogar: $selectedAppName"
                Toast.makeText(this, "Selecionado: $selectedAppName", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun launchSelectedGame() {
        val pkg = selectedAppPackage ?: return
        val pm = packageManager
        val intent = pm.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            startService(Intent(this, OverlayService::class.java))
            startActivity(intent)
            finish()
        } else {
            Toast.makeText(this, "Não foi possível iniciar este jogo.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
        
        if (mouse) {
            lblMouse.text = "🖱️ Mouse Conectado"
            lblMouse.setTextColor(Color.parseColor("#00E676"))
        } else {
            lblMouse.text = "🖱️ Desconectado"
            lblMouse.setTextColor(Color.parseColor("#EF4444"))
        }

        if (kb) {
            lblKeyboard.text = "⌨️ Teclado Conectado"
            lblKeyboard.setTextColor(Color.parseColor("#00E676"))
        } else {
            lblKeyboard.text = "⌨️ Desconectado"
            lblKeyboard.setTextColor(Color.parseColor("#EF4444"))
        }
    }
}
