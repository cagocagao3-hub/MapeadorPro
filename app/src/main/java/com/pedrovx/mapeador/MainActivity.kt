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
            val launchShizuku = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launchShizuku != null) {
                startActivity(launchShizuku)
            } else {
                Toast.makeText(this, "Instale o aplicativo Shizuku primeiro!", Toast.LENGTH_LONG).show()
            }
        }

        findViewById<Button>(R.id.btnOverlayPerm).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "Sobreposição já está liberada!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnAccessPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnStartHud).setOnClickListener {
            val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
            val shizukuOk = ShizukuHelper.isShizukuInstalled(this)
            val overlayOk = Settings.canDrawOverlays(this)

            if (!shizukuOk) {
                Toast.makeText(this, "⚠️ Shizuku não encontrado no aparelho!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!kb || !mouse) {
                Toast.makeText(this, "⚠️ Conecte o Teclado e o Mouse via OTG primeiro!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!overlayOk) {
                Toast.makeText(this, "⚠️ Libere a Sobreposição de Tela!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            openGameSelectorDialog()
        }
    }

    // Seletor de Jogos Instalados no Celular (Estilo GG Mouse Pro / Panda)
    private fun openGameSelectorDialog() {
        val pm = packageManager
        val installedApps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        val appNames = installedApps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("🎮 Escolha o Jogo para Iniciar")
            .setItems(appNames) { _, which ->
                val selectedApp = installedApps[which]
                val launchIntent = pm.getLaunchIntentForPackage(selectedApp.packageName)
                if (launchIntent != null) {
                    startService(Intent(this, OverlayService::class.java))
                    startActivity(launchIntent)
                    finish()
                } else {
                    Toast.makeText(this, "Não foi possível abrir este jogo.", Toast.LENGTH_SHORT).show()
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
        val access = TouchInjectorService.instance != null

        val sb = StringBuilder("📊 DIAGNÓSTICO DO SISTEMA:\n\n")
        sb.append(if (shizuku) "🟢 Shizuku: Instalado/Pronto\n" else "🔴 Shizuku: Não instalado\n")
        sb.append(if (kb) "🟢 Teclado OTG: Conectado\n" else "🔴 Teclado OTG: Desconectado\n")
        sb.append(if (mouse) "🟢 Mouse OTG: Conectado\n" else "🔴 Mouse OTG: Desconectado\n")
        sb.append(if (overlay) "🟢 Sobreposição: Ativa\n" else "🔴 Sobreposição: Pendente\n")
        sb.append(if (access) "🟢 Motor de Toque: Ativo\n" else "🔴 Motor de Toque: Ativar Acessibilidade\n")

        statusText.text = sb.toString()
    }
}
