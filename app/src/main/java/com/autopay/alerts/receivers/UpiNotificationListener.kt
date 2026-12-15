package com.autopay.alerts.receivers

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.autopay.alerts.AlertEngine
import com.autopay.alerts.data.NotifParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Listens to payment notifications from UPI / bank apps only (see NotifParser.apps). */
class UpiNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        val isSmsApp = n.packageName in SMS_APPS
        if (!isSmsApp && NotifParser.appFor(n.packageName) == null) return
        val note = n.notification ?: return
        if (note.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (note.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        val ex = note.extras ?: return
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val pkg = n.packageName
        val time = n.postTime
        if (isSmsApp) {
            // Backup path: some phones (Xiaomi/Vivo/Oppo) block the SMS broadcast for background apps.
            scope.launch {
                try { AlertEngine.onSmsReceived(applicationContext, title, text, time) } catch (e: Throwable) { Log.e("UpiListener", "sms", e) }
            }
            return
        }
        scope.launch {
            try {
                val txn = NotifParser.parse(pkg, title, text, time, -(time * 10 + (pkg.hashCode() and 7))) ?: return@launch
                AlertEngine.onUpiPayment(applicationContext, txn)
            } catch (e: Throwable) {
                Log.e("UpiListener", "failed", e)
            }
        }
    }

    companion object {
        /** Default SMS apps whose notifications carry the bank SMS text. */
        val SMS_APPS = setOf(
            "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms",
            "com.android.messaging", "com.oneplus.mms", "com.truecaller", "com.miui.smsextra",
        )

        fun isEnabled(ctx: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

        fun component(ctx: Context) = ComponentName(ctx, UpiNotificationListener::class.java)
    }
}
