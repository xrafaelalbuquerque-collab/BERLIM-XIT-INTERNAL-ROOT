package com.ksnexus.nx

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.animation.Animation
import android.view.animation.CycleInterpolator
import android.view.animation.TranslateAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private val user = "Berlim_Paacoal"
    private val pass = "Rafael567@"

    private var animPhase = 0f
    private lateinit var gradientTitle: TextView

    private val colorAnim = object : Runnable {
        override fun run() {
            animPhase += 0.03f
            paintGradient(gradientTitle)
            ui.postDelayed(this, 30)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showLogin()
        ui.post(colorAnim)
    }

    override fun onDestroy() {
        super.onDestroy()
        ui.removeCallbacks(colorAnim)
    }

    private fun paintGradient(tv: TextView) {
        val w = tv.width.coerceAtLeast(400).toFloat()
        val t = animPhase
        val c1 = Color.HSVToColor(floatArrayOf((t * 60f) % 360f, 0.85f, 1f))
        val c2 = Color.HSVToColor(floatArrayOf((t * 60f + 120f) % 360f, 0.85f, 1f))
        val c3 = Color.HSVToColor(floatArrayOf((t * 60f + 240f) % 360f, 0.85f, 1f))
        tv.paint.shader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(c1, c2, c3),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        tv.invalidate()
    }

    private fun showLogin() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF0B0F14.toInt())
        }

        gradientTitle = TextView(this).apply {
            text = "BEM VINDO BERLIM XITER 🔥"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        root.addView(gradientTitle)

        root.addView(TextView(this).apply {
            text = "BERLIM XIT"
            setTextColor(0xFF8B7CFF.toInt())
            textSize = 34f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 0)
        })

        root.addView(TextView(this).apply {
            text = "PAINEL DE CONTROLE"
            setTextColor(0xFF9B8AA6.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        })

        root.addView(label("USUÁRIO"))
        val etUser = EditText(this).apply {
            hint = "usuário"
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6B7A90.toInt())
            setBackgroundColor(0xFF151A24.toInt())
            setPadding(24, 24, 24, 24)
        }
        root.addView(etUser, lpMatch())

        root.addView(label("SENHA"))
        val etPass = EditText(this).apply {
            hint = "senha"
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6B7A90.toInt())
            setBackgroundColor(0xFF151A24.toInt())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(24, 24, 24, 24)
        }
        root.addView(etPass, lpMatch())

        val msg = TextView(this).apply {
            text = ""
            setTextColor(0xFFFF5555.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }
        root.addView(msg)

        val btn = Button(this).apply {
            text = "ENTRAR"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setBackgroundColor(0xFF6C4CFF.toInt())
        }
        root.addView(btn, lpMatch())

        btn.setOnClickListener {
            val u = etUser.text.toString().trim()
            val p = etPass.text.toString()
            if (u == user && p == pass) {
                showGamePicker()
            } else {
                msg.text = "usuário ou senha inválidos"
                shake(msg)
            }
        }

        setContentView(root)
    }

    private fun shake(v: android.view.View) {
        val anim = TranslateAnimation(-12f, 12f, 0f, 0f)
        anim.duration = 60
        anim.interpolator = CycleInterpolator(4f)
        anim.repeatCount = 2
        anim.repeatMode = Animation.REVERSE
        v.startAnimation(anim)
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(0xFF8FA3BF.toInt())
        textSize = 11f
        setPadding(0, 16, 0, 8)
    }

    private fun lpMatch() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun showGamePicker() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF0B0F14.toInt())
        }

        val title = TextView(this).apply {
            text = "BEM VINDO BERLIM 😈🔥"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        root.addView(title)
        gradientTitle = title
        paintGradient(title)

        val status = TextView(this).apply {
            text = ""
            setTextColor(0xFF2ECC71.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 24)
        }
        root.addView(status)

        val overlayBtn = Button(this).apply {
            text = if (Settings.canDrawOverlays(this@MainActivity)) "Sobreposição permitida ✅" else "PERMITIR SOBREPOSIÇÃO"
            setBackgroundColor(0xFF6C4CFF.toInt())
            setTextColor(Color.WHITE)
        }
        overlayBtn.setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        root.addView(overlayBtn, lpMatch())

        root.addView(TextView(this).apply {
            text = "ESCOLHER JOGO"
            setTextColor(0xFF8FA3BF.toInt())
            textSize = 11f
            setPadding(0, 32, 0, 8)
        })

        val ffBtn = Button(this).apply {
            text = "Free Fire Normal 😈🔥"
            setBackgroundColor(0xFF23142E.toInt())
            setTextColor(Color.WHITE)
        }
        ffBtn.setOnClickListener {
            status.text = "Jogo selecionado: Free Fire Normal"
        }
        root.addView(ffBtn, lpMatch())

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        // atualiza texto do botão de sobreposição se estiver na tela de jogo
    }
}