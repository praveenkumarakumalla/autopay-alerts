package com.autopay.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    const val CH_REMINDER = "reminders"
    const val CH_MONEY = "money"
    const val CH_FRAUD = "fraud"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CH_REMINDER, "AutoPay reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Upcoming auto-debit reminders"
        })
        nm.createNotificationChannel(NotificationChannel(CH_MONEY, "Money in / out", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Credits and debits detected from bank SMS"
        })
        nm.createNotificationChannel(NotificationChannel(CH_FRAUD, "Fraud warnings", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Suspicious messages with links, challans, KYC scams"
        })
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, channel: String, id: Int, title: String, text: String, color: Int = 0xFF5B3DF5.toInt(), largeIcon: android.graphics.Bitmap? = null) {
        if (!canNotify(ctx)) return
        val open = Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pi = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(color)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .setCategory(if (channel == CH_REMINDER) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(pi)
            .setPriority(if (channel == CH_MONEY) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (_: SecurityException) {
        }
    }
}
