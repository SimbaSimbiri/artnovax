package com.simbiri.artnovax.media

import io.ktor.http.HttpMethod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.util.concurrent.ConcurrentHashMap

/** Keeps files like the storage behind the server, and checks them like the server. */
internal class FakeStorage {
    class Stored(val bytes: ByteArray, val mimeType: String?)

    /** By the last part of their address, which is also the ID of a file. */
    val files: MutableMap<String, Stored> = ConcurrentHashMap()
    private var ids = 0

    fun put(
        bytes: ByteArray,
        mimeType: String,
        altText: String? = null,
        transcript: String? = null,
    ): MediaFile {
        val id = "file-${++ids}"
        files[id] = Stored(bytes, mimeType)
        return MediaFile(
            id, "PRIMARY_MEDIA", if (mimeType.startsWith("image")) "IMAGE" else "AUDIO", mimeType, bytes.size.toLong(),
            sha256Of(bytes), altText, transcript,
        )
    }

    fun answer(method: HttpMethod, path: String, bytes: ByteArray, mimeType: String?): ByteArray? {
        val id = path.substringAfterLast("/")
        if (method == HttpMethod.Put) files[id] = Stored(bytes, mimeType)
        return files[id]?.bytes
    }

    fun uploadLink(): String {
        val id = "file-${++ids}"
        return """{"uploadUrl":"https://$HOST/a%2Fb/$id?X-Amz-Signature=a%2Fb","storageKey":"$id","expiresAt":"x",
            "requiredHeaders":{"Content-Type":"will be set","x-extra":"1"}}"""
    }

    fun downloadLink(id: String) = """{"downloadUrl":"https://$HOST/$id?X-Amz-Signature=x","expiresAt":"x"}"""

    /** Null when the file does not match its description. */
    fun confirm(body: String): MediaFile? {
        val file = Json.parseToJsonElement(body).jsonObject
        fun text(name: String) = file.getValue(name).jsonPrimitive.contentOrNull
        val id = checkNotNull(text("storageKey"))
        val stored = files[id] ?: return null
        val isRight = stored.bytes.size.toLong() == (file.getValue("sizeBytes") as JsonPrimitive).long &&
            sha256Of(stored.bytes) == text("sha256") && stored.mimeType == text("mimeType")

        return if (!isRight) null else MediaFile(
            id, text("role").orEmpty(), text("mediaType").orEmpty(), text("mimeType").orEmpty(), stored.bytes.size.toLong(),
            text("sha256").orEmpty(), text("altText"), text("transcript"),
        )
    }

    companion object {
        const val HOST = "storage.test"
    }
}
