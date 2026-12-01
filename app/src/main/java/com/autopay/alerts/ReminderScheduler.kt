package com.autopay.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.autopay.alerts.data.Prefs
import com.autopay.alerts.receivers.ReminderReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    const val ACTION_CHECK = "com.autopay.alerts.ACTION_DAILY_CHECK"

    fun scheduleNext(ctx: Context) {
        val prefs = Prefs(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = LocalDateTime.now()
        val hours = buildList {
            add(prefs.reminderHour)
            if (prefs.eveningReminder) add(19)
        }.distinct().sorted()

        var next: LocalDateTime? = null
        for (h in hours) {
            val c = LocalDateTime.of(LocalDate.now(), LocalTime.of(h, 0))
            if (c.isAfter(now.plusMinutes(1))) { next = c; break }
        }
        if (next == null) next = LocalDateTime.of(LocalDate.now().plusDays(1), LocalTime.of(hours.first(), 0))
        val triggerAt = next!!.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_CHECK)
        val pi = PendingIntent.getBroadcast(ctx, 4242, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }
}
