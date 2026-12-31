package io.github.benoit_prentout.nadremote

import java.net.InetAddress
import kotlin.concurrent.thread

/** The saved settings. Values are String, Int, Long, Float or Boolean. */
interface Store {
    val all: Map<String, Any?>
    /** Saves everything at once; null erases. */
    fun put(vararg values: Pair<String, Any?>)
}

/** What a [Session] needs from the system it runs on. */
interface Host {
    val store: Store
    /** Milliseconds, only ever going up. */
    fun now(): Long
    /** Runs [task] on the screen's thread. Can be called from any thread. */
    fun post(delayMs: Long, task: Runnable)
    fun cancel(task: Runnable)
    /** The device's own addresses on its real networks. Called from a background thread. */
    fun homeAddresses(): List<InetAddress>
    fun open(url: String)
    fun copy(text: String)
    /** Android only: volume buttons kept active in the background, and the permission this needs. */
    fun background(on: Boolean) {}
    fun allowBackground() {}
    fun languageChanged() {}
}

/**
 * Everything behind the screens: finds the amp, stays connected to it, keeps the settings, checks for updates.
 * Used from the screen's thread only. The same on Android and on a computer.
 */
class Session(val amp: Amp, private val host: Host, version: String, private val fetch: (String) -> String = ::httpGet) {
    private val store = host.store
    private inline fun <reified T> saved(key: String): T? = store.all[key] as? T

    private var client: NadClient? = null
    private val volume = VolumeControl(now = host::now)
    private val markDown = Runnable { amp.connected = false }
    private val showVolume = Runnable { amp.shownVolume = volume.shown(); amp.atLimit = volume.atLimit() }

    init { amp.version = version }

    fun start() {
        amp.finish = startFinish(store.all); store.put("finish" to amp.finish.name) // before anything else is saved
        amp.maxVolume = saved("maxVol") ?: MAX_DB; volume.limit = amp.maxVolume
        amp.volKeys = saved("volKeys") ?: true
        amp.bgKeys = saved("bgKeys") ?: false
        amp.updateCheck = saved("updateCheck") ?: true
        amp.update = knownUpdate()
        if (amp.updateCheck && updateCheckDue(System.currentTimeMillis(), saved("updateAt") ?: 0L)) checkUpdate(manual = false)
        amp.lang = saved("lang") ?: "system"
        amp.sources = SourceLayout.entries.firstOrNull { it.name == saved<String>("sources") } ?: SourceLayout.Display
        val ip = saved<String>("ip") ?: ""
        if (ip.isNotBlank()) connect(ip, saved("port") ?: 30001, rescanIfUnreachable = true) else find()
    }

    /** The screen appears or disappears. Searches only run while it is there. */
    fun visible(on: Boolean) {
        visible = on
        if (on) { client?.reconnectNow(); resumeSearch() } else host.cancel(rescan)
    }

    fun close() {
        visible = false; clientNo++; client?.stop(); client = null
        listOf(rescan, markDown, showVolume).forEach(host::cancel)
    }

    // Volume and mute

    /** [change] decides what to send; the screen then shows it, and returns to the amp's value if it is not confirmed. */
    private fun changeVolume(change: VolumeControl.() -> Float?) {
        if (!amp.connected) return
        volume.change()?.let { client?.set("Volume", formatDb(it)) }
        showVolume.run()
        host.cancel(showVolume); host.post(CONFIRM_MS + 20, showVolume)
    }

    fun stepVolume(delta: Float) = changeVolume { stepBy(delta) }

    fun toggleMute() { if (amp.connected && amp.on) client?.set("Mute", if (amp.flag("Mute")) "Off" else "On") }

    private fun onAmpState(k: String, v: String) {
        amp.s[k] = v
        if (k == "Power") volume.powerOn = v == "On"
        if (k == "Volume") volume.onAmpVolume(v.toFloatOrNull())
        showVolume.run()
    }

    // Updates

    /** Asks GitHub for the latest release (HTTPS, nothing sent but the request itself). A manual check ignores the dismissal. */
    private fun checkUpdate(manual: Boolean) {
        store.put("updateAt" to System.currentTimeMillis()) // before the request: a failure also waits a day
        if (manual) { amp.updateMsg = R.string.update_checking; amp.updateMsgArg = "" }
        thread(isDaemon = true) {
            val rel = runCatching { parseRelease(fetch(RELEASES_API)) }.getOrNull()
            host.post(0) { onRelease(rel, manual) }
        }
    }

    internal fun onRelease(rel: Release?, manual: Boolean) {
        val newer = rel != null && isNewer(amp.version, rel.tag)
        if (newer && (manual || saved<String>("dismissed") != rel.tag)) { amp.update = rel; store.put("found" to rel.tag) }
        if (manual) { amp.updateMsg = when { rel == null -> R.string.update_failed; newer -> R.string.update_available_fmt; else -> R.string.up_to_date }; amp.updateMsgArg = rel?.tag ?: "" }
    }

    /** The version found by an earlier check: the next check may be a day away. */
    private fun knownUpdate(): Release? = saved<String>("found")
        ?.takeIf { amp.updateCheck && isNewer(amp.version, it) && it != saved<String>("dismissed") }?.let(::releaseOf)

    // Connection and search. Nothing found (amp still booting, in standby, Wi-Fi slow): keep looking every 15 s while the screen is there.

