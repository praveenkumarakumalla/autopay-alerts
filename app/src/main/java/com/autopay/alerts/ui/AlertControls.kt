package com.autopay.alerts.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.ReminderScheduler
import com.autopay.alerts.data.Prefs
import com.autopay.alerts.receivers.UpiNotificationListener

/** What can stop voice alerts on this phone. */
object AlertHealth {
    data class Item(val title: String, val ok: Boolean, val critical: Boolean, val icon: ImageVector, val fix: (Context) -> Unit)

    fun items(ctx: Context): List<Item> = listOf(
        Item("SMS permission", Perms.hasSms(ctx), true, Icons.Filled.Sms) { openAppDetails(it) },
        Item("UPI app notifications", UpiNotificationListener.isEnabled(ctx), true, Icons.Filled.Payments) { openNotifAccess(it) },
        Item("Notifications allowed", Perms.hasNotif(ctx), false, Icons.Filled.Notifications) { openAppDetails(it) },
        Item("Battery: not optimised", Perms.batteryOk(ctx), true, Icons.Filled.BatteryChargingFull) { openBatterySettings(it) },
        Item("Alarms & reminders", ReminderScheduler.canExact(ctx), false, Icons.Filled.Alarm) { openExactAlarm(it) },
        Item("Voice alerts on", Prefs(ctx).voiceEnabled && Prefs(ctx).alertVolume > 0, true, Icons.Filled.VolumeUp) { },
    )

    fun problems(ctx: Context) = items(ctx).count { !it.ok && it.critical }

    fun openAppDetails(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    /** Xiaomi / Oppo / Realme / Vivo / Huawei / Asus "Autostart" screens; falls back to app settings. */
    fun openAutostart(ctx: Context) {
        val targets = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity",
        )
        for ((pkg, cls) in targets) {
            try {
                ctx.startActivity(Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
            } catch (_: Exception) {}
        }
        openAppDetails(ctx)
    }
}

@Composable
fun HealthCheckCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val items = remember(tick) { AlertHealth.items(ctx) }
    SectionCard("Alert health check") {
        Text("Everything must be ✅ for voice alerts to work when the app is closed.", fontSize = 13.sp, color = AppColors.TextSub)
        Spacer(Modifier.height(6.dp))
        items.forEachIndexed { i, it ->
            if (i > 0) Separator(44.dp)
            SettingsRow(
                it.icon, if (it.ok) AppColors.Credit else AppColors.Debit, it.title,
                if (it.ok) "OK" else "Needs fixing",
                trailing = {
                    if (it.ok) Icon(Icons.Filled.CheckCircle, null, tint = AppColors.Credit)
                    else TextButton(onClick = { it.fix(ctx) }) { Text("Fix", color = AppColors.Blue, fontWeight = FontWeight.Bold) }
                },
            )
        }
        Separator(44.dp)
        SettingsRow(Icons.Filled.RocketLaunch, AppColors.Warn, "Autostart (Xiaomi, Vivo, Oppo, Realme)",
            "Turn ON for AutoPay Alerts, else the phone blocks alerts", onClick = { AlertHealth.openAutostart(ctx) })
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { vm.testVoice() }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
        ) { Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Play test alert", fontWeight = FontWeight.Bold) }
    }
}

/** Volume + night quiet mode, opened from the speaker button on top. */
@Composable
fun VolumeDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    var vol by remember { mutableFloatStateOf(p.alertVolume.toFloat()) }
    var quiet by remember { mutableStateOf(p.quietEnabled) }
    var qStart by remember { mutableIntStateOf(p.quietStart) }
    var qEnd by remember { mutableIntStateOf(p.quietEnd) }
    var qVol by remember { mutableFloatStateOf(p.quietVolume.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        title = { Text("Alert volume", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (vol < 1f) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, null, tint = AppColors.Blue)
                    Slider(
                        value = vol, onValueChange = { vol = it }, onValueChangeFinished = { p.alertVolume = vol.toInt() },
                        valueRange = 0f..100f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    Text("${vol.toInt()}%", fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Bedtime, null, tint = AppColors.Indigo)
                    Spacer(Modifier.width(8.dp))
                    Text("Night quiet mode", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IOSSwitch(quiet) { quiet = it; p.quietEnabled = it }
                }
                if (quiet) {
                    Spacer(Modifier.height(6.dp))
                    HourStepper("From", qStart) { qStart = it; p.quietStart = it }
                    HourStepper("To", qEnd) { qEnd = it; p.quietEnd = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Night volume", fontSize = 14.sp, modifier = Modifier.width(96.dp))
                        Slider(
                            value = qVol, onValueChange = { qVol = it }, onValueChangeFinished = { p.quietVolume = qVol.toInt() },
                            valueRange = 0f..100f, modifier = Modifier.weight(1f),
                        )
                        Text(if (qVol < 1f) "Silent" else "${qVol.toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                    }
                    Text("At night only a notification is shown when set to Silent.", fontSize = 12.sp, color = AppColors.TextSub)
                }
            }
        },
        confirmButton = { TextButton(onClick = { p.alertVolume = vol.toInt(); p.quietVolume = qVol.toInt(); vm.testVoice() }) { Text("Test", color = AppColors.Blue, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done", color = AppColors.Blue) } },
    )
}

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, modifier = Modifier.width(96.dp))
        IconButton(onClick = { onChange((hour + 23) % 24) }) { Icon(Icons.Filled.Remove, "Earlier") }
        Text(String.format("%02d:00", hour), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        IconButton(onClick = { onChange((hour + 1) % 24) }) { Icon(Icons.Filled.Add, "Later") }
    }
}
