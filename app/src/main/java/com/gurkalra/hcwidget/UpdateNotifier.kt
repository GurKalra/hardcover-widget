package com.gurkalra.hcwidget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

object UpdateNotifier {
    fun maybeNotify(ctx: Context) {
        val sp = ctx.getSharedPreferences("hc", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - sp.getLong("lastUpdateCheck", 0L) < 12 * 3600_000L) return
        sp.edit().putLong("lastUpdateCheck", now).apply()

        val (tag, url) = Updater.latestIfNewer(ctx) ?: return
        if (sp.getString("notifiedTag", "") == tag) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("updates", "App updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val pi = PendingIntent.getActivity(
            ctx, 2, Intent(Intent.ACTION_VIEW, Uri.parse(url)), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, "updates")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Hardcover Widget v$tag is available")
            .setContentText("Tap to download the update")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(42, n)
        sp.edit().putString("notifiedTag", tag).apply()
    }
}