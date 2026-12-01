package com.autopay.alerts

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        try { ReminderScheduler.scheduleNext(this) } catch (_: Throwable) {}
    }
}
