package io.github.benoit_prentout.nadremote

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.graphics.drawable.ColorDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import java.net.InetAddress

/** The settings, in the file every version has used. */
class PrefStore(private val prefs: SharedPreferences) : Store {
    override val all: Map<String, Any?> get() = prefs.all
    override fun put(vararg values: Pair<String, Any?>) {
        val e = prefs.edit()
        for ((k, v) in values) when (v) {
            null -> e.remove(k)
            is String -> e.putString(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
            is Float -> e.putFloat(k, v)
            is Boolean -> e.putBoolean(k, v)
            else -> error("cannot save $k")
        }
        e.apply()
    }
}

/** The one screen, and what [Session] needs from Android. */
class MainActivity : ComponentActivity(), Host {
    internal val amp = Amp()
    internal lateinit var session: Session
    private lateinit var prefs: SharedPreferences
    private val ui = Handler(Looper.getMainLooper())

    override val store by lazy { PrefStore(prefs) }
    override fun now() = SystemClock.elapsedRealtime()
    override fun post(delayMs: Long, task: Runnable) { ui.postDelayed(task, delayMs) }
    override fun cancel(task: Runnable) = ui.removeCallbacks(task)
    override fun open(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    override fun copy(text: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("log", text))
    override fun languageChanged() = recreate()
    override fun background(on: Boolean) = if (on) VolumeKeyService.start(this) else VolumeKeyService.stop(this)

    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    override fun allowBackground() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** The phone's own addresses on Wi-Fi and Ethernet only: never scan the mobile network or a VPN. */
    @Suppress("DEPRECATION") // allNetworks: a one-off look is all we need, not a callback
    override fun homeAddresses(): List<InetAddress> {
        val cm = getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.filter { n ->
            val c = cm.getNetworkCapabilities(n) ?: return@filter false
            (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) && !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }.flatMap { n -> cm.getLinkProperties(n)?.linkAddresses.orEmpty().map { it.address } }
    }

    /** The notification of the background service has its own Stop button. */
    private val onPref = SharedPreferences.OnSharedPreferenceChangeListener { p, k -> if (k == "bgKeys") amp.bgKeys = p.getBoolean(k, false) }

    // Phone volume buttons drive the amp while the app is open. In standby or without an amp they keep adjusting the phone.
    private fun isAmpKey(code: Int) = amp.volKeys && amp.connected && amp.on && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isAmpKey(keyCode)) return super.onKeyDown(keyCode, event)
        session.stepVolume(if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) 1f else -1f)
        return true
    }
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = isAmpKey(keyCode) || super.onKeyUp(keyCode, event)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withAppLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("p", MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(onPref)
        startConnLog(this)
        session = Session(amp, this, runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "")
        session.start()
        setContent {
            val dark = finishOf(amp.finish, isSystemInDarkTheme()).dark
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
                onDispose {}
            }
            val background = finishOf(amp.finish, isSystemInDarkTheme()).panelBottom
            LaunchedEffect(background) { window.setBackgroundDrawable(ColorDrawable(background.toArgb())) } // seen while the window resizes
            FacadeTheme(amp.finish) { App(amp, session.actions) }
        }
    }

    override fun onStart() { super.onStart(); session.visible(true) }
    override fun onStop() { session.visible(false); super.onStop() }
    override fun onDestroy() { prefs.unregisterOnSharedPreferenceChangeListener(onPref); session.close(); ui.removeCallbacksAndMessages(null); super.onDestroy() }
}
