package com.autopay.alerts.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.autopay.alerts.ReminderScheduler

object Perms {
    fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun hasSms(ctx: Context) = granted(ctx, Manifest.permission.READ_SMS) && granted(ctx, Manifest.permission.RECEIVE_SMS)
    fun hasNotif(ctx: Context) = Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS)
    fun batteryOk(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) ?: false
}

@Composable
fun PermissionScreen(onContinue: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val sms = remember(tick) { Perms.hasSms(ctx) }
    val notif = remember(tick) { Perms.hasNotif(ctx) }
    val battery = remember(tick) { Perms.batteryOk(ctx) }
    val exact = remember(tick) { ReminderScheduler.canExact(ctx) }
    val upi = remember(tick) { com.autopay.alerts.receivers.UpiNotificationListener.isEnabled(ctx) }

    var smsBlocked by remember { mutableStateOf(false) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        tick++
        // No dialog shown / denied → Android "restricted settings" or permanently denied
        if (res.values.any { !it }) smsBlocked = true
    }
    val openAppSettings = {
        try {
            ctx.startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + ctx.packageName),
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {}
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    Column(
        Modifier.fillMaxSize().background(AppColors.Bg).verticalScroll(rememberScrollState()),
    ) {
        Box(
            Modifier.fillMaxWidth().background(AppColors.headerBrush).padding(horizontal = 24.dp, vertical = 36.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.NotificationsActive, null, tint = Color.White, modifier = Modifier.size(42.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text("AutoPay Alerts", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Never miss an auto-debit. Hear every credit. Catch fraud SMS.",
                    color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center, fontSize = 14.sp,
                )
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Choose voice language first (helpful for elders)
            val prefs = remember { com.autopay.alerts.data.Prefs(ctx) }
            var lang by remember { mutableStateOf(prefs.language) }
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Voice language / వాయిస్ భాష", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    val codes = listOf("en", "te", "hi")
                    SegmentedControl(listOf("English", "తెలుగు", "हिन्दी"), codes.indexOf(lang).coerceAtLeast(0), Modifier.fillMaxWidth()) { i ->
                        lang = codes[i]; prefs.language = codes[i]
                    }
                }
            }
            PermRow(Icons.Filled.Sms, "Read bank SMS", "Required. Scans bank messages on your phone to find transactions & auto-debits.", sms) {
                if (smsBlocked) openAppSettings()
                else smsLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
            }
            if (!sms && smsBlocked) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.WarnBg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, null, tint = Color(0xFFB45309))
                            Spacer(Modifier.width(8.dp))
                            Text("Android blocked SMS access", fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Apps installed from outside Play Store need one extra step:\n\n" +
                                "1. Tap \"Open App Settings\" below\n" +
                                "2. Tap ⋮ (top-right) → \"Allow restricted settings\"\n" +
                                "3. Permissions → SMS → Allow\n" +
                                "4. Come back here\n\n" +
                                "తెలుగు: App Settings → ⋮ → \"Allow restricted settings\" → Permissions → SMS → Allow",
                            fontSize = 13.sp, color = Color(0xFF78350F),
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { openAppSettings() }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                            Icon(Icons.Filled.Settings, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open App Settings")
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                PermRow(Icons.Filled.Notifications, "Notifications", "Shows reminders and fraud warnings.", notif) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            PermRow(Icons.Filled.Payments, "UPI app payments", "Reads PhonePe / GPay / Paytm payment notifications. Needed because from Jan 2027 banks may not SMS for ₹500 and below.", upi) {
                openNotifAccess(ctx)
            }
            PermRow(Icons.Filled.BatteryChargingFull, "Run in background", "Stops the battery saver from blocking voice alerts.", battery) {
                openBatterySettings(ctx)
            }
            if (Build.VERSION.SDK_INT >= 31) {
                PermRow(Icons.Filled.Alarm, "Alarms & reminders", "Speaks reminders exactly on time, 2 days before each debit.", exact) {
                    openExactAlarm(ctx)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFE7F8EE)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Lock, null, tint = AppColors.Credit)
                Spacer(Modifier.width(10.dp))
                Text("Private: your SMS are read only on this phone and never uploaded.", fontSize = 13.sp, color = Color(0xFF166534))
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onContinue,
                enabled = sms,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(if (sms) "Scan my bank messages" else "Allow SMS access to continue", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermRow(icon: ImageVector, title: String, desc: String, ok: Boolean, onGrant: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(if (ok) AppColors.CreditBg else Color(0xFFEDE9FF)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = if (ok) AppColors.Credit else AppColors.Brand) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(desc, fontSize = 12.sp, color = AppColors.TextSub)
            }
            Spacer(Modifier.width(8.dp))
            if (ok) Icon(Icons.Filled.CheckCircle, "Granted", tint = AppColors.Credit)
            else FilledTonalButton(onClick = onGrant) { Text("Allow") }
        }
    }
}


/** Opens the system screen to allow reading UPI-app notifications. */
fun openNotifAccess(ctx: Context) {
    val pkgCmp = com.autopay.alerts.receivers.UpiNotificationListener.component(ctx)
    val direct = if (Build.VERSION.SDK_INT >= 30) {
        android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, pkgCmp.flattenToString())
    } else null
    val list = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    for (i in listOfNotNull(direct, list)) {
        try { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
    }
}
