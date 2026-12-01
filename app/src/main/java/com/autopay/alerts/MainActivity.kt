package com.autopay.alerts

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.autopay.alerts.ui.AppRoot
import com.autopay.alerts.ui.AutoPayTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoPayTheme { AppRoot(vm) }
        }
    }
}

object BuildConfigInfo {
    fun versionName(ctx: Context): String = try {
        "v" + (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0")
    } catch (e: Exception) {
        "v1.0"
    }
}
