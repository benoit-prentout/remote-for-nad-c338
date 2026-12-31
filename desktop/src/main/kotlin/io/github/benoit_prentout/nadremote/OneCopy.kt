package io.github.benoit_prentout.nadremote

import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import kotlin.concurrent.thread

/**
 * One copy of the app at a time: two would overwrite each other's settings, the volume limit included.
 * Starting it again shows the window already open, told through a socket that only this computer can reach.
 */
class OneCopy(private val folder: File) : AutoCloseable {
    private var file: RandomAccessFile? = null
    private var lock: FileLock? = null
    private var server: ServerSocket? = null
    private val port = File(folder, "running.port")

    /** False when another copy is running: it has been asked to [show] itself, and this one should end. */
    fun start(show: () -> Unit): Boolean {
        runCatching {
            folder.mkdirs()
            val f = RandomAccessFile(File(folder, "running.lock"), "rw"); file = f
            lock = try { f.channel.tryLock() } catch (_: OverlappingFileLockException) { null } // taken by another copy
            if (lock == null) { f.close(); tellTheOther(); return false }
            val s = ServerSocket(0, 5, InetAddress.getLoopbackAddress()); server = s
            port.writeText("${s.localPort}")
            thread(isDaemon = true, name = "one-copy") { runCatching { while (true) { s.accept().close(); show() } } }
        }
        return true // a folder that cannot be used must not prevent the app from working
    }

    private fun tellTheOther() { runCatching { Socket(InetAddress.getLoopbackAddress(), port.readText().trim().toInt()).close() } }

    override fun close() { runCatching { server?.close() }; runCatching { lock?.release() }; runCatching { file?.close() } }
}

/** Tells that the computer slept: asked regularly, it sees the clock jump. */
class SleepWatch(private val maxGapMs: Long) {
    private var last: Long? = null
    fun slept(clock: Long): Boolean { val before = last; last = clock; return before != null && clock - before > maxGapMs }
}
