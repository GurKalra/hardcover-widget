package com.gurkalra.hcwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.os.Build
import android.util.TypedValue
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.content.BroadcastReceiver
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.graphics.Bitmap

const val HARDCOVER_PKG = "hardcover.app"

fun pushWidget(c: Context, m: AppWidgetManager, id: Int, kind: String) {
    val ver = c.getSharedPreferences("hc", Context.MODE_PRIVATE).getLong("ver", 0L)
    val rv = RemoteViews(c.packageName, R.layout.widget_root)
    val svc = Intent(c, StackService::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        putExtra("kind", kind)
        data = Uri.parse("hcwidget://$kind/$id?v=$ver")
    }
    rv.setRemoteAdapter(R.id.stack, svc)
    rv.setEmptyView(R.id.stack, R.id.empty)

    val pi = PendingIntent.getActivity(
        c, 0, Intent(c, TapActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )
    rv.setPendingIntentTemplate(R.id.stack, pi)
    rv.setOnClickPendingIntent(
        R.id.empty,
        PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    )
    rv.setTextViewText(
        R.id.empty,
        if (Prefs.token(c).isNullOrBlank()) "Tap to connect Hardcover"
        else "No book in progress.\nStart one in Hardcover."
    )
    m.updateAppWidget(id, rv)
}

abstract class BaseWidget(private val kind: String) : AppWidgetProvider() {

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: android.os.Bundle) {
        m.notifyAppWidgetViewDataChanged(id, R.id.stack)
    }

    override fun onEnabled(c: Context) {
        Sync.schedule(c)
        Sync.now(c)
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        SyncAlarmReceiver.schedule(c)
        for (id in ids) pushWidget(c, m, id, kind)
        m.notifyAppWidgetViewDataChanged(ids, R.id.stack)
    }
}

class Widget4x2 : BaseWidget("4x2")
class Widget2x2 : BaseWidget("2x2")

class StackService : RemoteViewsService() {
    private var unlockRx: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        val rx = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val sp = c.getSharedPreferences("hc", Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                // at most once every 2 minutes
                if (now - sp.getLong("lastUnlockSync", 0L) > 120_000L) {
                    sp.edit().putLong("lastUnlockSync", now).apply()
                    Sync.now(c)
                }
            }
        }
        ContextCompat.registerReceiver(
            this, rx, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        unlockRx = rx
    }

    override fun onDestroy() {
        unlockRx?.let { unregisterReceiver(it) }
        unlockRx = null
        super.onDestroy()
    }

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(
            applicationContext,
            intent.getStringExtra("kind") ?: "4x2",
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        )
}

