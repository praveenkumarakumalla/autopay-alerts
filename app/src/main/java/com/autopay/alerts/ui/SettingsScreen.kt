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
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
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
    var sfx by remember { mutableStateOf(p.soundFx) }
    var evening by remember { mutableStateOf(p.eveningReminder) }
    var lang by remember { mutableStateOf(p.language) }
    var hour by remember { mutableIntStateOf(p.reminderHour) }
    var rate by remember { mutableFloatStateOf(p.speechRate) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        SectionCard("Voice alerts") {
            ToggleRow("Voice alerts (loud speaker)", voice) { voice = it; p.voiceEnabled = it }
            ToggleRow("Speak money received", credit) { credit = it; p.voiceCredit = it }
            ToggleRow("Speak money debited", debit) { debit = it; p.voiceDebit = it }
            ToggleRow("Speak auto-debit reminders", reminder) { reminder = it; p.voiceReminder = it }
            ToggleRow("Speak fraud warnings", fraud) { fraud = it; p.voiceFraud = it }
            ToggleRow("Sound effects (sync blips & chime)", sfx) { sfx = it; p.soundFx = it }
            Spacer(Modifier.height(8.dp))
            Text("Speech speed", fontSize = 13.sp, color = AppColors.TextSub)
            Slider(value = rate, onValueChange = { rate = it }, onValueChangeFinished = { p.speechRate = rate }, valueRange = 0.6f..1.4f)
            Button(onClick = { vm.testVoice() }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Test voice")
            }
        }
        HealthCheckCard(vm)
        SecurityCard()
        SelfTransferCard(vm)
        TrustedSendersCard(vm)
        VoiceEngineCard(vm, lang)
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
            Text(
                "You get a notification for every auto-debit 1 day before (and on the day), with voice at these times.",
                fontSize = 12.sp, color = AppColors.TextSub,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                val sample = com.autopay.alerts.data.UpcomingDebit(
                    key = "test_netflix", merchant = com.autopay.alerts.data.Merchant("netflix", "Netflix", 0xFFE50914, "Entertainment"),
                    amount = 499.0, dueDate = System.currentTimeMillis() + 86_400_000L,
                    bankName = "HDFC Bank", bankShort = "HDFC", bankColor = 0xFF004C8F,
                    source = "Test", createdAt = System.currentTimeMillis(), smsBody = null,
                )
                com.autopay.alerts.AlertEngine.notifyUpcoming(ctx, listOf(sample))
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.NotificationsActive, null); Spacer(Modifier.width(8.dp)); Text("Send test reminder notification")
            }
        }
        SectionCard("Background & battery") {
            Text("Allow these so voice alerts work even when the app is closed.", fontSize = 12.sp, color = AppColors.TextSub)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { openBatterySettings(ctx) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) { Text("Battery: don't optimise this app") }
            if (Build.VERSION.SDK_INT >= 31) {
                OutlinedButton(onClick = { openExactAlarm(ctx) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) { Text("Allow alarms & reminders") }
            }
            OutlinedButton(onClick = {
                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { ctx.startActivity(i) } catch (_: Exception) {}
            }, modifier = Modifier.fillMaxWidth()) { Text("App permissions") }
        }
        SectionCard("UPI app payments") {
            val on = remember { com.autopay.alerts.receivers.UpiNotificationListener.isEnabled(ctx) }
            SettingsRow(
                Icons.Filled.Payments, AppColors.Indigo, "Read UPI app notifications",
                if (on) "On · PhonePe, GPay, Paytm, BHIM, CRED, MobiKwik, bank apps" else "Off · tap to allow (needed for ₹500 & below from Jan 2027)",
                onClick = { openNotifAccess(ctx) },
            )
        }
        SectionCard("Family") {
            SettingsRow(
                Icons.Filled.Share, AppColors.Credit, "Share app with family",
                "Send the download link on WhatsApp", onClick = { shareApp(ctx) },
            )
        }
        SectionCard("App updates") {
            SettingsRow(
                Icons.Filled.SystemUpdate, AppColors.Blue, "Check for updates",
                vm.updateChecked ?: ("Installed " + com.autopay.alerts.BuildConfigInfo.versionName(ctx) + " · updates are checked automatically"),
                onClick = { vm.checkUpdate(manual = true) },
            )
        }
        SectionCard("Data") {
            SettingsRow(Icons.Filled.Refresh, AppColors.Blue, "Rescan all messages", "Runs the full scan again", onClick = { vm.refresh() })
        }
        SectionCard("About") {
            Text("AutoPay Alerts " + BuildConfigInfo.versionName(ctx), fontWeight = FontWeight.Bold)
            Text(
                "SMS are read and analysed only on your phone; no SMS or bank data is uploaded. " +
                    "If you turn on Gemini AI voice, only the short spoken sentence (e.g. \"Netflix, 499 rupees tomorrow\") is sent to Google to create the audio.",
                fontSize = 12.sp, color = AppColors.TextSub,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        IOSSwitch(checked, onChange)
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceEngineCard(vm: MainViewModel, lang: String) {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()
    var engine by remember { mutableStateOf(p.voiceEngine) }
    var key by remember { mutableStateOf(p.geminiKey) }
    var gVoice by remember { mutableStateOf(p.geminiVoice) }
    var gModel by remember { mutableStateOf(p.geminiModel) }
    var voiceMenu by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    var showPhoneVoices by remember { mutableStateOf(false) }

    SectionCard("Voice type") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = engine == "phone", onClick = { engine = "phone"; p.voiceEngine = "phone" })
            Column(Modifier.weight(1f)) {
                Text("Phone voice (offline, free)", fontWeight = FontWeight.Bold)
                Text("Best male voice installed on your phone is picked automatically.", fontSize = 12.sp, color = AppColors.TextSub)
            }
        }
        OutlinedButton(onClick = { showPhoneVoices = true }, modifier = Modifier.fillMaxWidth().padding(start = 40.dp)) {
            Icon(Icons.Filled.RecordVoiceOver, null); Spacer(Modifier.width(8.dp)); Text("Choose phone voice")
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = engine == "gemini", onClick = { engine = "gemini"; p.voiceEngine = "gemini" })
            Column(Modifier.weight(1f)) {
                Text("Gemini AI voice (natural human male)", fontWeight = FontWeight.Bold)
                Text("Real human-like voice in English & Telugu. Needs internet + a free Gemini API key. Falls back to phone voice when offline.", fontSize = 12.sp, color = AppColors.TextSub)
            }
        }
        if (engine == "gemini") {
            Column(Modifier.padding(start = 12.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it.trim(); p.geminiKey = it.trim() },
                    label = { Text("Gemini API key") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                }) { Text("Get a free key at aistudio.google.com/apikey") }
                ExposedDropdownMenuBox(expanded = voiceMenu, onExpandedChange = { voiceMenu = it }) {
                    OutlinedTextField(
                        value = gVoice, onValueChange = {}, readOnly = true, label = { Text("Male voice") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceMenu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = voiceMenu, onDismissRequest = { voiceMenu = false }) {
                        com.autopay.alerts.voice.GeminiTts.maleVoices.forEach { v ->
                            DropdownMenuItem(text = { Text(v) }, onClick = { gVoice = v; p.geminiVoice = v; voiceMenu = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = modelMenu, onExpandedChange = { modelMenu = it }) {
                    OutlinedTextField(
                        value = gModel, onValueChange = {}, readOnly = true, label = { Text("Model") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                        com.autopay.alerts.voice.GeminiTts.models.forEach { m ->
                            DropdownMenuItem(text = { Text(m, fontSize = 13.sp) }, onClick = { gModel = m; p.geminiModel = m; modelMenu = false })
                        }
                    }
                }
Button(
                    onClick = { vm.testGemini() }, enabled = key.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Test Gemini voice")
                }
                vm.geminiStatus?.let { st ->
                    Text(
                        st, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        color = if (st.startsWith("✅")) AppColors.Credit else if (st.startsWith("❌")) AppColors.Debit else AppColors.TextSub,
                    )
                }
            }
        }
    }

    if (showPhoneVoices) {
        var voices by remember { mutableStateOf<List<android.speech.tts.Voice>?>(null) }
        var selected by remember { mutableStateOf(p.phoneVoice(lang)) }
        LaunchedEffect(lang) { voices = com.autopay.alerts.voice.VoiceAnnouncer.listPhoneVoices(ctx, lang) }
        AlertDialog(
            onDismissRequest = { showPhoneVoices = false },
            confirmButton = { TextButton(onClick = { showPhoneVoices = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { p.setPhoneVoice(lang, null); selected = null }) { Text("Auto (best male)") } },
            title = { Text("Phone voices", fontWeight = FontWeight.ExtraBold) },
            text = {
                val list = voices
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    when {
                        list == null -> CircularProgressIndicator()
                        list.isEmpty() -> Text("No voices installed for this language. Install \"Speech Services by Google\" and download the voice data in Text-to-speech settings.", fontSize = 13.sp)
                        else -> list.forEach { v ->
                            val male = com.autopay.alerts.voice.VoiceAnnouncer.isLikelyMale(v)
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = selected == v.name, onClick = { selected = v.name; p.setPhoneVoice(lang, v.name) })
                                Column(Modifier.weight(1f)) {
                                    Text(v.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(
                                        (if (male) "Male · " else "") + (if (v.quality >= 400) "High quality" else "Normal") +
                                            (if (v.isNetworkConnectionRequired) " · online" else " · offline"),
                                        fontSize = 11.sp, color = if (male) AppColors.Brand else AppColors.TextSub,
                                    )
                                }
                                IconButton(onClick = { scope.launch { com.autopay.alerts.voice.VoiceAnnouncer.previewPhoneVoice(ctx, v.name, lang) } }) {
                                    Icon(Icons.Filled.PlayCircle, "Preview", tint = AppColors.Brand)
                                }
                            }
                        }
                    }
                }
            },
            containerColor = Color.White,
        )
    }
}


@Composable
private fun SecurityCard() {
    val ctx = LocalContext.current
    val mp = remember { com.autopay.alerts.data.MoneyPrefs(ctx) }
    var lock by remember { mutableStateOf(mp.appLock) }
    var hide by remember { mutableStateOf(Privacy.hidden) }
    val canLock = remember { com.autopay.alerts.AppLock.available(ctx) }
    SectionCard("Privacy & security") {
        SettingsRow(
            Icons.Filled.Fingerprint, AppColors.Debit, "App lock",
            if (canLock) "Fingerprint, face or screen lock" else "Set a screen lock on your phone first",
            trailing = {
                IOSSwitch(lock) { on ->
                    if (!canLock) return@IOSSwitch
                    val act = ctx as? androidx.fragment.app.FragmentActivity
                    if (act != null) {
                        com.autopay.alerts.AppLock.prompt(act, if (on) "Turn on app lock" else "Turn off app lock") { ok ->
                            if (ok) { lock = on; mp.appLock = on }
                        }
                    }
                }
            },
        )
        Separator(44.dp)
        SettingsRow(
            Icons.Filled.VisibilityOff, AppColors.Indigo, "Hide amounts", "Show ₹•••• everywhere (tap 👁 on top to toggle)",
            trailing = { IOSSwitch(hide) { hide = it; Privacy.hidden = it; mp.hideAmounts = it } },
        )
    }
}


@Composable
private fun SelfTransferCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    var names by remember { mutableStateOf(p.myNames) }
    SectionCard("Self transfers") {
        Text(
            "Money moved between your own accounts and your own credit card bill payments are NOT counted as spending or income. " +
                "Add your name as banks print it (e.g. PRAVEEN KUMAR) so transfers to yourself are detected.",
            fontSize = 13.sp, color = AppColors.TextSub,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = names, onValueChange = { names = it; p.myNames = it },
            label = { Text("Your name(s), comma separated") }, singleLine = true,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { vm.refresh(showScanner = false) }) { Text("Apply & re-scan", color = AppColors.Blue, fontWeight = FontWeight.Bold) }
    }
}


@Composable
private fun TrustedSendersCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    val p = remember { Prefs(ctx) }
    var trusted by remember { mutableStateOf(p.trustedSenders) }
    val ignored = vm.state.result?.ignoredSenders.orEmpty().filter { (tok, _) -> tok !in trusted }
    SectionCard("Verified senders only") {
        Text(
            "Money totals use ONLY messages from verified bank & wallet sender IDs (like VM-HDFCBK). " +
                "Messages from phone numbers or unknown senders — e.g. fake \"₹60 lakh credited\" SMS — are ignored and shown in Fraud Shield.",
            fontSize = 13.sp, color = AppColors.TextSub,
        )
        if (ignored.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Ignored senders (tap Trust only if it is really your bank)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            ignored.forEach { (tok, n) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tok, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("$n msgs  ", fontSize = 12.sp, color = AppColors.TextSub)
                    TextButton(onClick = { trusted = trusted + tok; p.trustedSenders = trusted }) { Text("Trust", color = AppColors.Blue, fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (trusted.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Trusted by you", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            trusted.sorted().forEach { tok ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Verified, null, tint = AppColors.Credit, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tok, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { trusted = trusted - tok; p.trustedSenders = trusted }) { Text("Remove", color = AppColors.Debit) }
                }
            }
        }
        TextButton(onClick = { vm.refresh(showScanner = false) }) { Text("Apply & re-scan", color = AppColors.Blue, fontWeight = FontWeight.Bold) }
    }
}


const val APP_DOWNLOAD_URL = "https://github.com/praveenkumarakumalla/autopay-alerts/releases/latest/download/AutoPayAlerts.apk"

fun shareApp(ctx: android.content.Context) {
    val text = "AutoPay Alerts 🔔 – బ్యాంక్ ఆటో డెబిట్స్ ముందే వాయిస్‌లో చెప్తుంది, డబ్బు వస్తే చెప్తుంది, ఫ్రాడ్ SMS పట్టుకుంటుంది.\n\n" +
        "Download: $APP_DOWNLOAD_URL\n\n" +
        "Install తర్వాత: Settings → Apps → AutoPay Alerts → ⋮ → Allow restricted settings → SMS Allow. యాప్‌లో \"UPI app payments\" కూడా Allow చేయండి."
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    try { ctx.startActivity(Intent.createChooser(i, "Share AutoPay Alerts").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}
