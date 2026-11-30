package com.gurkalra.hcwidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object Sync {
    fun schedule(c: Context) {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("hc-sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun now(c: Context) {
        WorkManager.getInstance(c).enqueue(OneTimeWorkRequestBuilder<SyncWorker>().build())
    }

    fun refreshWidgets(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        for (cls in listOf(Widget4x2::class.java, Widget2x2::class.java)) {
            val ids = m.getAppWidgetIds(ComponentName(c, cls))
            m.notifyAppWidgetViewDataChanged(ids, R.id.stack)
        }
    }
}

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val token = Prefs.token(ctx) ?: return@withContext Result.success()
        try {
            val books = HardcoverApi.currentlyReading(ctx, token)
            val old = Prefs.books(ctx)
            val today = java.time.LocalDate.now().toString()
            val sp = ctx.getSharedPreferences("hc", Context.MODE_PRIVATE)

            Prefs.saveBooks(ctx, books)
            Prefs.markProgress(ctx, books.sumOf { it.pagesRead })

            // redraw only if something changed (or the day rolled over, for the streak)
            if (old != books || sp.getString("refreshDay", "") != today) {
                sp.edit().putString("refreshDay", today).apply()
                Sync.refreshWidgets(ctx)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}