private class Factory(
    private val ctx: Context,
    kind: String,
    private val widgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var books: List<Book> = emptyList()
    private var want: List<Book> = emptyList()
    private val cache = android.util.LruCache<String, CardParts>(3)
    private val big = kind == "4x2"
    private val d = ctx.resources.displayMetrics.density

    private fun load() {
        books = Prefs.books(ctx)
        want = if (books.isEmpty()) Prefs.want(ctx) else emptyList()
    }

    // 4x2 shows two covers per page, 2x2 shows one
    private fun wantPages(): List<List<Book>> =
        if (big) want.chunked(2) else want.map { listOf(it) }

    override fun onCreate() { load() }
    override fun onDataSetChanged() { load() }
    override fun onDestroy() {}
    override fun getCount() = if (books.isNotEmpty()) books.size else wantPages().size
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 1
    override fun hasStableIds() = true

    override fun getItemId(position: Int): Long {
        if (books.isEmpty()) {
            val pg = wantPages().getOrNull(position) ?: return position.toLong()
            return ("w|" + pg.joinToString(",") { it.id.toString() }).hashCode().toLong()
        }
        val b = books.getOrNull(position) ?: return position.toLong()
        return "${b.id}|${b.pagesRead}".hashCode().toLong()
    }

    override fun getViewAt(position: Int): RemoteViews {
        val o = AppWidgetManager.getInstance(ctx).getAppWidgetOptions(widgetId)
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, if (big) 320 else 150)
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, if (big) 140 else 150)
        val w = (wDp * d).toInt().coerceAtLeast(100)
        val h = (hDp * d).toInt().coerceAtLeast(100)
        val rv = RemoteViews(ctx.packageName, if (big) R.layout.item_4x2 else R.layout.item_2x2)

        if (books.isEmpty()) {
            val pages = wantPages()
            val pg = pages[position]
            if (big) {
                rv.setImageViewBitmap(R.id.card, Renderer.want4x2(ctx, pg, position, pages.size, w, h))
                fillStrip(rv, R.id.title_flip, null)
                fillStrip(rv, R.id.dots_a, null)
                fillStrip(rv, R.id.dots_b, null)
                fillStrip(rv, R.id.dots_c, null)
                fill(rv, R.id.flame_flip, emptyList())
            } else {
                rv.setImageViewBitmap(R.id.card, Renderer.want2x2(ctx, pg[0], position, pages.size, w, h))
            }
            rv.setOnClickFillInIntent(R.id.item_root, Intent())
            return rv
        }

        val b = books[position]
        if (big) {
            val animate = Build.VERSION.SDK_INT >= 31
            val streak = Prefs.streak(ctx)
            val key = "${b.id}|${b.pagesRead}|$streak|$position|${books.size}|$w|$h|$animate"
            val p = cache.get(key) ?: Renderer.parts4x2(ctx, b, streak, position, books.size, w, h, animate)
                .also { cache.put(key, it) }
            rv.setImageViewBitmap(R.id.card, p.card)
            fillStrip(rv, R.id.title_flip, p.titleStrip)
            fillStrip(rv, R.id.dots_a, p.dotsStrips.getOrNull(0))
            fillStrip(rv, R.id.dots_b, p.dotsStrips.getOrNull(1))
            fillStrip(rv, R.id.dots_c, p.dotsStrips.getOrNull(2))
            fill(rv, R.id.flame_flip, p.flameFrames)
        } else {
            rv.setImageViewBitmap(R.id.card, Renderer.card2x2(ctx, b, position, books.size, w, h))
        }
        rv.setOnClickFillInIntent(R.id.item_root, Intent())
        return rv
    }

    private fun fillStrip(rv: RemoteViews, flipId: Int, s: Strip?) {
        rv.removeAllViews(flipId)
        if (s == null || Build.VERSION.SDK_INT < 31) {
            rv.setViewVisibility(flipId, View.GONE)
            return
        }
        val px = TypedValue.COMPLEX_UNIT_PX
        rv.setViewVisibility(flipId, View.VISIBLE)
        rv.setViewLayoutMargin(flipId, RemoteViews.MARGIN_START, s.xPx.toFloat(), px)
        rv.setViewLayoutMargin(flipId, RemoteViews.MARGIN_TOP, s.yPx.toFloat(), px)
        rv.setViewLayoutWidth(flipId, s.winW.toFloat(), px)
        rv.setViewLayoutHeight(flipId, s.winH.toFloat(), px)
        repeat(2) {
            val f = RemoteViews(ctx.packageName, R.layout.strip_image)
            f.setImageViewBitmap(R.id.strip, s.sheet)
            f.setViewLayoutWidth(R.id.strip, s.sheet.width.toFloat(), px)
            f.setViewLayoutHeight(R.id.strip, s.sheet.height.toFloat(), px)
            rv.addView(flipId, f)
        }
    }

    private fun fill(rv: RemoteViews, flipId: Int, frames: List<Bitmap>) {
        rv.removeAllViews(flipId)
        if (frames.isEmpty()) {
            rv.setViewVisibility(flipId, View.GONE)
            return
        }
        rv.setViewVisibility(flipId, View.VISIBLE)
        for (bmp in frames) {
            val f = RemoteViews(ctx.packageName, R.layout.layer_image)
            f.setImageViewBitmap(R.id.layer, bmp)
            rv.addView(flipId, f)
        }
    }
}