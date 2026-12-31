package io.github.benoit_prentout.nadremote

import android.content.Context
import android.graphics.Bitmap
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File

// What the shared screens (ui/src) need from Android. The desktop module has its own version of these functions.

@Composable fun stringResource(id: Int, vararg args: Any): String = androidx.compose.ui.res.stringResource(id, *args)

@Composable fun BackHandler(onBack: () -> Unit) = androidx.activity.compose.BackHandler(onBack = onBack)

/** False when the user turned animations off in the phone's settings. */
@Composable
fun animationsOn(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

fun imageOf(argb: IntArray, side: Int): ImageBitmap = Bitmap.createBitmap(argb, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()

/** Called by the activity and by the background service, whichever comes first. */
fun startConnLog(ctx: Context) {
    val app = ctx.applicationContext; val main = Handler(Looper.getMainLooper())
    ConnLog.init(File(app.filesDir, "connection.log"), onUi = { main.post(it) }, network = { wifi(app) })
}

@Suppress("DEPRECATION")
private fun wifi(app: Context): String = runCatching {
    val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
    val i = wm.connectionInfo
    if (!wm.isWifiEnabled) "Wi-Fi off" else if (i.rssi <= -127) "Wi-Fi ?" else "Wi-Fi ${i.rssi} dBm ${i.linkSpeed} Mbps"
}.getOrDefault("Wi-Fi ?")
