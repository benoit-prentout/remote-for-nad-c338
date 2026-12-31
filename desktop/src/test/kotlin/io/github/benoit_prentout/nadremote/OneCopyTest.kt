package io.github.benoit_prentout.nadremote

import java.io.File
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OneCopyTest {
    private val dir = createTempDirectory("copy").toFile()
    private val shown = Semaphore(0)
    @AfterTest fun clean() { dir.deleteRecursively() }

    @Test fun aSecondCopyShowsTheFirstInstead() {
        val first = OneCopy(File(dir, "app")); assertTrue(first.start { shown.release() })
        repeat(2) {
            assertFalse(OneCopy(File(dir, "app")).start { error("must not run") })
            assertTrue(shown.tryAcquire(3, TimeUnit.SECONDS), "the first copy was not told")
        }
        first.close()
        val next = OneCopy(File(dir, "app")); assertTrue(next.start {}); next.close()
    }

    @Test fun startsEvenWhenTheFolderCannotBeUsed() {
        File(dir, "app").writeText("a file, not a folder")
        val c = OneCopy(File(dir, "app")); assertTrue(c.start {}); c.close()
    }

    @Test fun wakingUpIsNoticedOnce() {
        val s = SleepWatch(maxGapMs = 10_000)
        assertEquals(listOf(false, false, true, false, false), listOf(1000L, 3000L, 60_000L, 62_000L, 50_000L).map(s::slept)) // the last: the clock was set back
    }
}
