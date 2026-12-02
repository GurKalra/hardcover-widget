    package com.gurkalra.hcwidget

    import android.content.Context
    import android.os.Handler
    import android.os.Looper
    import okhttp3.OkHttpClient
    import okhttp3.Request
    import org.json.JSONObject

    object Updater {
        private const val REPO = "GurKalra/hardcover-widget"

        fun check(ctx: Context, onNew: (tag: String, apkUrl: String) -> Unit) {
            Thread {
                try {
                    val req = Request.Builder()
                        .url("https://api.github.com/repos/$REPO/releases/latest")
                        .header("user-agent", "HardcoverWidget")
                        .build()
                    OkHttpClient().newCall(req).execute().use { r ->
                        if (r.isSuccessful) {
                            val j = JSONObject(r.body!!.string())
                            val tag = j.getString("tag_name").removePrefix("v")
                            val cur = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"
                            var url = j.getString("html_url")
                            val assets = j.getJSONArray("assets")
                            for (i in 0 until assets.length()) {
                                val a = assets.getJSONObject(i)
                                if (a.getString("name").endsWith(".apk")) url = a.getString("browser_download_url")
                            }
                            if (newer(tag, cur)) Handler(Looper.getMainLooper()).post { onNew(tag, url) }
                        }
                    }
                } catch (_: Exception) { }
            }.start()
        }

        fun latestIfNewer(ctx: Context): Pair<String, String>? = try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$REPO/releases/latest")
                .header("user-agent", "HardcoverWidget")
                .build()
            OkHttpClient().newCall(req).execute().use { r ->
                if (!r.isSuccessful) null else {
                    val j = JSONObject(r.body!!.string())
                    val tag = j.getString("tag_name").removePrefix("v")
                    val cur = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"
                    var url = j.getString("html_url")
                    val assets = j.getJSONArray("assets")
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.getString("name").endsWith(".apk")) url = a.getString("browser_download_url")
                    }
                    if (newer(tag, cur)) tag to url else null
                }
            }
        } catch (e: Exception) { null }

        private fun newer(a: String, b: String): Boolean {
            val x = a.split(".").map { it.toIntOrNull() ?: 0 }
            val y = b.split(".").map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(x.size, y.size)) {
                val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
                if (d != 0) return d > 0
            }
            return false
        }
    }