package com.autopay.alerts

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** In-app updates from the GitHub Releases of this app (same signing key, so it installs over the old one). */
object Updater {
    private const val API = "https://api.github.com/repos/praveenkumarakumalla/autopay-alerts/releases/latest"

    data class Release(val tag: String, val build: Long, val apkUrl: String, val notes: String, val size: Long)

    fun currentBuild(ctx: Context): Long = try {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    } catch (e: Exception) { 0L }

    /** Returns the latest release if it is newer than the installed app, else null. */
    suspend fun check(ctx: Context): Release? = withContext(Dispatchers.IO) {
        try {
            val c = (URL(API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val json = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            val o = JSONObject(json)
            val tag = o.getString("tag_name")
            val build = tag.substringAfterLast('.').toLongOrNull() ?: return@withContext null
            val assets = o.getJSONArray("assets")
            var url: String? = null; var size = 0L
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) { url = a.getString("browser_download_url"); size = a.optLong("size") }
            }
            ctx.getSharedPreferences("autopay_update", Context.MODE_PRIVATE).edit().putLong("last_check", System.currentTimeMillis()).apply()
            if (url == null || build <= currentBuild(ctx)) null
            else Release(tag, build, url, o.optString("body").take(600), size)
        } catch (e: Exception) { null }
    }

    /** Background check (twice a day with reminders): notifies once per new version. */
    suspend fun checkAndNotify(ctx: Context) {
        val sp = ctx.getSharedPreferences("autopay_update", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - sp.getLong("last_check", 0) < 6 * 3_600_000L) return
        val rel = check(ctx) ?: return
        if (sp.getString("notified_tag", "") == rel.tag) return
        sp.edit().putString("notified_tag", rel.tag).apply()
        Notifier.show(
            ctx, Notifier.CH_REMINDER, 9900, "Update available · ${rel.tag}",
            "A new version of AutoPay Alerts is ready. Tap to open the app and install it.",
        )
    }

    /** Downloads the APK; onProgress gets 0..1. */
    suspend fun download(ctx: Context, rel: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "AutoPayAlerts-${rel.tag}.apk")
        val c = (URL(rel.apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true; connectTimeout = 10000; readTimeout = 30000
        }
        val total = c.contentLengthLong.takeIf { it > 0 } ?: rel.size
        c.inputStream.use { input ->
            f.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        c.disconnect()
        f
    }

    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** Asks once for "Install unknown apps" permission for AutoPay Alerts. */
    fun openInstallPermission(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun install(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", apk)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }
}