    private var visible = false
    private var wantAmp = false // a search was started, and no amp was chosen since
    private var clientNo = 0    // messages queued by an older client are ignored
    private val rescan = Runnable { resumeSearch() }
    private fun scheduleRescan() { host.cancel(rescan); host.post(15000, rescan) }
    private fun resumeSearch() { if (wantAmp && amp.found.isEmpty() && shouldSearch(visible, amp.s.isNotEmpty(), amp.scanning)) find() }

    private var everConnected = false
    private var down = false
    private var rescanWhenUnreachable = false

    private fun connect(h: String, port: Int, rescanIfUnreachable: Boolean = false) {
        amp.host = if (port == 30001) h else "$h:$port"; amp.found = emptyMap(); amp.message = null
        store.put("ip" to h, "port" to port)
        if (amp.bgKeys) host.background(true)
        client?.stop()
        host.cancel(markDown)
        amp.connected = false; wantAmp = false
        val no = ++clientNo
        fun onUi(f: () -> Unit) = host.post(0) { if (no == clientNo) f() }
        everConnected = false; down = false; rescanWhenUnreachable = rescanIfUnreachable
        client = NadClient(h, port, onState = { k, v -> onUi { onAmpState(k, v) } }, onEvent = ConnLog::add, onConnected = { ok -> onUi { onLink(ok) } }).also { it.start() }
    }

    /** The computer slept: the old link may be dead without looking so. Replaces it at once. */
    fun wokeUp() { val ip = saved<String>("ip"); if (client != null && !ip.isNullOrBlank()) connect(ip, saved("port") ?: 30001, rescanIfUnreachable = amp.s.isEmpty()) }

    /** The client connected, or failed to, or lost the connection. */
    internal fun onLink(ok: Boolean) {
        if (ok) { everConnected = true; down = false; host.cancel(markDown); amp.connected = true; return }
        volume.connectionLost()
        if (!down) host.post(2500, markDown) // brief drops stay invisible; failed retries do not start the wait again
        down = true
        if (!everConnected && rescanWhenUnreachable && !amp.scanning && !wantAmp) { // the saved client keeps retrying meanwhile
            if (visible) find(R.string.unreachable) else wantAmp = true // visible() will search
        }
    }

    /** Scans the local network. One amp: connect at once. Several: let the user pick. */
    private fun find(intro: Int = R.string.searching) {
        if (amp.scanning) return
        wantAmp = true
        amp.scanning = true; amp.message = intro; amp.found = emptyMap()
        thread(isDaemon = true) {
            val hits = runCatching { scan(subnetHosts(host.homeAddresses())) }.getOrDefault(emptyMap())
            host.post(0) {
                amp.scanning = false
                when (val o = scanOutcome(hits, visible && wantAmp, amp.s.isNotEmpty())) {
                    ScanOutcome.Ignore -> {}
                    ScanOutcome.NoAmp -> { amp.message = R.string.none_found; scheduleRescan() }
                    is ScanOutcome.Connect -> connect(o.host, 30001)
                    is ScanOutcome.Choose -> { amp.message = null; amp.found = o.hits }
                }
            }
        }
    }

    private fun forget() {
        client?.stop(); client = null; clientNo++; wantAmp = false; host.cancel(markDown); host.background(false)
        amp.connected = false; amp.s.clear(); volume.reset(); showVolume.run(); amp.host = ""; amp.found = emptyMap(); amp.message = null
        store.put("ip" to null, "port" to null)
    }

    // Settings

    private fun setBackground(on: Boolean) {
        amp.bgKeys = on; store.put("bgKeys" to on)
        if (on) host.allowBackground()
        if (!on || !saved<String>("ip").isNullOrBlank()) host.background(on)
    }

    val actions = Actions(
        stepVolume = ::stepVolume, moveVolume = { db -> changeVolume { moveTo(db) } },
        setFinish = { amp.finish = it; store.put("finish" to it.name) },
        setSources = { amp.sources = it; store.put("sources" to it.name) },
        send = { k, v -> client?.set(k, v) }, raw = { client?.sendRaw(it) }, find = ::find, connect = { h, p -> connect(h, p) }, forget = ::forget,
        setLang = { amp.lang = it; store.put("lang" to it); if (amp.bgKeys && amp.host.isNotEmpty()) host.background(true); host.languageChanged() },
        setMaxVolume = { amp.maxVolume = it; volume.limit = it; showVolume.run(); store.put("maxVol" to it) },
        setVolKeys = { amp.volKeys = it; store.put("volKeys" to it); if (!it) setBackground(false) },
        setBgKeys = ::setBackground,
        setUpdateCheck = { amp.updateCheck = it; store.put("updateCheck" to it); if (!it) amp.update = null },
        checkNow = { checkUpdate(manual = true) },
        dismissUpdate = { amp.update?.let { store.put("dismissed" to it.tag) }; amp.update = null },
        open = { url -> if (url == REPO_URL || url.startsWith("$REPO_URL/")) host.open(url) },
        copy = host::copy,
    )
}

private fun httpGet(url: String): String {
    val c = java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection
    c.connectTimeout = 8000; c.readTimeout = 8000; c.setRequestProperty("Accept", "application/vnd.github+json")
    return c.inputStream.bufferedReader().use { it.readText() }
}
