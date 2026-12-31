package io.github.benoit_prentout.nadremote

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Settings in memory, time moved by hand; tasks run on the test's own thread, as on a screen's. */
class FakeHost(vararg saved: Pair<String, Any>) : Host {
    val saved = mutableMapOf<String, Any?>(*saved, "updateCheck" to false)
    val calls = CopyOnWriteArrayList<String>()
    private val tasks = mutableListOf<Pair<Long, Runnable>>()
    @Volatile private var time = 0L
    override val store = object : Store {
        override val all get() = this@FakeHost.saved
        override fun put(vararg values: Pair<String, Any?>) = values.forEach { (k, v) -> if (v == null) this@FakeHost.saved.remove(k) else this@FakeHost.saved[k] = v }
    }
    override fun now() = time
    override fun post(delayMs: Long, task: Runnable) { synchronized(tasks) { tasks += time + delayMs to task } }
    override fun cancel(task: Runnable) { synchronized(tasks) { tasks.removeAll { it.second === task } } }
    override fun homeAddresses() = emptyList<InetAddress>()
    override fun open(url: String) { calls += "open $url" }
    override fun copy(text: String) { calls += "copy $text" }
    fun run() { while (true) (synchronized(tasks) { tasks.firstOrNull { it.first <= time }?.also { tasks.remove(it) } } ?: return).second.run() }
    fun pass(ms: Long) { time += ms; run() }
    fun until(what: String, ok: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (!ok()) { run(); check(System.nanoTime() < end) { "never happened: $what" }; Thread.sleep(5) }
    }
}

/** Answers "Main?" with [state] and echoes each setting, like the amp. */
class FakeAmp(vararg state: Pair<String, String>) : AutoCloseable {
    private val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
    val port get() = server.localPort
    val got = LinkedBlockingQueue<String>()
    @Volatile var connections = 0
    @Volatile private var out: java.io.OutputStream? = null
    private val state = state.toMap()
    init {
        thread(isDaemon = true) {
            runCatching { while (true) server.accept().let { s -> connections++; thread(isDaemon = true) { runCatching {
                out = s.getOutputStream()
                s.getInputStream().bufferedReader().forEachLine { l ->
                    if (l == "Main?") this.state.forEach { (k, v) -> say("$k=$v") } else if (l == "Main.Power?") say("Power=${this.state["Power"]}") else { got += l; say(l.removePrefix("Main.")) }
                }
            } } } }
        }
    }
    fun say(line: String) { out!!.write("Main.$line\r\n".toByteArray()); out!!.flush() }
    fun next(): String? = got.poll(3, TimeUnit.SECONDS)
    fun nothingMore() = assertEquals(null, got.poll(150, TimeUnit.MILLISECONDS))
    override fun close() = server.close()
}

@RunWith(RobolectricTestRunner::class)
class SessionTest {
    private var amp: FakeAmp? = null
    private var session: Session? = null
    @After fun stop() { session?.close(); amp?.close() }

    private fun connected(vararg state: Pair<String, String>, saved: Array<Pair<String, Any>> = emptyArray()): Triple<Session, FakeHost, FakeAmp> {
        val a = FakeAmp(*state).also { amp = it }
        val h = FakeHost("ip" to "127.0.0.1", "port" to a.port, *saved)
        val s = Session(Amp(), h, "0.3.0").also { session = it }
        s.start(); s.visible(true)
        h.until("the amp's state") { s.amp.connected && state.all { (k, v) -> s.amp.s[k] == v } }
        return Triple(s, h, a)
    }

    @Test fun settingsOf021AreKept() {
        val (s, h, _) = connected("Power" to "On", "Volume" to "-30.0", saved = arrayOf("maxVol" to -20f, "finish" to "Black", "lang" to "fr", "sources" to "Buttons", "volKeys" to false))
        assertEquals(-20f, s.amp.maxVolume); assertEquals(FinishChoice.Black, s.amp.finish); assertEquals("fr", s.amp.lang)
        assertEquals(SourceLayout.Buttons, s.amp.sources); assertFalse(s.amp.volKeys)
        assertEquals("127.0.0.1", h.saved["ip"])
    }

    @Test fun volumeKeepsTheLimit() {
        val (s, _, a) = connected("Power" to "On", "Volume" to "-20.0", saved = arrayOf("maxVol" to -20f))
        s.stepVolume(1f); s.stepVolume(-1f)
        assertEquals("Main.Volume=-21.0", a.next()); a.nothingMore()
    }

    @Test fun muteFollowsTheAmp() {
        val (s, _, a) = connected("Power" to "On", "Mute" to "On")
        s.toggleMute(); assertEquals("Main.Mute=Off", a.next())
    }

    @Test fun nothingButPowerInStandby() {
        val (s, _, a) = connected("Power" to "Off", "Volume" to "-30.0", "Mute" to "Off")
        s.toggleMute(); s.stepVolume(-1f); a.nothingMore()
    }

    @Test fun onlyProjectPagesOpen() {
        val h = FakeHost(); val s = Session(Amp(), h, "0.3.0").also { session = it }
        s.actions.open("https://example.org"); s.actions.open("$REPO_URL.evil.example/x"); s.actions.open("$REPO_URL/issues"); s.actions.open(REPO_URL)
        assertEquals(listOf("open $REPO_URL/issues", "open $REPO_URL"), h.calls)
    }

    @Test fun closedSessionStaysSilent() {
        val (s, h, a) = connected("Power" to "On", "Volume" to "-30.0")
        s.close(); runCatching { a.say("Volume=-10.0") }; Thread.sleep(150); h.pass(5000)
        assertEquals("-30.0", s.amp.s["Volume"]); assertTrue(s.amp.connected)
    }

    /** A link that died while the computer slept still looks alive: it must not be trusted. */
    @Test fun wakingUpReconnectsAtOnce() {
        val (s, h, a) = connected("Power" to "On", "Volume" to "-30.0")
        s.wokeUp(); h.until("a second connection") { a.connections == 2 && s.amp.connected }
        h.until("volume control") { s.stepVolume(-1f); a.got.isNotEmpty() }
        assertEquals("Main.Volume=-31.0", a.next())
    }
    @Test fun wakingUpWithoutAnAmpDoesNothing() { val h = FakeHost(); Session(Amp(), h, "0.3.0").also { session = it }.wokeUp(); h.run() }

    @Test fun forgettingTheAmpErasesIt() {
        val (s, h, _) = connected("Power" to "On")
        s.actions.forget()
        assertFalse("ip" in h.saved || "port" in h.saved); assertTrue(s.amp.s.isEmpty()); assertEquals("", s.amp.host)
    }
}
