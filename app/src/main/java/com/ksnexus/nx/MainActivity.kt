package com.ksnexus.nx

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 0, 48, 0)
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
        open.setOnClickListener { openFF() }

        val inject = Button(this).apply { text = "2. Injetar" }
        inject.setOnClickListener { doInject() }

        val startBoth = Button(this).apply { text = "Abrir + Injetar (aguarda 8s)" }
        startBoth.setOnClickListener {
            openFF()
            status.text = "aguardando FF abrir..."
            Thread {
                Thread.sleep(8000)
                doInject()
            }.start()
        }

        listOf(status, open, inject, startBoth).forEach {
            root.addView(it, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(root)
    }

    private fun openFF() {
        val pkgs = listOf("com.dts.freefireth", "com.dts.freefiremax")
        for (pkg in pkgs) {
            val i = packageManager.getLaunchIntentForPackage(pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            }
        }
        status.text = "não achei o Free Fire instalado"
    }

    private fun doInject() {
        status.text = "extraindo..."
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

                val cmd = "cp '${injectorLocal.absolutePath}' /data/local/tmp/nx_injector && " +
                        "cp '${payloadLocal.absolutePath}' /data/local/tmp/libnx_payload.so && " +
                        "chmod 755 /data/local/tmp/nx_injector && " +
                        "chmod 644 /data/local/tmp/libnx_payload.so && " +
                        "rm -f /data/local/tmp/nx_payload.txt && " +
                        "PID=$(pidof com.dts.freefireth | tr ' ' '\\n' | head -n1) && " +
                        "if [ -z \"$PID\" ]; then echo 'GAME_NOT_RUNNING'; exit 1; fi && " +
                        "/data/local/tmp/nx_injector $PID /data/local/tmp/libnx_payload.so"

                val p = ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                val out = p.inputStream.bufferedReader().readText()
                val code = p.waitFor()

                runOnUiThread {
                    val marker = File("/data/local/tmp/nx_payload.txt")
                    val markerText = if (marker.exists()) marker.readText().trim() else "(não existe)"
                    status.text = "exit=$code\nsaida:\n${out.trim()}\nmarker: $markerText"
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "ERR: ${e.message}" }
            }
        }.start()
    }
}
