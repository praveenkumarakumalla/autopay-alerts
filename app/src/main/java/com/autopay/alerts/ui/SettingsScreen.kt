package com.autopay.alerts.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.BuildConfigInfo
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.ReminderScheduler
import com.autopay.alerts.data.Prefs

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    var voice by remember { mutableStateOf(p.voiceEnabled) }
    var credit by remember { mutableStateOf(p.voiceCredit) }
    var debit by remember { mutableStateOf(p.voiceDebit) }
    var reminder by remember { mutableStateOf(p.voiceReminder) }
    var fraud by remember { mutableStateOf(p.voiceFraud) }
    var loud by remember { mutableStateOf(p.loudMode) }
    var evening by remember { mutableStateOf(p.eveningReminder) }
    var lang by remember { mutableStateOf(p.language) }
    var hour by remember { mutableIntStateOf(p.reminderHour) }
    var rate by remember { mutableFloatStateOf(p.speechRate) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionCard("Voice alerts") {
            ToggleRow("Voice alerts (loud speaker)", voice) { voice = it; p.voiceEnabled = it }
            ToggleRow("Speak money received", credit) { credit = it; p.voiceCredit = it }
            ToggleRow("Speak money debited", debit) { debit = it; p.voiceDebit = it }
            ToggleRow("Speak auto-debit reminders", reminder) { reminder = it; p.voiceReminder = it }
            ToggleRow("Speak fraud warnings", fraud) { fraud = it; p.voiceFraud = it }
            ToggleRow("Loud mode (max volume while speaking)", loud) { loud = it; p.loudMode = it }
            Spacer(Modifier.height(8.dp))
            Text("Speech speed", fontSize = 13.sp, color = AppColors.TextSub)
            Slider(value = rate, onValueChange = { rate = it }, onValueChangeFinished = { p.speechRate = rate }, valueRange = 0.6f..1.4f)
            Button(onClick = { vm.testVoice() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Test voice")
            }
        }
        SectionCard("Voice language") {
            listOf("en" to "English", "te" to "తెలుగు (Telugu)", "hi" to "हिन्दी (Hindi)").forEach { (code, label) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = lang == code, onClick = { lang = code; p.language = code })
                    Text(label)
                }
            }
            Text(
                "Telugu / Hindi need the Google Speech voice data. If not installed, English is used.",
                fontSize = 12.sp, color = AppColors.TextSub,
            )
            TextButton(onClick = {
                try { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
            }) { Text("Open text-to-speech settings") }
        }
        SectionCard("Reminder time") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Morning reminder", modifier = Modifier.weight(1f))
                IconButton(onClick = { hour = (hour - 1).coerceAtLeast(5); p.reminderHour = hour; ReminderScheduler.scheduleNext(ctx) }) { Icon(Icons.Filled.Remove, "Earlier") }
                Text(String.format("%02d:00", hour), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                IconButton(onClick = { hour = (hour + 1).coerceAtMost(13); p.reminderHour = hour; ReminderScheduler.scheduleNext(ctx) }) { Icon(Icons.Filled.Add, "Later") }
            }
            ToggleRow("Evening reminder at 19:00", evening) { evening = it; p.eveningReminder = it; ReminderScheduler.scheduleNext(ctx) }
        }
        SectionCard("Background & battery") {
            Text("Allow these so voice alerts work even when the app is closed.", fontSize = 12.sp, color = AppColors.TextSub)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { openBatterySettings(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Battery: don't optimise this app") }
            if (Build.VERSION.SDK_INT >= 31) {
                OutlinedButton(onClick = { openExactAlarm(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Allow alarms & reminders") }
            }
            OutlinedButton(onClick = {
                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { ctx.startActivity(i) } catch (_: Exception) {}
            }, modifier = Modifier.fillMaxWidth()) { Text("App permissions") }
        }
        SectionCard("About") {
            Text("AutoPay Alerts " + BuildConfigInfo.versionName(ctx), fontWeight = FontWeight.Bold)
            Text(
                "Everything is processed on your phone. No SMS or bank data ever leaves your device — the app has no internet permission.",
                fontSize = 12.sp, color = AppColors.TextSub,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

fun openBatterySettings(ctx: android.content.Context) {
    val pm = ctx.getSystemService(android.os.PowerManager::class.java)
    val intent = if (pm != null && !pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))
    } else Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    try { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
        try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}

fun openExactAlarm(ctx: android.content.Context) {
    if (Build.VERSION.SDK_INT >= 31) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {}
    }
}
