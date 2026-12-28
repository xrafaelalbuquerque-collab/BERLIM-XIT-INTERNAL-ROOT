package com.ksnexus.nx

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val root = LinearLayout(this)
            root.orientation = LinearLayout.VERTICAL
            root.gravity = Gravity.CENTER_HORIZONTAL
            root.setPadding(48, 48, 48, 48)
            root.setBackgroundColor(Color.rgb(11, 15, 20))

            status = TextView(this)
            status.text = "pronto"
            status.setTextColor(Color.WHITE)
            status.textSize = 12f
            status.gravity = Gravity.CENTER
            status.setPadding(0, 24, 0, 24)

            val open = Button(this)
            open.text = "1. Abrir Free Fire"
            open.setOnClickListener {
                status.text = "botão 1 clicado"
                Log.i("NXDIAG", "click 1")
                safeOpenFF()
            }

            val inject = Button(this)
            inject.text = "2. Injetar"
            inject.setOnClickListener {
                status.text = "botão 2 clicado"
                Log.i("NXDIAG", "click 2")
                safeInject()
            }

            val both = Button(this)
            both.text = "Abrir + Injetar (aguarda 8s)"
            both.setOnClickListener {
                status.text = "botão 3 clicado"
                Log.i("NXDIAG", "click 3")
                safeOpenFF()
                Thread {
                    try { Thread.sleep(8000) } catch (_: InterruptedException) {}
                    safeInject()
                }.start()
            }

            root.addView(status, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            root.addView(open, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            root.addView(inject, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            root.addView(both, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            setContentView(root)
            Log.i("NXDIAG", "onCreate done")
        } catch (t: Throwable) {
            Log.e("NXDIAG", "onCreate err", t)
            val tv = TextView(this)
            tv.text = "ERRO: ${t.message}"
            tv.setTextColor(Color.RED)
            setContentView(tv)
        }
    }

    override fun onResume() {
        super.onResume()
        Log.i("NXDIAG", "onResume")
    }

    private fun safeOpenFF() {
        try {
            openFF()
        } catch (t: Throwable) {
            status.text = "ERR abrir: ${t.message}"
            Log.e("NXDIAG", "openFF err", t)
        }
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

    private fun safeInject() {
        if (busy) return
        busy = true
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
                        "PID=\$(pidof com.dts.freefireth | tr ' ' '\\n' | head -n1) && " +
                        "if [ -z \"\$PID\" ]; then echo 'GAME_NOT_RUNNING'; exit 1; fi && " +
                        "/data/local/tmp/nx_injector \$PID /data/local/tmp/libnx_payload.so"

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
            } catch (t: Throwable) {
                Log.e("NXDIAG", "inject err", t)
                runOnUiThread { status.text = "ERR: ${t.message}" }
            } finally {
                busy = false
            }
        }.start()
    }
}