package com.simbiri.artnovax.media

import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Guid.GUID
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.LongByReference
import com.sun.jna.ptr.PointerByReference
import java.io.Closeable
import java.io.IOException
import javax.sound.sampled.AudioFormat as SampleFormat

/**
 * Reads MP3 and M4A files with the part of Windows that is made for it, so
 * the app needs no library of its own. Must stay on one thread.
 */
internal class MediaFoundationReader(
    path: String,
) : Closeable {
    private val reader: ComObject
    val format: SampleFormat
    val durationMillis: Long

    init {
        val created = PointerByReference()
        check(READER.MFCreateSourceReaderFromURL(WString(path), null, created))
        reader = ComObject(created.value)
        try {
            askForSamples()
            // For some recordings Windows only knows the real format after the
            // first samples. They would otherwise play much too fast.
            read()
            format = readFormat()
            seekTo(0)
            durationMillis = readDuration()
        } catch (e: IOException) {
            reader.close()
            throw e
        }
    }

    /** Null at the end. May be empty in between. */
    fun read(): ByteArray? {
        val flags = IntByReference()
        val sample = PointerByReference()
        reader.call(READ_SAMPLE, AUDIO_STREAM, 0, null, flags, LongByReference(), sample)

        if (sample.value == null) return if (flags.value and END_OF_STREAM != 0) null else ByteArray(0)
        return ComObject(sample.value).use { it.content() }
    }

    fun seekTo(
        millis: Long,
    ) {
        val position = Memory(VARIANT_BYTES).apply {
            clear()
            setShort(0, VARIANT_LONG)
            setLong(VARIANT_VALUE, millis * TICKS_PER_MILLI)
        }
        reader.call(SET_POSITION, GUID().apply { write() }.pointer, position)
    }

    override fun close() = reader.close()

    private fun askForSamples() {
        val created = PointerByReference()
        check(PLATFORM.MFCreateMediaType(created))
        ComObject(created.value).use { type ->
            type.call(SET_GUID, MAJOR_TYPE.pointer, AUDIO.pointer)
            type.call(SET_GUID, SUBTYPE.pointer, PCM.pointer)
            reader.call(SET_MEDIA_TYPE, AUDIO_STREAM, null, type.pointer)
        }
    }

    private fun readFormat(): SampleFormat {
        val current = PointerByReference()
        reader.call(GET_MEDIA_TYPE, AUDIO_STREAM, current)

        return ComObject(current.value).use { type ->
            fun number(key: GUID) = IntByReference().also { type.call(GET_NUMBER, key.pointer, it) }.value
            SampleFormat(number(SAMPLE_RATE).toFloat(), number(SAMPLE_BITS), number(CHANNELS), true, false)
        }
    }

    private fun readDuration(): Long {
        val duration = Memory(VARIANT_BYTES).apply { clear() }
        reader.call(GET_ATTRIBUTE, WHOLE_FILE, DURATION.pointer, duration)
        return duration.getLong(VARIANT_VALUE) / TICKS_PER_MILLI
    }

    private fun ComObject.content(): ByteArray {
        val joined = PointerByReference()
        call(JOIN_BUFFERS, joined)

        return ComObject(joined.value).use { buffer ->
            val start = PointerByReference()
            val length = IntByReference()
            buffer.call(LOCK, start, null, length)
            try {
                start.value.getByteArray(0, length.value)
            } finally {
                buffer.call(UNLOCK)
            }
        }
    }

    /** An object of Windows. Its functions are numbered in the order of their documentation. */
    private class ComObject(
        val pointer: Pointer,
    ) : Closeable {
        fun call(
            function: Int,
            vararg arguments: Any?,
        ) = check(function(function).invokeInt(arrayOf(pointer, *arguments)))

        override fun close() {
            function(RELEASE).invokeInt(arrayOf(pointer))
        }

        private fun function(number: Int): Function =
            Function.getFunction(pointer.getPointer(0).getPointer(number * Native.POINTER_SIZE.toLong()), Function.ALT_CONVENTION)
    }

    @Suppress("FunctionName")
    private interface Platform : Library {
        fun MFStartup(version: Int, flags: Int): Int

        fun MFCreateMediaType(created: PointerByReference): Int
    }

    @Suppress("FunctionName")
    private interface Reader : Library {
        fun MFCreateSourceReaderFromURL(url: WString, attributes: Pointer?, created: PointerByReference): Int
    }

    companion object {
        // Some editions of Windows do not have it.
        private val PLATFORM by lazy { Native.load("mfplat", Platform::class.java) }
        private val READER by lazy { Native.load("mfreadwrite", Reader::class.java) }
        private val isStarted by lazy { PLATFORM.MFStartup(VERSION, 0) >= 0 }

        /** Null when Windows cannot play the file. */
        fun open(
            path: String,
        ): MediaFoundationReader? = try {
            if (isStarted) MediaFoundationReader(path) else null
        } catch (_: IOException) {
            null
        } catch (_: UnsatisfiedLinkError) {
            null
        }

        private fun check(result: Int) {
            if (result < 0) throw IOException("Media Foundation: 0x${result.toUInt().toString(16)}")
        }

        private fun guid(text: String) = GUID.fromString(text).apply { write() }

        private const val VERSION = 0x20070
        private const val AUDIO_STREAM = 0xFFFFFFFD.toInt()
        private const val WHOLE_FILE = 0xFFFFFFFF.toInt()
        private const val END_OF_STREAM = 2
        private const val TICKS_PER_MILLI = 10_000L

        private const val VARIANT_BYTES = 24L
        private const val VARIANT_VALUE = 8L
        private const val VARIANT_LONG: Short = 20

        // IUnknown
        private const val RELEASE = 2

        // IMFAttributes, which media types and samples extend
        private const val GET_NUMBER = 7
        private const val SET_GUID = 24

        // IMFSourceReader
        private const val GET_MEDIA_TYPE = 6
        private const val SET_MEDIA_TYPE = 7
        private const val SET_POSITION = 8
        private const val READ_SAMPLE = 9
        private const val GET_ATTRIBUTE = 12

        // IMFSample and IMFMediaBuffer
        private const val JOIN_BUFFERS = 41
        private const val LOCK = 3
        private const val UNLOCK = 4

        private val MAJOR_TYPE = guid("{48eba18e-f8c9-4687-bf11-0a74c9f96a8f}")
        private val SUBTYPE = guid("{f7e34c9a-42e8-4714-b74b-cb29d72c35e5}")
        private val AUDIO = guid("{73647561-0000-0010-8000-00aa00389b71}")
        private val PCM = guid("{00000001-0000-0010-8000-00aa00389b71}")
        private val CHANNELS = guid("{37e48bf5-645e-4c5b-89de-ada9e29b696a}")
        private val SAMPLE_RATE = guid("{5faeeae7-0290-4c31-9e8a-c534f68d9dba}")
        private val SAMPLE_BITS = guid("{f2deb57f-40fa-4764-aa33-ed4f2d1ff669}")
        private val DURATION = guid("{6c990d33-bb8e-477a-8598-0d5d96fcd88a}")
    }
}
