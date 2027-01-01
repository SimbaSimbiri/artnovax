package com.simbiri.artnovax.media

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.simbiri.artnovax.App
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.FakeSession
import com.simbiri.artnovax.account.MemorySessionStore
import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.runUiTest
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MediaTest {
    private val server = FakeServer()
    private val folder: File = createTempDirectory("artnovax").toFile()
    private var chosen: File? = null

    @AfterTest
    fun removeFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `files are loaded once, checked, and cleaned up`() = runBlocking {
        val media = repository()
        val owner = MediaOwner("1")
        val file = server.storage.put(recording("mp3"), "audio/mpeg")
        server.sessions = listOf(FakeSession("1", "Calm", listOf("FOCUS"), stepMedia = listOf(file)))

        val path = assertIs<ApiResult.Success<String>>(media.load(owner, file)).data
        assertTrue(File(path).readBytes().contentEquals(recording("mp3")))
        assertEquals(setOf(file.sha256), media.kept.value)
        server.isOffline = true
        assertIs<ApiResult.Success<String>>(media.load(owner, file))
        assertEquals(1, server.requests.count { "download" in it })

        // A name must never lead out of the folder.
        assertIs<ApiResult.Failure>(media.load(owner, file.copy(sha256 = "../../secret")))
        // The cleaning at the start must not take away what is already shown.
        media.clean(emptySet())
        assertTrue(File(path).exists())
        assertEquals(setOf(file.sha256), media.kept.value)

        val later = repository()
        later.clean(setOf(file.sha256))
        assertTrue(File(path).exists())
        later.clean(emptySet())
        assertTrue(!File(path).exists())
        assertEquals(ApiResult.Failure(ApiError.Offline), later.load(owner, file))

        server.isOffline = false
        server.storage.files[file.id] = FakeStorage.Stored(ByteArray(file.sizeBytes.toInt()), "audio/mpeg")
        assertEquals(ApiResult.Failure(ApiError.Server), later.load(owner, file))
        assertEquals(emptySet(), later.kept.value)
    }

    /** Without the rest of the app, which cleans up in the background when it starts. */
    private fun repository() = MediaRepository(ApiClient(server.engine), server.services().accounts, folder.path)

    @Test
    fun `pictures are made smaller, turned, and lose their details`() {
        val photo = picture(3_000, 1_000, EncodedImageFormat.JPEG)
        val prepared = Image.makeFromEncoded(assertNotNull(preparePicture(photo)))
        assertEquals(2_048 to 683, prepared.width to prepared.height)

        // As a phone that was held upright saves it.
        val upright = assertNotNull(preparePicture(turned(picture(300, 100, EncodedImageFormat.JPEG))))
        Image.makeFromEncoded(upright).let { assertEquals(100 to 300, it.width to it.height) }
        assertTrue("Exif" !in upright.decodeToString())

        assertEquals("image/jpeg", "image/jpeg".takeIf { preparePicture(picture(50, 50, EncodedImageFormat.PNG)) != null })
        assertNull(preparePicture("no picture".encodeToByteArray()))
    }

    @Test
    fun `recordings are recognized by their content`() {
        assertEquals(AudioFormat.MP3, AudioFormat.of(recording("mp3")))
        assertEquals(AudioFormat.M4A, AudioFormat.of(recording("m4a")))
        assertNull(AudioFormat.of(picture(20, 20, EncodedImageFormat.PNG)))
        assertNull(AudioFormat.of(ByteArray(3)))
    }

    @Test
    fun `Windows can read both kinds of recordings`() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        listOf("mp3", "m4a").forEach { ending ->
            val file = folder.resolve("sound").apply { writeBytes(recording(ending)) }
            assertNotNull(MediaFoundationReader.open(file.path), ending).use { reader ->
                assertTrue(reader.durationMillis in 2_700..3_300, "$ending: ${reader.durationMillis}")
                assertTrue(reader.millisLeft() in 2_900..3_200, "$ending: whole")
                reader.seekTo(2_000)
                assertTrue(reader.millisLeft() in 900..1_150, "$ending: after the jump")
            }
        }
        assertNull(MediaFoundationReader.open(folder.resolve("missing").path))
    }

    /** Also shows that the format is right, because the length follows from it. */
    private fun MediaFoundationReader.millisLeft(): Long {
        var bytes = 0L
        while (true) bytes += (read() ?: break).size
        return bytes * 1_000 / (format.frameRate * format.frameSize).toLong()
    }

    @Test
    fun `a psychologist adds and removes a cover, a picture and a recording`() {
        server.userType = "PSYCHOLOGIST"
        server.editor.session("Quiet lines", steps = 1)
        runApp {
            press("Me"); press("Create sessions"); press("Quiet lines", isExact = false)

            press("Add a cover picture")
            press("Upload")
            waitForText("Please choose a file.")
            chosen = folder.resolve("a.txt").apply { writeText("no picture") }
            press("Choose a file")
            waitForText("This file is not a picture, or it is too large.")
            chosen = folder.resolve("a.png").apply { writeBytes(picture(400, 200, EncodedImageFormat.PNG)) }
            press("Choose a file")
            waitForText("Ready: 0.1 MB")
            press("Upload")
            waitForText("Please fill this in.")
            type("What can be seen?", "A calm lake")
            press("Upload")
            waitForText("Description: A calm lake")
            waitForPicture("A calm lake")

            press("Add a recording")
            chosen = folder.resolve("wrong name.png").apply { writeBytes(recording("m4a")) }
            press("Choose a file")
            waitForText("Ready: 0.1 MB")
            press("Upload")
            waitForText("The words of this recording are missing.")

            val session = server.editor.sessions.single()
            assertEquals("SESSION_COVER", session.coverAsset?.role)
            assertEquals("image/jpeg", session.coverAsset?.mimeType)
            assertEquals(listOf("audio/mp4"), session.steps.single().assets.map { it.mimeType })

            press("Remove the picture")
            waitForText("Remove this file?")
            // The step has a button with the same word.
            onAllNodes(hasTextExactly("Delete") and hasClickAction()).let { it[it.fetchSemanticsNodes().lastIndex] }.performClick()
            waitForText("Add a cover picture")
            assertNull(server.editor.sessions.single().coverAsset)
            assertEquals(1, server.editor.sessions.single().steps.single().assets.size)
        }
    }

    @Test
    fun `a photo becomes an outline that users paint in`() {
        server.userType = "PSYCHOLOGIST"
        val draft = server.editor.session("Quiet lines", steps = 1)
        runApp {
            press("Me"); press("Create sessions"); press("Quiet lines", isExact = false)
            press("Add an outline")
            chosen = folder.resolve("a.png").apply { writeBytes(picture(400, 200, EncodedImageFormat.PNG)) }
            press("Choose a file")
            waitForText("Ready: 0.1 MB")
            waitForText("How many lines?")
            type("What can be seen?", "A calm lake")
            press("Upload")
            waitForText("Replace the outline")
            waitForText("Replace the picture")
        }
        val assets = server.editor.sessions.single().steps.single().assets
        assertEquals(mapOf("OUTLINE" to "image/png", "PRIMARY_MEDIA" to "image/jpeg"), assets.associate { it.role to it.mimeType })
        assertEquals(setOf<String?>("A calm lake"), assets.map { it.altText }.toSet())

        server.sessions = listOf(FakeSession(draft.id, "Quiet lines", listOf("FOCUS"), steps = listOf("PAINTING"), stepMedia = assets))
        runApp {
            press("Sessions"); press("Quiet lines", isExact = false)
            press("Start"); press("Begin")
            waitForPicture("Drawing area. A calm lake")
            waitForPicture("A calm lake")
        }
    }

    @Test
    fun `a session with media works offline once it was kept`() {
        val cover = server.storage.put(picture(200, 100, EncodedImageFormat.JPEG), "image/jpeg", altText = "A lake")
        val example = server.storage.put(picture(100, 100, EncodedImageFormat.JPEG), "image/jpeg", altText = "A spiral")
        val voice = server.storage.put(recording("mp3"), "audio/mpeg", transcript = "Breathe in.")
        server.sessions = listOf(
            FakeSession("1", "Evening Calm", listOf("FOCUS"), steps = listOf("BREATHING", "DRAWING"), cover = cover, stepMedia = listOf(example, voice)),
        )
        runApp {
            press("Sessions"); press("Evening Calm", isExact = false)
            waitForPicture("A lake")
            press("Keep for offline use (0.1 MB)")
            waitForText("Pictures and recordings are on this device.")
        }

        server.isOffline = true
        runApp {
            press("Sessions"); press("Evening Calm", isExact = false)
            waitForPicture("A lake")
            press("Start"); press("Begin")
            waitForPicture("A spiral")
            press("Read the words")
            waitForText("Breathe in.")
            press("Listen")
            // Computers without speakers cannot play anything.
            waitUntil(timeoutMillis = 20_000) { has(hasText("Stop for now")) || has(hasText("This device cannot play the recording.")) }

            // It floats over the page from the start.
            press("Next")
            waitForPicture("A spiral")
            onNode(hasContentDescription("Hide the picture")).performClick()
            waitUntil { !has(hasContentDescription("A spiral")) }
            press("Show the picture")
            waitForPicture("A spiral")
        }
    }

    @Test
    fun `sizes and times are easy to read`() {
        assertEquals(listOf("0.1 MB", "1.5 MB", "10 MB", "50 MB"), listOf(10L, 1_572_864L, 10_485_760L, 52_428_800L).map(::sizeText))
        assertEquals(listOf("0:00", "1:05", "61:01"), listOf(999L, 65_400L, 3_661_000L).map(::timeText))
    }

    private fun recording(ending: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/media/tone.$ending")).use { it.readBytes() }

    private fun picture(width: Int, height: Int, format: EncodedImageFormat): ByteArray {
        val surface = Surface.makeRasterN32Premul(width, height)
        surface.canvas.clear(Color.makeRGB(90, 130, 160))
        return checkNotNull(surface.makeImageSnapshot().encodeToData(format)).bytes
    }

    /** Adds the note of a camera that the photo has to be turned by 90 degrees. */
    private fun turned(jpeg: ByteArray): ByteArray {
        val note = "Exif".encodeToByteArray() + byteArrayOf(0, 0) + "MM".encodeToByteArray() +
            byteArrayOf(0, 42, 0, 0, 0, 8, 0, 1, 1, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0)
        val length = note.size + 2
        return jpeg.copyOf(2) + byteArrayOf(-1, 0xE1.toByte(), 0, length.toByte()) + note + jpeg.drop(2)
    }

    private fun ComposeUiTest.has(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.waitForPicture(description: String) =
        waitUntil(timeoutMillis = 20_000) { has(hasContentDescription(description)) }

    private fun ComposeUiTest.waitForText(text: String) = waitUntil(timeoutMillis = 20_000) { has(hasText(text)) }

    private fun ComposeUiTest.type(label: String, text: String) =
        onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(text)

    private fun ComposeUiTest.press(label: String, isExact: Boolean = true) {
        val button = (if (isExact) hasTextExactly(label) else hasText(label)) and hasClickAction()
        waitUntil(timeoutMillis = 20_000) { has(button) }
        val node = onAllNodes(button)[0]
        try {
            node.performScrollTo()
        } catch (_: AssertionError) {
            // Not everything is part of a list.
        }
        node.performClick()
    }

    private fun runApp(test: ComposeUiTest.() -> Unit) = runUiTest(Size(600f, 1_200f)) {
        val services = server.services(MemorySessionStore(FakeServer.session()), folder.path)
        setContent { CompositionLocalProvider(LocalFileChooser provides { chosen }) { App(services) } }
        test()
    }
}
