package com.autopay.alerts.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.autopay.alerts.AlertEngine
import com.autopay.alerts.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = try { Telephony.Sms.Intents.getMessagesFromIntent(intent) } catch (e: Exception) { null }
        if (messages.isNullOrEmpty()) return
        // Group multipart messages by sender
        val bySender = LinkedHashMap<String, StringBuilder>()
        for (m in messages) {
            if (m == null) continue
            val s = m.displayOriginatingAddress ?: m.originatingAddress ?: ""
            bySender.getOrPut(s) { StringBuilder() }.append(m.displayMessageBody ?: m.messageBody ?: "")
        }
        val app = context.applicationContext
        val pending = goAsync()
        receiverScope.launch {
            try {
                val now = System.currentTimeMillis()
                for ((sender, body) in bySender) AlertEngine.onSmsReceived(app, sender, body.toString(), now)
            } catch (e: Throwable) {
                Log.e("SmsReceiver", "failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        receiverScope.launch {
            try {
                AlertEngine.dailyCheck(app, AlertEngine.currentSlot())
                try { com.autopay.alerts.Updater.checkAndNotify(app) } catch (_: Throwable) {}
            } catch (e: Throwable) {
                Log.e("ReminderReceiver", "failed", e)
            } finally {
                try { ReminderScheduler.scheduleNext(app) } catch (_: Throwable) {}
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try { ReminderScheduler.scheduleNext(context.applicationContext) } catch (e: Throwable) { Log.e("BootReceiver", "failed", e) }
    }
}
