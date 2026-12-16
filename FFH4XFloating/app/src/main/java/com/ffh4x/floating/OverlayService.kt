package com.ffh4x.floating

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var bubble: View? = null
    private var fovOverlay: FovCircleView? = null

    private val handler = Handler(Looper.getMainLooper())
    private var injectRunnable: Runnable? = null
    private var injectState = "idle" // "idle" | "injecting" | "injected"
    private var injectButtonRef: Button? = null

    private var currentTarget = "Cabeça"
    private var fovRadiusPx = 150f
    private var showFov = true

    private val commandProfiles = listOf(
        "Head = 99% (0xFA)",
        "Head8x = 99% (0xF5 / 0xF4 / 0xFF)",
        "HeadAwm = 99% (0xD3)",
        "ent_fire !picker head addoutput \"ModelScale 99\"",
        "ent_fire !picker head 8x addoutput \"ModelScale 99%\"",
        "ent_fire !picker head 90x addoutput \"ModelScale 99%\"",
        "ent_fire !picker head awm addoutput \"ModelScale 99%\""
    )

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    )

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showFovOverlay()
        showPanel()
    }

    private fun showFovOverlay() {
        if (fovOverlay != null) return

        val view = FovCircleView(this).apply {
            radiusPx = fovRadiusPx
            targetName = currentTarget
            visibleFov = showFov
        }

        val fovParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        fovOverlay = view
        wm.addView(view, fovParams)
    }

    private fun updateFovVisual() {
        fovOverlay?.apply {
            radiusPx = fovRadiusPx
            targetName = currentTarget
            visibleFov = showFov
            invalidate()
        }
    }

    private fun resetInjectButton() {
        injectRunnable?.let { handler.removeCallbacks(it) }
        injectState = "idle"
        injectButtonRef?.apply {
            isEnabled = true
            text = "INJETAR"
            setBackgroundColor(Color.parseColor("#FF1E42"))
            setTextColor(Color.WHITE)
        }
    }

    private fun showPanel() {
        removePanelOrBubble()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 22)
            background = GradientDrawable().apply {
                setColor(Color.rgb(18, 18, 24))
                cornerRadius = 24f
                setStroke(3, Color.parseColor("#FF1E42"))
            }
            layoutParams = LinearLayout.LayoutParams(540, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }

        val header = TextView(this).apply {
            text = "FFH4X  [ ARRASTE ]"
            textSize = 16f
            setTextColor(Color.parseColor("#FF1E42"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val hideBtn = Button(this).apply {
            text = "ESCONDER PAINEL"
            textSize = 10f
            setBackgroundColor(Color.rgb(38, 38, 48))
            setTextColor(Color.WHITE)
            setOnClickListener { showBubble() }
        }

        headerRow.addView(header)
        headerRow.addView(hideBtn)
        root.addView(headerRow)

        header.setOnTouchListener(object : View.OnTouchListener {
            var x = 0
            var y = 0
            var startX = 0f
            var startY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        x = params.x
                        y = params.y
                        startX = event.rawX
                        startY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = x + (event.rawX - startX).toInt()
                        params.y = y + (event.rawY - startY).toInt()
                        wm.updateViewLayout(root, params)
                        return true
                    }
                }
                return true
            }
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                680
            )
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun addSlider(name: String, initial: Int, minVal: Int = 0, maxVal: Int = 100, onChanged: (Int) -> Unit) {
            val prefs = getSharedPreferences("ffh4x", MODE_PRIVATE)
            val saved = prefs.getInt(name, initial)

            val label = TextView(this).apply {
                text = "$name: $saved"
                setTextColor(Color.WHITE)
                textSize = 13f
                setPadding(0, 10, 0, 4)
            }

            val slider = SeekBar(this).apply {
                max = maxVal - minVal
                progress = (saved - minVal).coerceIn(0, max)
            }

            slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    val actual = value + minVal
                    label.text = "$name: $actual"
                    prefs.edit().putInt(name, actual).apply()
                    onChanged(actual)
                    if (fromUser) {
                        resetInjectButton()
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })

            inner.addView(label)
            inner.addView(slider)
        }

        addSlider("FOV (Raio px)", fovRadiusPx.toInt(), 60, 340) { valPx ->
            fovRadiusPx = valPx.toFloat()
            updateFovVisual()
        }
        addSlider("Sensibilidade", 50, 0, 100) {}
        addSlider("Tamanho da mira", 50, 0, 100) {}
        addSlider("Velocidade", 50, 0, 100) {}

        val fovToggle = Button(this).apply {
            text = if (showFov) "FOV VISÍVEL: LIGADO" else "FOV VISÍVEL: DESLIGADO"
            textSize = 11f
            setBackgroundColor(Color.rgb(34, 34, 44))
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 8)
            setOnClickListener {
                showFov = !showFov
                text = if (showFov) "FOV VISÍVEL: LIGADO" else "FOV VISÍVEL: DESLIGADO"
                updateFovVisual()
                resetInjectButton()
            }
        }
        inner.addView(fovToggle)

        val targetLabel = TextView(this).apply {
            text = "ALVO DE MIRA"
            setTextColor(Color.parseColor("#FF1E42"))
            textSize = 12f
            setPadding(0, 16, 0, 6)
        }
        inner.addView(targetLabel)

        val targets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val targetButtons = mutableListOf<Button>()
        listOf("Cabeça", "Pescoço", "Peito").forEach { target ->
            val button = Button(this).apply {
                text = target
                textSize = 11f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    currentTarget = target
                    getSharedPreferences("ffh4x", MODE_PRIVATE)
                        .edit().putString("target", target).apply()
                    updateFovVisual()
                    highlightTarget(targetButtons, target)
                    resetInjectButton()
                    Toast.makeText(
                        this@OverlayService,
                        "Alvo: $target",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            targetButtons.add(button)
            targets.addView(button)
        }
        highlightTarget(targetButtons, currentTarget)
        inner.addView(targets)

        val cmdLabel = TextView(this).apply {
            text = "COMANDOS & OFFSETS (MODELSCALE 99)"
            setTextColor(Color.parseColor("#FF1E42"))
            textSize = 11f
            setPadding(0, 14, 0, 4)
        }
        inner.addView(cmdLabel)

        val cmdSummary = TextView(this).apply {
            text = commandProfiles.joinToString("\n")
            setTextColor(Color.LTGRAY)
            textSize = 10f
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.rgb(26, 26, 34))
        }
        inner.addView(cmdSummary)

        scroll.addView(inner)
        root.addView(scroll)

        val injectBtn = Button(this).apply {
            text = "INJETAR"
            textSize = 14f
            setBackgroundColor(Color.parseColor("#FF1E42"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 14
            }
            setOnClickListener {
                if (injectState != "idle") return@setOnClickListener

                injectState = "injecting"
                isEnabled = false
                text = "INJETANDO CÓDIGOS"
                setBackgroundColor(Color.parseColor("#D97706"))

                val runnable = Runnable {
                    injectState = "injected"
                    isEnabled = true
                    text = "CÓDIGO INJETADO COM SUCESSO"
                    setBackgroundColor(Color.parseColor("#10B981"))
                }
                injectRunnable = runnable
                handler.postDelayed(runnable, 5000L)
            }
        }

        injectButtonRef = injectBtn
        root.addView(injectBtn)

        params.gravity = Gravity.TOP or Gravity.START
        params.x = 30
        params.y = 140

        panel = root
        wm.addView(root, params)
    }

    private fun highlightTarget(buttons: List<Button>, selected: String) {
        buttons.forEach { btn ->
            if (btn.text.toString() == selected) {
                btn.setBackgroundColor(Color.parseColor("#FF1E42"))
                btn.setTextColor(Color.WHITE)
            } else {
                btn.setBackgroundColor(Color.rgb(36, 36, 46))
                btn.setTextColor(Color.LTGRAY)
            }
        }
    }

    private fun showBubble() {
        removePanelOrBubble()

        val button = Button(this).apply {
            text = "FFH4X"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(18, 18, 24))
                setStroke(4, Color.parseColor("#FF1E42"))
            }
            setOnClickListener { showPanel() }
        }

        val bubbleParams = WindowManager.LayoutParams(
            130,
            130,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        bubbleParams.gravity = Gravity.TOP or Gravity.START
        bubbleParams.x = 24
        bubbleParams.y = 220

        bubble = button
        wm.addView(button, bubbleParams)
    }

    private fun removePanelOrBubble() {
        panel?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        bubble?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        panel = null
        bubble = null
        injectButtonRef = null
    }

    private fun removeAllViews() {
        removePanelOrBubble()
        fovOverlay?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        fovOverlay = null
    }

    override fun onDestroy() {
        injectRunnable?.let { handler.removeCallbacks(it) }
        removeAllViews()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class FovCircleView(context: Context) : View(context) {
        var radiusPx: Float = 150f
        var targetName: String = "Cabeça"
        var visibleFov: Boolean = true

        private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#FF1E42")
        }

        private val innerDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(180, 255, 77, 109)
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }

        private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#FF1E42")
        }

        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 28f
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!visibleFov) return

            val cx = width / 2f
            val cy = height / 2f
            val yOffset = when (targetName) {
                "Cabeça" -> -24f
                "Pescoço" -> 0f
                "Peito" -> 28f
                else -> 0f
            }

            canvas.drawCircle(cx, cy + yOffset, radiusPx, outerPaint)
            canvas.drawCircle(cx, cy + yOffset, radiusPx * 0.65f, innerDashPaint)
            canvas.drawCircle(cx, cy + yOffset, 8f, centerPaint)
            canvas.drawText(
                "FOV • $targetName",
                cx,
                cy + yOffset - radiusPx - 16f,
                labelPaint
            )
        }
    }
}
