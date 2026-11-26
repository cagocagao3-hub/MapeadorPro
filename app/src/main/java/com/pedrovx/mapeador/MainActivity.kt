package com.pedrovx.mapeador

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)

        findViewById<Button>(R.id.btnShizuku).setOnClickListener {
            ShizukuHelper.requestPermission()
            checkStatus()
        }

        findViewById<Button>(R.id.btnOverlayPerm).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "Permissão de Overlay já concedida!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnAccessPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnStartHud).setOnClickListener {
            val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
            val shizukuOk = ShizukuHelper.hasPermission()
            val overlayOk = Settings.canDrawOverlays(this)

            if (!shizukuOk) {
                Toast.makeText(this, "⚠️ Conecte e autorize o Shizuku primeiro!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!kb || !mouse) {
                Toast.makeText(this, "⚠️ Conecte o Teclado e o Mouse via OTG!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!overlayOk) {
                Toast.makeText(this, "⚠️ Ative a permissão de sobreposição de tela!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            startService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "🎮 Mapeador Ativado com Sucesso!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        checkStatus()
    }

    private fun checkStatus() {
        val shizuku = ShizukuHelper.hasPermission()
        val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
        val overlay = Settings.canDrawOverlays(this)

        val sb = StringBuilder("📊 STATUS DO SISTEMA:\n\n")
        sb.append(if (shizuku) "🟢 Shizuku: Conectado e Ativo\n" else "🔴 Shizuku: Desconectado/Sem Permissão\n")
        sb.append(if (kb) "🟢 Teclado OTG: Conectado\n" else "🔴 Teclado OTG: Desconectado\n")
        sb.append(if (mouse) "🟢 Mouse OTG: Conectado\n" else "🔴 Mouse OTG: Desconectado\n")
        sb.append(if (overlay) "🟢 Sobreposição: Liberada\n" else "🔴 Sobreposição: Bloqueada\n")
        
        statusText.text = sb.toString()
    }
}
