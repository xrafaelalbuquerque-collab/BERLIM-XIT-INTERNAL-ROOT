package com.ksnexus.nx

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val diagExec = Executors.newSingleThreadExecutor()
    @Volatile private var busy = false

    private fun w(msg: String) {
        Log.i("NXDIAG", msg)
        diagExec.execute {
            try {
                File(filesDir, "nx_diag.txt").appendText("${System.currentTimeMillis()} $msg\n")
            } catch (_: Throwable) {}
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        diagExec.execute {
            try { File(filesDir, "nx_diag.txt").writeText("") } catch (_: Throwable) {}
        }
        w("onCreate start")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF0B0F14.toInt())
        }

        status = TextView(this).apply {
            text = "pronto"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }

        val open = Button(this).apply { text = "1. Abrir Free Fire" }
        open.setOnClickListener {
            status.text = "botão 1 clicado"
            w("click 1")
            safeOpenFF()
        }

        val inject = Button(this).apply { text = "2. Injetar" }
        inject.setOnClickListener {
            status.text = "botão 2 clicado"
            w("click 2")
            safeInject()
        }

        val both = Button(this).apply { text = "Abrir + Injetar (aguarda 8s)" }
        both.setOnClickListener {
            status.text = "botão 3 clicado"
            w("click 3")
            safeOpenFF()
            Thread {
                try { Thread.sleep(8000) } catch (_: InterruptedException) {}
                safeInject()
            }.start()
        }

        listOf(status, open, inject, both).forEach {
            root.addView(it, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        setContentView(ScrollView(this).apply { addView(root) })
        w("onCreate done")
    }

    override fun onResume() {
        super.onResume()
        w("onResume")
    }

    private fun safeOpenFF() {
        try {
            openFF()
        } catch (t: Throwable) {
            status.text = "ERR abrir: ${t.message}"
            w("openFF ERR: ${t.message}")
        }
    }

    private fun openFF() {
        val pkgs = listOf("com.dts.freefireth", "com.dts.freefiremax")
        for (pkg in pkgs) {
            val i = packageManager.getLaunchIntentForPackage(pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                w("openFF intent $pkg")
                return
            }
        }
        status.text = "não achei o Free Fire instalado"
        w("openFF: package not found")
    }

    private fun safeInject() {
        if (busy) return
        busy = true
        status.text = "extraindo..."
        w("safeInject start")
        Thread {
            try {
                val injectorLocal = File(filesDir, "nx_injector")
                assets.open("nx_injector").use { input ->
                    injectorLocal.outputStream().use { input.copyTo(it) }
                }
                val payloadLocal = File(filesDir, "libnx_payload.so")
                assets.open("libnx_payload.so").use { input ->
                    payloadLocal.outputStream().use { input.copyTo(it) }
                }
                w("assets extracted")

                val cmd = "cp '${injectorLocal.absolutePath}' /data/local/tmp/nx_injector && " +
                        "cp '${payloadLocal.absolutePath}' /data/local/tmp/libnx_payload.so && " +
                        "chmod 755 /data/local/tmp/nx_injector && " +
                        "chmod 644 /data/local/tmp/libnx_payload.so && " +
                        "rm -f /data/local/tmp/nx_payload.txt && " +
                        "PID=\$(pidof com.dts.freefireth | tr ' ' '\\n' | head -n1) && " +
                        "if [ -z \"\$PID\" ]; then echo 'GAME_NOT_RUNNING'; exit 1; fi && " +
                        "/data/local/tmp/nx_injector \$PID /data/local/tmp/libnx_payload.so"

                val p = ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                val out = p.inputStream.bufferedReader().readText()
                val code = p.waitFor()
                w("su exit=$code out=${out.trim().take(200)}")

                runOnUiThread {
                    val marker = File("/data/local/tmp/nx_payload.txt")
                    val markerText = if (marker.exists()) marker.readText().trim() else "(não existe)"
                    status.text = "exit=$code\nsaida:\n${out.trim()}\nmarker: $markerText"
                }
            } catch (t: Throwable) {
                w("INJECT ERR: ${t.message}")
                runOnUiThread { status.text = "ERR: ${t.message}" }
            } finally {
                busy = false
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        diagExec.shutdown()
    }
}