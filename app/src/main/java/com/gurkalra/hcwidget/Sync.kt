package com.gurkalra.hcwidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object Sync {
    fun schedule(c: Context) {
        SyncAlarmReceiver.schedule(c)
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("hc-sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }
    fun afterTap(c: Context) {
        val wm = WorkManager.getInstance(c)
        for (sec in listOf(20L, 45L, 90L, 180L, 420L)) {
            wm.enqueueUniqueWork(
                "hc-tap-$sec",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setInitialDelay(sec, TimeUnit.SECONDS)
                    .build()
            )
        }
    }

    fun now(c: Context) {
        WorkManager.getInstance(c).enqueue(OneTimeWorkRequestBuilder<SyncWorker>().build())
    }

    fun refreshWidgets(c: Context) {
        c.getSharedPreferences("hc", Context.MODE_PRIVATE)
            .edit().putLong("ver", System.currentTimeMillis()).apply()
        val m = AppWidgetManager.getInstance(c)
        for ((cls, kind) in listOf(Widget4x2::class.java to "4x2", Widget2x2::class.java to "2x2")) {
            val ids = m.getAppWidgetIds(ComponentName(c, cls))
            Log.d("HCW", "refresh $kind ids=${ids.toList()}")
            for (id in ids) pushWidget(c, m, id, kind)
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
            Log.d("HCW", "synced ${books.size} books: " + books.joinToString { "${it.title} ${it.pagesRead}/${it.pages}" })
            Prefs.saveBooks(ctx, books)
            Prefs.markProgress(ctx, books.sumOf { it.pagesRead })
            if (books.isEmpty()) {
                try {
                    Prefs.saveWant(ctx, HardcoverApi.wantToRead(ctx, token))
                } catch (e: Exception) {
                    Log.e("HCW", "want-to-read failed", e)
                }
            }
            Sync.refreshWidgets(ctx)
            runCatching { UpdateNotifier.maybeNotify(ctx) }
            Result.success()
        } catch (e: Exception) {
            Log.e("HCW", "sync failed", e)
            Result.retry()
        }
    }
}