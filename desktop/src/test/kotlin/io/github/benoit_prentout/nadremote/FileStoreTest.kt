package io.github.benoit_prentout.nadremote

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FileStoreTest {
    private val dir = createTempDirectory("store").toFile()
    private val file = File(dir, "sub/settings.properties")
    @AfterTest fun clean() { dir.deleteRecursively() }

    @Test fun valuesKeepTheirTypes() {
        val values = mapOf<String, Any?>("ip" to "été=1\n#x", "port" to 30001, "maxVol" to -20f, "volKeys" to false, "updateAt" to 1_767_000_000_000L)
        FileStore(file).put(*values.toList().toTypedArray<Pair<String, Any?>>())
        assertEquals(values, FileStore(file).all)
    }

    @Test fun nullErases() {
        FileStore(file).put("ip" to "x", "port" to 1)
        FileStore(file).put("ip" to null)
        assertEquals(mapOf<String, Any?>("port" to 1), FileStore(file).all)
    }

    @Test fun aDamagedFileIsIgnored() {
        file.parentFile.mkdirs()
        for (bytes in listOf(ByteArray(300) { (it * 37).toByte() }, "a=\\uZZZZ".toByteArray(), "port=i:abc\nmaxVol=f:NaN\nip=nothing\nlang=s:fr".toByteArray())) {
            file.writeBytes(bytes)
            val s = FileStore(file)
            assertFalse("port" in s.all || "maxVol" in s.all || "ip" in s.all)
            s.put("port" to 7); assertEquals(7, FileStore(file).all["port"])
        }
    }

    @Test fun aFolderThatCannotBeWrittenDoesNotCrash() {
        File(dir, "sub").writeText("a file, not a folder")
        val s = FileStore(file); s.put("port" to 7); assertEquals(7, s.all["port"])
    }

    @Test fun folders() {
        val home = File("/home/u")
        assertEquals(File("/roaming/Remote for NAD C 338"), settingsFolder("Windows 11", mapOf("APPDATA" to "/roaming"), home))
        assertEquals(File("/home/u/Library/Application Support/Remote for NAD C 338"), settingsFolder("Mac OS X", emptyMap(), home))
        assertEquals(File("/home/u/.config/remote-for-nad-c338"), settingsFolder("Linux", emptyMap(), home))
        assertEquals(File("/cfg/remote-for-nad-c338"), settingsFolder("Linux", mapOf("XDG_CONFIG_HOME" to "/cfg"), home))
    }
}
