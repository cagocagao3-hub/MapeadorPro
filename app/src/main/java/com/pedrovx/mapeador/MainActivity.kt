package com.pedrovx.mapeador

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)

        findViewById<Button>(R.id.btnShizuku).setOnClickListener {
            val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (intent != null) startActivity(intent)
            else Toast.makeText(this, "Instale o Shizuku no celular!", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.btnOverlayPerm).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "Sobreposição já ativa!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnStartHud).setOnClickListener {
            val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
            val shizukuOk = ShizukuHelper.isShizukuInstalled(this)
            val overlayOk = Settings.canDrawOverlays(this)

            if (!shizukuOk) {
                Toast.makeText(this, "⚠️ Shizuku necessário!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!kb || !mouse) {
                Toast.makeText(this, "⚠️ Conecte Teclado e Mouse via OTG!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!overlayOk) {
                Toast.makeText(this, "⚠️ Ative a Sobreposição de Tela!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            openGameSelector()
        }
    }

    private fun openGameSelector() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        val names = apps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("🎮 Escolha o Jogo")
            .setItems(names) { _, i ->
                val app = apps[i]
                val intent = pm.getLaunchIntentForPackage(app.packageName)
                if (intent != null) {
                    startService(Intent(this, OverlayService::class.java))
                    startActivity(intent)
                    finish()
                } else {
                    Toast.makeText(this, "Erro ao abrir o jogo.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        checkStatus()
    }

    private fun checkStatus() {
        val shizuku = ShizukuHelper.isShizukuInstalled(this)
        val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
        val overlay = Settings.canDrawOverlays(this)

        val sb = StringBuilder("📊 STATUS DO SISTEMA:\n\n")
        sb.append(if (shizuku) "🟢 Shizuku: Disponível\n" else "🔴 Shizuku: Não encontrado\n")
        sb.append(if (kb) "🟢 Teclado OTG: Conectado\n" else "🔴 Teclado OTG: Desconectado\n")
        sb.append(if (mouse) "🟢 Mouse OTG: Conectado\n" else "🔴 Mouse OTG: Desconectado\n")
        sb.append(if (overlay) "🟢 Sobreposição: Liberada\n" else "🔴 Sobreposição: Bloqueada\n")
        statusText.text = sb.toString()
    }
}
