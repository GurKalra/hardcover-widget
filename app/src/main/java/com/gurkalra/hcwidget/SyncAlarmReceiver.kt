package com.gurkalra.hcwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock

class SyncAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return
        val sp = c.getSharedPreferences("hc", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - sp.getLong("lastAlarmSync", 0L) < 40_000L) return
        sp.edit().putLong("lastAlarmSync", now).apply()
        Sync.now(c)
    }

    companion object {
        private const val EVERY = 60_000L

        fun schedule(c: Context) {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                c, 7, Intent(c, SyncAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + EVERY, EVERY, pi
            )
        }
    }
}