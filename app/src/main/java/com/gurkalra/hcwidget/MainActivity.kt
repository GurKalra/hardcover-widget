package com.gurkalra.hcwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class MainActivity : AppCompatActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            if (!Prefs.token(this).isNullOrBlank()) { finishOk(); return }
        }

        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        val title = TextView(this).apply { text = "Hardcover Widget"; textSize = 24f }
        val help = TextView(this).apply {
            text = "1. Tap “Get my token” and copy your API token from Hardcover.\n" +
                    "2. Paste it below exactly as shown, including the “Bearer ” at the start.\n" +
                    "    (It works with or without it.)"
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val getToken = Button(this).apply {
            text = "Get my token"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://hardcover.app/account/api")))
            }
        }
        val input = EditText(this).apply {
            hint = "Bearer eyJ… (paste your token)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
        }
        val status = TextView(this).apply { gravity = Gravity.START }
        val save = Button(this).apply { text = "Save & connect" }

        save.setOnClickListener {
            val t = input.text.toString().trim()
            if (t.isEmpty()) { status.text = "Paste your token first."; return@setOnClickListener }
            save.isEnabled = false
            status.text = "Checking…"
            Thread {
                val ok = checkToken(t)
                runOnUiThread {
                    save.isEnabled = true
                    if (ok) {
                        Prefs.setToken(this, t)
                        Sync.schedule(this)
                        Sync.now(this)
                        Toast.makeText(this, "Connected!", Toast.LENGTH_SHORT).show()
                        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) finishOk() else status.text = "Connected ✓"
                    } else {
                        status.text = "That token didn't work. Check it and your internet connection."
                    }
                }
            }.start()
        }

        listOf(title, help, getToken, input, save, status).forEach { root.addView(it) }
        setContentView(root)

        Updater.check(this) { tag, url ->
            root.addView(Button(this).apply {
                text = "Update available: v$tag"
                setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            })
        }
    }

    private fun finishOk() {
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    private fun checkToken(token: String): Boolean = try {
        val auth = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
        val req = Request.Builder()
            .url("https://api.hardcover.app/v1/graphql")
            .header("authorization", auth)
            .header("user-agent", "HardcoverWidget")
            .post("""{"query":"{ me { id } }"}""".toRequestBody("application/json".toMediaType()))
            .build()
        OkHttpClient().newCall(req).execute().use { r ->
            r.isSuccessful && !(r.body?.string() ?: "").contains("\"errors\"")
        }
    } catch (e: Exception) { false }
}