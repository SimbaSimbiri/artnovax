package com.simbiri.artnovax

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import javax.imageio.ImageIO

fun main() = application {
    val services = remember { desktopServices() }
    val icon = remember {
        val stream = checkNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png"))
        BitmapPainter(stream.use(ImageIO::read).toComposeImageBitmap())
    }

    Window(
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(size = DpSize(1100.dp, 760.dp)),
        title = "ArtNovaX",
        icon = icon,
    ) {
        window.minimumSize = Dimension(400, 560)
        App(services)
    }
}
