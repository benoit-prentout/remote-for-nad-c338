package io.github.benoit_prentout.nadremote

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties

/** Settings in a small text file, each value with its type: "maxVol=f:-20.0". Whatever cannot be read is ignored. */
class FileStore(private val file: File) : Store {
    override val all = mutableMapOf<String, Any?>()

    init {
        val p = Properties()
        runCatching { file.reader().use(p::load) }.onFailure { p.clear() }
        for ((k, v) in p) read("$v")?.let { all["$k"] = it }
    }

    private fun read(v: String): Any? {
        if (v.length < 2 || v[1] != ':') return null
        val x = v.substring(2)
        return when (v[0]) { 's' -> x; 'i' -> x.toIntOrNull(); 'l' -> x.toLongOrNull(); 'f' -> x.toFloatOrNull()?.takeIf { it.isFinite() }; 'b' -> x.toBooleanStrictOrNull(); else -> null }
    }

    private fun written(v: Any): String = when (v) { is String -> "s:$v"; is Int -> "i:$v"; is Long -> "l:$v"; is Float -> "f:$v"; is Boolean -> "b:$v"; else -> error("cannot save $v") }

    override fun put(vararg values: Pair<String, Any?>) {
        for ((k, v) in values) if (v == null) all.remove(k) else all[k] = v
        val p = Properties(); for ((k, v) in all) p[k] = written(v!!)
        runCatching { // into a second file first: a crash never leaves half a file
            file.parentFile.mkdirs()
            val next = File(file.path + ".new")
            next.writer().use { p.store(it, null) }
            Files.move(next.toPath(), file.toPath(), REPLACE_EXISTING)
        }
    }
}

/** Where this kind of computer keeps the settings of an app. */
fun settingsFolder(os: String, env: Map<String, String>, home: File): File = when {
    os.startsWith("Windows") -> File(env["APPDATA"]?.let(::File) ?: File(home, "AppData/Roaming"), "Remote for NAD C 338")
    os.startsWith("Mac") -> File(home, "Library/Application Support/Remote for NAD C 338")
    else -> File(env["XDG_CONFIG_HOME"]?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".config"), "remote-for-nad-c338")
}
