package io.github.benoit_prentout.nadremote

import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Connection event log, kept on the device so a drop can be diagnosed later. Newest line last.
 * The file and [kept] belong to one background thread; [lines], shown on screen, only changes on the screen's thread.
 */
object ConnLog {
    val lines = mutableStateListOf<String>()
    private const val MAX_LINES = 300
    private val kept = ArrayDeque<String>()
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "conn-log").apply { isDaemon = true } }
    private var file: File? = null
    private var onUi: (() -> Unit) -> Unit = {}
    private var network: () -> String = { "" }

    /** Reads the log kept in [file]. [onUi] runs a task on the screen's thread; [network] describes the network, at the end of each line. */
    fun init(file: File, onUi: (() -> Unit) -> Unit, network: () -> String) = io.execute {
        if (this.file != null) return@execute
        this.file = file; this.onUi = onUi; this.network = network
        runCatching { kept.addAll(file.readLines().takeLast(MAX_LINES)) }
        publish()
    }

    fun add(msg: String) {
        val at = Date()
        io.execute {
            kept.add(listOf(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(at), msg, network()).filter { it.isNotEmpty() }.joinToString(" · "))
            while (kept.size > MAX_LINES) kept.removeFirst()
            runCatching { file?.writeText(kept.joinToString("\n") + "\n") }
            publish()
        }
    }

    fun clear() = io.execute { kept.clear(); runCatching { file?.delete() }; publish() }

    private fun publish() { val now = kept.toList(); onUi { lines.clear(); lines.addAll(now) } }
}
