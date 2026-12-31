package io.github.benoit_prentout.nadremote

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window as AwtWindow
import java.awt.datatransfer.StringSelection
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import javax.swing.Timer

private const val WIDTH = 420
private const val HEIGHT = 820
private const val MIN_WIDTH = 360
private const val MIN_HEIGHT = 560

/** Where to open the window: where it was, if its title bar can still be reached there; else in the middle of the first screen. */
fun placeWindow(saved: Rectangle?, screens: List<Rectangle>): Rectangle {
    val w = maxOf(saved?.width ?: WIDTH, MIN_WIDTH); val h = maxOf(saved?.height ?: HEIGHT, MIN_HEIGHT)
    if (saved != null) {
        val title = Rectangle(saved.x, saved.y, w, 30)
        if (screens.any { s -> s.intersection(title).let { it.width >= 100 && it.height >= 30 } }) return Rectangle(saved.x, saved.y, w, h)
    }
    val s = screens.first(); val fw = minOf(w, s.width); val fh = minOf(h, s.height)
    return Rectangle(s.x + (s.width - fw) / 2, s.y + (s.height - fh) / 2, fw, fh)
}

/** The usable part of each screen, without the taskbar; the main screen first. */
private fun screens(): List<Rectangle> = GraphicsEnvironment.getLocalGraphicsEnvironment().run { listOf(defaultScreenDevice) + (screenDevices.toList() - defaultScreenDevice) }.map { d ->
    val c = d.defaultConfiguration; val b = c.bounds; val i = Toolkit.getDefaultToolkit().getScreenInsets(c)
    Rectangle(b.x + i.left, b.y + i.top, b.width - i.left - i.right, b.height - i.top - i.bottom)
}

private fun savedPlace(s: Any?): Rectangle? = (s as? String)?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 4 }?.let { (x, y, w, h) -> Rectangle(x, y, w, h) }

private class Computer(folder: File, private val amp: Amp) : Host {
    override val store = FileStore(File(folder, "settings.properties"))
    private val timers = mutableMapOf<Runnable, Timer>() // on the screen's thread only

    override fun now() = System.nanoTime() / 1_000_000
    override fun post(delayMs: Long, task: Runnable) {
        if (delayMs == 0L) SwingUtilities.invokeLater(task) // in the order they were asked
        else timers.put(task, Timer(delayMs.toInt()) { timers.remove(task); task.run() }.apply { isRepeats = false; start() })?.stop()
    }
    override fun cancel(task: Runnable) { timers.remove(task)?.stop() }
    override fun homeAddresses(): List<InetAddress> = homeAddresses(adapters())
    override fun open(url: String) {
        runCatching { Desktop.getDesktop().browse(URI(url)) }.onFailure { runCatching { ProcessBuilder("xdg-open", url).start() } }
    }
    override fun copy(text: String) { runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) } }
    override fun languageChanged() { language = languageFor(amp.lang, Locale.getDefault().language) }
}

fun main() {
    val folder = settingsFolder(System.getProperty("os.name"), System.getenv(), File(System.getProperty("user.home")))
    var showWindow = {}
    if (!OneCopy(folder).start { SwingUtilities.invokeLater { showWindow() } }) return
    val amp = Amp().apply { phoneKeys = false }
    val computer = Computer(folder, amp)
    ConnLog.init(File(folder, "connection.log"), onUi = { SwingUtilities.invokeLater(it) }, network = { "" })
    val session = Session(amp, computer, APP_VERSION)
    SwingUtilities.invokeAndWait { session.start(); computer.languageChanged() }

    val keys = PanelKeys(amp, session::stepVolume, session::toggleMute, computer::now)
    val sleep = SleepWatch(maxGapMs = 10_000)
    Timer(2000) { if (sleep.slept(System.currentTimeMillis())) session.wokeUp() }.start()
    val place = placeWindow(savedPlace(computer.store.all["window"]), screens())
    val state = WindowState(position = WindowPosition(place.x.dp, place.y.dp), size = DpSize(place.width.dp, place.height.dp))
    val icon = BitmapPainter(ImageIO.read(Amp::class.java.getResource("/icon.png")).toComposeImageBitmap())

    application(exitProcessOnExit = true) {
        Window(
            onCloseRequest = { session.close(); exitApplication() }, state = state, title = stringResource(R.string.app_name), icon = icon, onPreviewKeyEvent = keys::on,
        ) {
            DisposableEffect(Unit) {
                window.minimumSize = Dimension(MIN_WIDTH, MIN_HEIGHT)
                window.bounds = place // again now that it has its frame: some Linux desktops had taken the frame off its size
                showWindow = { state.isMinimized = false; window.isAlwaysOnTop = true; window.toFront(); window.isAlwaysOnTop = false }
                val w = watch(window, session) { if (state.placement == WindowPlacement.Floating) computer.store.put("window" to window.bounds.run { "$x,$y,$width,$height" }) }
                onDispose { window.removeWindowListener(w); window.removeWindowStateListener(w); window.removeWindowFocusListener(w) }
            }
            FacadeTheme(amp.finish) { App(amp, session.actions) }
        }
    }
}

/** Tells the [session] when the window is there to be seen, and reconnects at once when the user comes back to it. */
private fun watch(window: AwtWindow, session: Session, savePlace: () -> Unit): WindowAdapter = object : WindowAdapter() {
    override fun windowOpened(e: WindowEvent) = session.visible(true)
    override fun windowGainedFocus(e: WindowEvent) = session.visible(true)
    override fun windowStateChanged(e: WindowEvent) = session.visible(e.newState and Frame.ICONIFIED == 0)
    override fun windowLostFocus(e: WindowEvent) = savePlace()
    override fun windowClosing(e: WindowEvent) = savePlace()
}.also { window.addWindowListener(it); window.addWindowStateListener(it); window.addWindowFocusListener(it) }
