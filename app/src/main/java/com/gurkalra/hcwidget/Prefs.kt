package com.gurkalra.hcwidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Book(
    val id: Int,
    val title: String,
    val author: String,
    val pages: Int,
    val pagesRead: Int,
    val cover: String?
) {
    val percent: Float
        get() = if (pages > 0) (pagesRead * 100f / pages).coerceIn(0f, 100f) else 0f
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("hc", Context.MODE_PRIVATE)

    fun token(c: Context): String? = sp(c).getString("token", null)?.takeIf { it.isNotBlank() }
    fun setToken(c: Context, t: String) = sp(c).edit().putString("token", t.trim()).apply()

    fun saveBooks(c: Context, list: List<Book>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject()
                .put("id", it.id).put("title", it.title).put("author", it.author)
                .put("pages", it.pages).put("read", it.pagesRead).put("cover", it.cover ?: ""))
        }
        sp(c).edit().putString("books", arr.toString()).apply()
    }

    fun books(c: Context): List<Book> {
        val arr = JSONArray(sp(c).getString("books", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Book(o.getInt("id"), o.getString("title"), o.getString("author"),
                o.getInt("pages"), o.getInt("read"), o.getString("cover").ifBlank { null })
        }
    }

    // Approximate streak: a day counts if total pages read went up between syncs.
    fun markProgress(c: Context, total: Int) {
        val s = sp(c)
        val last = s.getInt("lastTotal", -1)
        val days = s.getStringSet("days", emptySet())!!.toMutableSet()
        if (last != -1 && total > last) days.add(LocalDate.now().toString())
        s.edit().putStringSet("days", days).putInt("lastTotal", total).apply()
    }

    fun streak(c: Context): Int {
        val days = sp(c).getStringSet("days", emptySet())!!
        var d = LocalDate.now()
        if (d.toString() !in days) d = d.minusDays(1)
        var n = 0
        while (d.toString() in days) { n++; d = d.minusDays(1) }
        return n
    }

    private fun encode(list: List<Book>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject()
                .put("id", it.id).put("title", it.title).put("author", it.author)
                .put("pages", it.pages).put("read", it.pagesRead).put("cover", it.cover ?: ""))
        }
        return arr.toString()
    }

    private fun decode(s: String?): List<Book> {
        val arr = JSONArray(s ?: "[]")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Book(o.getInt("id"), o.getString("title"), o.getString("author"),
                o.getInt("pages"), o.getInt("read"), o.getString("cover").ifBlank { null })
        }
    }

    fun saveWant(c: Context, list: List<Book>) =
        sp(c).edit().putString("want", encode(list)).apply()

    fun want(c: Context): List<Book> = decode(sp(c).getString("want", "[]"))
}