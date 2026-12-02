package com.autopay.alerts

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.autopay.alerts.data.MoneyPrefs
import com.autopay.alerts.ui.AppRoot
import com.autopay.alerts.ui.AutoPayTheme
import com.autopay.alerts.ui.LockScreen
import com.autopay.alerts.ui.Privacy

class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels()
    private var locked by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mp = MoneyPrefs(this)
        Privacy.hidden = mp.hideAmounts
        locked = mp.appLock && AppLock.available(this)
        setContent {
            AutoPayTheme {
                if (locked) LockScreen(onUnlock = { unlock() }) else AppRoot(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val mp = MoneyPrefs(this)
        if (mp.appLock && AppLock.available(this) && stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 30_000) {
            locked = true
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    fun unlock() {
        AppLock.prompt(this, "Unlock AutoPay Alerts") { ok -> if (ok) locked = false }
    }
}

object AppLock {
    private const val AUTH = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun available(ctx: Context): Boolean =
        BiometricManager.from(ctx).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(activity: FragmentActivity, title: String, onResult: (Boolean) -> Unit) {
        val prompt = BiometricPrompt(
            activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Use fingerprint, face or screen lock")
            .setAllowedAuthenticators(AUTH)
            .build()
        try { prompt.authenticate(info) } catch (e: Exception) { onResult(false) }
    }
}

object BuildConfigInfo {
    fun versionName(ctx: Context): String = try {
        "v" + (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0")
    } catch (e: Exception) {
        "v1.0"
    }
}
