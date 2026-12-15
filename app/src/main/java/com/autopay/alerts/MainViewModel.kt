package com.autopay.alerts

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autopay.alerts.data.Prefs
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.SmsRepository
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import com.autopay.alerts.data.UpcomingDebit
import com.autopay.alerts.voice.Phrases
import com.autopay.alerts.voice.VoiceAnnouncer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val loading: Boolean = false,
    val result: ScanResult? = null,
    val speaking: Boolean = false,
    /** true = full-screen scanning animation; false = quiet pull-to-refresh */
    val showScanner: Boolean = true,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    var state by mutableStateOf(UiState())
        private set

    /** Live progress shown by the scanning animation. */
    var progress by mutableStateOf<com.autopay.alerts.data.ScanProgress?>(null)
        private set

    private val ctx get() = getApplication<Application>()

    fun refresh(showScanner: Boolean = true) {
        if (state.loading) return
        state = state.copy(loading = true, showScanner = showScanner || state.result == null)
        progress = com.autopay.alerts.data.ScanProgress()
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val r = withContext(Dispatchers.IO) {
                try {
                    SmsRepository.scan(ctx, onProgress = { p ->
                        viewModelScope.launch(Dispatchers.Main) { progress = p }
                        // keep the scan visible like a live animation
                        try { Thread.sleep(6) } catch (_: InterruptedException) {}
                    }).also {
                        Prefs(ctx).saveUpcoming(it.upcoming)
                        try { AlertEngine.notifyDueSoonOnce(ctx, it.upcoming) } catch (_: Exception) {}
                    }
                } catch (e: Exception) {
                    ScanResult.EMPTY
                }
            }
            val minShow = (if (state.showScanner) 4_000L else 600L) - (System.currentTimeMillis() - started)
            if (minShow > 0) kotlinx.coroutines.delay(minShow)
            if (state.showScanner) {
                // success moment: final numbers + chime + burst animation
                progress = (progress ?: com.autopay.alerts.data.ScanProgress()).copy(
                    scanned = r.totalMessages, total = r.totalMessages, bankSms = r.bankMessages, txns = r.txns.size,
                    autoDebits = r.upcoming.size, fraud = r.fraud.size, done = true,
                )
                kotlinx.coroutines.delay(1_900L)
            }
            progress = null
            state = state.copy(loading = false, result = r)
        }
    }

    private fun say(build: (String) -> List<String>) {
        if (state.speaking) return
        state = state.copy(speaking = true)
        viewModelScope.launch {
            try { VoiceAnnouncer.speak(ctx, build) } finally { state = state.copy(speaking = false) }
        }
    }

    fun speakUpcoming(u: UpcomingDebit) = say { lang -> listOf(Phrases.upcoming(lang, u.merchant.name, u.amount, u.dueDate)) }

    fun speakAllUpcoming(list: List<UpcomingDebit>) = say { lang ->
        if (list.isEmpty()) listOf(
            when (lang) {
                "te" -> "ఈ వారం ఎలాంటి ఆటో డెబిట్స్ లేవు."
                "hi" -> "इस हफ्ते कोई ऑटो डेबिट नहीं है।"
                else -> "No auto debits this week."
            }
        ) else list.map { Phrases.upcoming(lang, it.merchant.name, it.amount, it.dueDate) }
    }

    fun speakTxn(t: Txn) = say { lang ->
        listOf(
            if (t.type == TxnType.CREDIT) Phrases.credit(lang, t.amount, t.counterparty, t.bank.short, t.viaApp)
            else Phrases.debit(lang, t.amount, t.merchant.name, t.bank.short)
        )
    }

    fun testVoice() = say { lang -> listOf(Phrases.test(lang)) }

    var update by mutableStateOf<Updater.Release?>(null)
        private set
    var updateProgress by mutableStateOf<Float?>(null)
        private set
    var updateError by mutableStateOf<String?>(null)
        private set
    var updateChecked by mutableStateOf<String?>(null)
        private set

    fun checkUpdate(manual: Boolean = false) {
        viewModelScope.launch {
            update = Updater.check(ctx)
            if (manual) updateChecked = if (update == null) "You have the latest version" else null
        }
    }

    fun dismissUpdate() { update = null }

    fun startUpdate() {
        val rel = update ?: return
        if (!Updater.canInstall(ctx)) { Updater.openInstallPermission(ctx); return }
        updateError = null
        updateProgress = 0f
        viewModelScope.launch {
            try {
                val f = Updater.download(ctx, rel) { p -> viewModelScope.launch(Dispatchers.Main) { updateProgress = p } }
                updateProgress = null
                Updater.install(ctx, f)
            } catch (e: Exception) {
                updateProgress = null
                updateError = "Download failed. Check internet and try again."
            }
        }
    }

    /** Tests the Gemini voice directly and reports the result for Settings. */
    var geminiStatus by mutableStateOf<String?>(null)
        private set

    fun testGemini() {
        val p = Prefs(ctx)
        geminiStatus = "Testing…"
        viewModelScope.launch {
            val lang = p.language
            val pcm = com.autopay.alerts.voice.GeminiTts.synth(ctx, p.geminiKey, p.geminiModel, p.geminiVoice, lang, Phrases.test(lang))
            if (pcm != null) {
                geminiStatus = "✅ Gemini voice is working"
                com.autopay.alerts.voice.GeminiTts.play(pcm)
            } else {
                geminiStatus = "❌ " + (com.autopay.alerts.voice.GeminiTts.lastError ?: "Could not create voice")
            }
        }
    }

    fun dismissFraud(id: Long) {
        Prefs(ctx).dismissFraud(id)
        state.result?.let { r -> state = state.copy(result = r.copy(fraud = r.fraud.filterNot { it.id == id })) }
    }
}
