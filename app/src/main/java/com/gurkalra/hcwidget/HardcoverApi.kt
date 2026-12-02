package com.gurkalra.hcwidget

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

object HardcoverApi {
    private val http = OkHttpClient()

    private const val READING = """
        query { me { user_books(where: {status_id: {_eq: 2}}) {
            user_book_reads(order_by: {id: desc}, limit: 1) { progress progress_pages }
            book { id title pages image { url } contributions { author { name } } }
        } } }
    """

    private const val WANT = """
        query { me { user_books(where: {status_id: {_eq: 1}}, order_by: {id: desc}, limit: 10) {
            book { id title pages image { url } contributions { author { name } } }
        } } }
    """

    fun currentlyReading(ctx: Context, token: String): List<Book> = fetch(ctx, token, READING)
    fun wantToRead(ctx: Context, token: String): List<Book> = fetch(ctx, token, WANT)

    private fun fetch(ctx: Context, token: String, query: String): List<Book> {
        val body = JSONObject().put("query", query).toString()
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url("https://api.hardcover.app/v1/graphql")
            .header("authorization", if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token")
            .header("user-agent", "HCWidget/1.0 (personal widget)")
            .post(body).build()

        val json = http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "HTTP ${r.code}" }
            JSONObject(r.body!!.string())
        }
        val me = json.getJSONObject("data").get("me")
        val user = if (me is JSONArray) me.getJSONObject(0) else me as JSONObject
        val items = user.getJSONArray("user_books")

        return (0 until items.length()).map { i ->
            val ub = items.getJSONObject(i)
            val b = ub.getJSONObject("book")
            val pages = b.optInt("pages", 0)
            val read = ub.optJSONArray("user_book_reads")?.optJSONObject(0)
            val pp = read?.optInt("progress_pages", 0) ?: 0
            val pct = read?.optDouble("progress", 0.0) ?: 0.0
            val pagesRead = if (pp > 0) pp else (pct / 100.0 * pages).roundToInt()
            val author = b.optJSONArray("contributions")?.optJSONObject(0)
                ?.optJSONObject("author")?.optString("name") ?: "Unknown"
            val id = b.getInt("id")
            Book(id, b.getString("title"), author, pages, pagesRead,
                download(ctx, id, b.optJSONObject("image")?.optString("url")))
        }
    }

    private fun download(ctx: Context, id: Int, url: String?): String? {
        if (url.isNullOrBlank()) return null
        val name = "cover_$id.jpg"
        val f = File(ctx.filesDir, name)
        if (f.exists()) return name
        return try {
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) null else { f.writeBytes(r.body!!.bytes()); name }
            }
        } catch (e: Exception) { null }
    }
}