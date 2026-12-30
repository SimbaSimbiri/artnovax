package com.simbiri.artnovax.media

import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

internal actual fun openSound(
    path: String,
): Sound? {
    if (!System.getProperty("os.name").startsWith("Windows")) return null
    val opened = CompletableFuture<WindowsSound?>()
    // Everything about a file has to happen on one thread.
    thread(name = "sound", isDaemon = true) { WindowsSound.run(path, opened) }
    return opened.get()
}

/** Commands go to a thread of its own, which also decodes the file piece by piece. */
private class WindowsSound(
    override val durationMillis: Long,
    private val line: SourceDataLine,
) : Sound {
    private val commands = LinkedBlockingQueue<Command>()

    @Volatile
    override var isPlaying = false
        private set

    /** Where the line was when it last started from the beginning or another place. */
    @Volatile
    private var startMillis = 0L

    @Volatile
    private var startMicros = 0L

    @Volatile
    private var isAtEnd = false

    /** The target of a jump that the thread has not made yet. */
    @Volatile
    private var jumpTo: Long? = null

    override val positionMillis: Long
        get() = jumpTo ?: if (isAtEnd) durationMillis else {
            (startMillis + (line.microsecondPosition - startMicros) / 1_000).coerceIn(0, durationMillis)
        }

    override fun play() {
        if (isAtEnd) seekTo(0)
        isPlaying = true
        commands += Command.Play
    }

    override fun pause() {
        isPlaying = false
        commands += Command.Pause
    }

    override fun seekTo(millis: Long) {
        isAtEnd = false
        jumpTo = millis
        commands += Command.Seek(millis)
    }

    override fun close() {
        isPlaying = false
        commands += Command.Close
    }

    private fun playFrom(
        reader: MediaFoundationReader,
    ) {
        while (true) {
            // Waits for the user unless there is something to play.
            val command = if (isRunning) commands.poll() else commands.take()
            when (command) {
                Command.Play -> {
                    line.start()
                    isRunning = true
                }
                Command.Pause -> {
                    line.stop()
                    isRunning = false
                }
                is Command.Seek -> {
                    line.stop()
                    line.flush()
                    reader.seekTo(command.millis)
                    startMillis = command.millis
                    startMicros = line.microsecondPosition
                    if (commands.none { it is Command.Seek }) jumpTo = null
                    if (isRunning) line.start()
                }
                Command.Close -> return
                null -> playNext(reader)
            }
        }
    }

    private var isRunning = false

    private fun playNext(
        reader: MediaFoundationReader,
    ) {
        val samples = reader.read()
        if (samples != null) {
            line.write(samples, 0, samples.size)
            return
        }
        // What was written still has to be heard.
        while (line.isActive && line.available() < line.bufferSize && commands.isEmpty()) Thread.sleep(20)
        if (commands.isNotEmpty()) return
        line.stop()
        isRunning = false
        isAtEnd = true
        isPlaying = false
    }

    private sealed interface Command {
        data object Play : Command

        data object Pause : Command

        data class Seek(val millis: Long) : Command

        data object Close : Command
    }

    companion object {
        fun run(
            path: String,
            opened: CompletableFuture<WindowsSound?>,
        ) {
            val reader = MediaFoundationReader.open(path)
            if (reader == null) {
                opened.complete(null)
                return
            }
            reader.use {
                val line = openLine(reader)
                if (line == null) {
                    opened.complete(null)
                    return
                }
                line.use {
                    val sound = WindowsSound(reader.durationMillis, line)
                    opened.complete(sound)
                    sound.playFrom(reader)
                }
            }
        }

        /** A short buffer, so that pausing takes effect at once. Null without speakers. */
        private fun openLine(
            reader: MediaFoundationReader,
        ): SourceDataLine? = try {
            val bytesPerSecond = (reader.format.frameRate * reader.format.frameSize).toInt()
            AudioSystem.getSourceDataLine(reader.format).apply {
                open(reader.format, bytesPerSecond / 4 / reader.format.frameSize * reader.format.frameSize)
            }
        } catch (_: LineUnavailableException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
