package io.github.benoit_prentout.nadremote

import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowTest {
    private val screen = Rectangle(0, 0, 1920, 1040)
    @Test fun firstTimeIsCentered() = assertEquals(Rectangle(750, 110, 420, 820), placeWindow(null, listOf(screen)))
    @Test fun aLowScreenShowsItAll() = assertEquals(Rectangle(473, 0, 420, 728), placeWindow(null, listOf(Rectangle(0, 0, 1366, 728))))
    @Test fun rememberedPlaceIsKept() { val r = Rectangle(2000, 50, 900, 600); assertEquals(r, placeWindow(r, listOf(screen, Rectangle(1920, 0, 1920, 1040)))) }
    @Test fun aScreenThatIsGone() = assertEquals(Rectangle(510, 220, 900, 600), placeWindow(Rectangle(2000, 50, 900, 600), listOf(screen)))
    @Test fun neverSmallerThanUsable() = assertEquals(Rectangle(10, 10, 360, 560), placeWindow(Rectangle(10, 10, 5, 5), listOf(screen)))
    @Test fun titleBarAboveTheScreen() = assertEquals(Rectangle(750, 110, 420, 820), placeWindow(Rectangle(100, -400, 420, 820), listOf(screen)))
}
