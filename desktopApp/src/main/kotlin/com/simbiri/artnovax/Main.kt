package com.simbiri.artnovax

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.simbiri.artnovax.focus.LocalFullScreen
import com.simbiri.artnovax.reminders.DesktopReminders
import com.simbiri.artnovax.reminders.reminderTexts
import java.awt.Dimension
import javax.imageio.ImageIO

fun main() = application {
    val reminders = remember { DesktopReminders() }
    val services = remember { desktopServices(reminders) }
    val tray = rememberTrayState()
    val icon = remember {
        val stream = checkNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png"))
        BitmapPainter(stream.use(ImageIO::read).toComposeImageBitmap())
    }

    Tray(icon = icon, state = tray, tooltip = "ArtNovaX")

    LaunchedEffect(Unit) {
        reminders.due.collect { reminder ->
            if (reminder.at != DesktopReminders.MISSED) {
                val texts = reminderTexts(reminder.kind)
                tray.sendNotification(Notification(texts.title, texts.text))
            }
            services.reminders.planAgain()
        }
    }

    val windowState = rememberWindowState(size = DpSize(1100.dp, 760.dp))
    val scope = rememberCoroutineScope()
    val fullScreen = remember { FullScreen(windowState, scope) }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        // Escape means "back" in the app. In full screen it first only ends that.
        onPreviewKeyEvent = { event ->
            val leaves = event.key == Key.Escape && fullScreen.isOn
            if (leaves) fullScreen.set(false)
            leaves
        },
        title = "ArtNovaX",
        icon = icon,
    ) {
        window.minimumSize = Dimension(400, 560)
        CompositionLocalProvider(LocalFullScreen provides fullScreen::set) { App(services) }
    }
}
