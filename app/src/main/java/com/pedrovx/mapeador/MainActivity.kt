package com.pedrovx.mapeador

import android.content.Intent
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
            }
        }

        findViewById<Button>(R.id.btnAccessPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnStartHud).setOnClickListener {
            val (kb, mouse) = ShizukuHelper.checkPeripheralsConnected(this)
            val shizukuOk = ShizukuHelper.hasPermission()

            if (!shizukuOk) {
                Toast.makeText(this, "Erro: Ative e dê permissão ao Shizuku primeiro!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!kb || !mouse) {
                Toast.makeText(this, "Erro: Conecte o Teclado e o Mouse via OTG!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Erro: Ative a sobreposição de tela!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            startService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Mapeador Ativo! Bom jogo!", Toast.LENGTH_SHORT).show()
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
        
        val sb = StringBuilder("STATUS DO SISTEMA:\n")
        sb.append(if (shizuku) "✅ Shizuku: Conectado\n" else "❌ Shizuku: Desconectado/Sem Permissão\n")
        sb.append(if (kb) "✅ Teclado OTG: Detectado\n" else "❌ Teclado OTG: Não encontrado\n")
        sb.append(if (mouse) "✅ Mouse OTG: Detectado\n" else "❌ Mouse OTG: Não encontrado\n")
        statusText.text = sb.toString()
    }
}
