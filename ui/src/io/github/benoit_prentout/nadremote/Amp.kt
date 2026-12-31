package io.github.benoit_prentout.nadremote

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

// ponytail: all state lives in this one holder; split into a ViewModel only if screens multiply.
class Amp {
    val s = mutableStateMapOf<String, String>()
    var connected by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var message by mutableStateOf<Int?>(null)
    var found by mutableStateOf<Map<String, String>>(emptyMap())
    var maxVolume by mutableStateOf(12f)
    var phoneKeys = true                                   // false on a computer: it has no volume buttons to settle
    var volKeys by mutableStateOf(true)
    var bgKeys by mutableStateOf(false)
    var updateCheck by mutableStateOf(true)
    var update by mutableStateOf<Release?>(null)          // newer release found, not dismissed
    var updateMsg by mutableStateOf<Int?>(null)           // result of the last manual check
    var updateMsgArg by mutableStateOf("")
    var version = ""
    var host by mutableStateOf("")
    var lang by mutableStateOf("system")
    var finish by mutableStateOf(FinishChoice.Graphite)
    var sources by mutableStateOf(SourceLayout.Display)
    val on get() = s["Power"] == "On"
    var shownVolume by mutableStateOf<Float?>(null)       // requested value until confirmed, then the amp's own
    var atLimit by mutableStateOf(false)
    var menuOpen by mutableStateOf(false)
    /** Searching the network, or waiting for the first answer of the saved amp. */
    val looking get() = scanning || (host.isNotEmpty() && message == null)
    fun flag(k: String) = s[k] == "On"
}

class Actions(
    val stepVolume: (Float) -> Unit, val moveVolume: (Float) -> Unit, val setFinish: (FinishChoice) -> Unit, val setSources: (SourceLayout) -> Unit,
    val send: (String, String) -> Unit, val raw: (String) -> Unit, val find: () -> Unit, val connect: (String, Int) -> Unit,
    val forget: () -> Unit, val setLang: (String) -> Unit, val setMaxVolume: (Float) -> Unit, val setVolKeys: (Boolean) -> Unit, val setBgKeys: (Boolean) -> Unit, val setUpdateCheck: (Boolean) -> Unit, val checkNow: () -> Unit, val dismissUpdate: () -> Unit, val open: (String) -> Unit, val copy: (String) -> Unit,
)

/** The one screen: the menu when it is open, else the front panel, with or without an amp. */
@Composable
fun App(amp: Amp, a: Actions) {
    var menu by rememberSaveable { mutableStateOf(false) } // survives the restart that follows a change of language
    SideEffect { amp.menuOpen = menu }
    when {
        menu -> MenuScreen(amp, a) { menu = false }
        ampStatus(amp.s, amp.connected) == AmpStatus.None -> ConnectScreen(amp, a) { menu = true }
        else -> RemoteScreen(amp, a) { menu = true }
    }
}
