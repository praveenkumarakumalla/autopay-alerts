package com.autopay.alerts.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shows the REAL app logo by reading the icon of the matching app installed on this phone
 * (e.g. Netflix, Zomato, PhonePe, SBI YONO). Nothing is bundled: if the app is not installed,
 * the coloured bubble logo is shown instead. Package names must also be listed in <queries>
 * in AndroidManifest.xml (Android 11+ package visibility).
 */
object AppIcons {

    /** Keyed by merchant display name, bank code or UPI app name. */
    val packages: Map<String, List<String>> = mapOf(
        // OTT / subscriptions
        "Netflix" to listOf("com.netflix.mediaclient"),
        "Spotify" to listOf("com.spotify.music"),
        "YouTube Premium" to listOf("com.google.android.youtube"),
        "Amazon Prime" to listOf("com.amazon.avod.thirdpartyclient", "in.amazon.mShop.android.shopping"),
        "JioHotstar" to listOf("in.startv.hotstar"),
        "SonyLIV" to listOf("com.sonyliv"),
        "ZEE5" to listOf("com.graymatrix.did"),
        "Google Play" to listOf("com.android.vending"),
        "BookMyShow" to listOf("com.bt.bms"),
        // UPI / wallets
        "PhonePe" to listOf("com.phonepe.app"),
        "Google Pay" to listOf("com.google.android.apps.nbu.paisa.user"),
        "Paytm" to listOf("net.one97.paytm"),
        "MobiKwik" to listOf("com.mobikwik_new"),
        "BHIM" to listOf("in.org.npci.upiapp"),
        "CRED" to listOf("com.dreamplug.androidapp"),
        "Amazon Pay" to listOf("in.amazon.mShop.android.shopping"),
        // shopping / food / travel
        "Amazon" to listOf("in.amazon.mShop.android.shopping"),
        "Flipkart" to listOf("com.flipkart.android"),
        "Myntra" to listOf("com.myntra.android"),
        "Meesho" to listOf("com.meesho.supply"),
        "AJIO" to listOf("com.ril.ajio"),
        "Nykaa" to listOf("com.fsn.nykaa"),
        "Zomato" to listOf("com.application.zomato"),
        "Swiggy" to listOf("in.swiggy.android"),
        "Domino's" to listOf("com.Dominos"),
        "Blinkit" to listOf("com.grofers.customerapp"),
        "Zepto" to listOf("com.zeptoconsumerapp"),
        "BigBasket" to listOf("com.bigbasket.mobileapp"),
        "Uber" to listOf("com.ubercab"),
        "Ola" to listOf("com.olacabs.customer"),
        "Rapido" to listOf("com.rapido.passenger"),
        "IRCTC" to listOf("cris.org.in.prs.ima"),
        "MakeMyTrip" to listOf("com.makemytrip"),
        "redBus" to listOf("in.redbus.android"),
        "IndiGo" to listOf("in.goindigo.android"),
        // telecom / finance
        "Airtel" to listOf("com.myairtelapp"),
        "Jio" to listOf("com.jio.myjio"),
        "Vi (Vodafone Idea)" to listOf("com.mventus.selfcare.activity"),
        "Groww" to listOf("com.nextbillion.groww"),
        "Zerodha" to listOf("com.zerodha.kite3"),
        "Bajaj Finance" to listOf("org.altruist.BajajExperia"),
        // banks (by bank code)
        "HDFC" to listOf("com.snapwork.hdfc"),
        "SBI" to listOf("com.sbi.lotusintouch", "com.sbi.SBIFreedomPlus"),
        "ICICI" to listOf("com.csam.icici.bank.imobile"),
        "AXIS" to listOf("com.axis.mobile"),
        "KOTAK" to listOf("com.msf.kbank.mobile"),
        "BOB" to listOf("com.bankofbaroda.mconnect"),
        "FEDERAL" to listOf("com.fedmobile"),
        "CANARA" to listOf("com.canarabank.mobility"),
        "IDFC" to listOf("com.idfcfirstbank.optimus"),
        "YES" to listOf("com.YesBank"),
        "PAYTMPB" to listOf("net.one97.paytm"),
        "AIRTELPB" to listOf("com.myairtelapp"),
        "AMAZONPAY" to listOf("in.amazon.mShop.android.shopping"),
        "PAYTM" to listOf("net.one97.paytm"),
        "JUPITER" to listOf("money.jupiter"),
    )

    private val cache = LruCache<String, ImageBitmap>(120)
    private val missing = HashSet<String>()

    fun cached(key: String?): ImageBitmap? = key?.let { cache.get(it) }

    fun hasMapping(key: String?) = key != null && packages.containsKey(key)

    fun loadBitmap(ctx: Context, key: String, px: Int = 144): Bitmap? {
        val pkgs = packages[key] ?: return null
        val pm = ctx.packageManager
        for (p in pkgs) {
            try {
                return pm.getApplicationIcon(p).toBitmap(px, px, Bitmap.Config.ARGB_8888)
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun load(ctx: Context, key: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        synchronized(missing) { if (key in missing) return null }
        val bmp = loadBitmap(ctx, key)?.asImageBitmap()
        if (bmp != null) cache.put(key, bmp) else synchronized(missing) { missing += key }
        return bmp
    }
}

/** Loads the real installed-app icon off the main thread; null while loading or if not installed. */
@Composable
fun rememberAppIcon(key: String?): ImageBitmap? {
    if (key == null || !AppIcons.hasMapping(key)) return null
    val ctx = LocalContext.current
    val icon by produceState(AppIcons.cached(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) { AppIcons.load(ctx.applicationContext, key) }
    }
    return icon
}
