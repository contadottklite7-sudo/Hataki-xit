package com.ffh4x.floating

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 54, 36, 36)
            setBackgroundColor(Color.rgb(10, 10, 14))
        }

        val title = TextView(this).apply {
            text = "FFH4X FLOATING"
            textSize = 28f
            setTextColor(Color.parseColor("#FF1E42"))
            setPadding(0, 16, 0, 12)
        }

        val description = TextView(this).apply {
            text = "Painel flutuante Android com FOV visível, alvos (Cabeça, Pescoço, Peito), sliders e injeção simulada."
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, 28)
        }

        val activate = Button(this).apply {
            text = "ATIVAR PAINEL FLUTUANTE"
            setBackgroundColor(Color.parseColor("#FF1E42"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                    Toast.makeText(
                        this@MainActivity,
                        "Permita sobreposição na tela e toque novamente",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                    Toast.makeText(
                        this@MainActivity,
                        "Painel FFH4X ativado!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val stop = Button(this).apply {
            text = "DESATIVAR PAINEL"
            setBackgroundColor(Color.rgb(34, 34, 44))
            setTextColor(Color.WHITE)
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                Toast.makeText(
                    this@MainActivity,
                    "Painel desativado",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val space = TextView(this).apply {
            setPadding(0, 8, 0, 8)
        }

        layout.addView(title)
        layout.addView(description)
        layout.addView(activate)
        layout.addView(space)
        layout.addView(stop)

        setContentView(layout)
    }
}
