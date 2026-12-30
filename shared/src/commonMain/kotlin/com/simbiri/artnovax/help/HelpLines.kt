package com.simbiri.artnovax.help

import com.simbiri.artnovax.network.ApiClient
import com.simbiri.artnovax.network.ApiResult
import com.simbiri.artnovax.storage.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Someone to call or write to in a crisis. */
@Serializable
data class HelpLine(
    val name: String,
    val description: String,
    val phone: String? = null,
    val textNumber: String? = null,
    val website: String? = null,
    /** Must always be visible, because nobody answers outside of these hours. */
    val availability: String,
)

/**
 * Help lines are there before logging in, offline, and on the first start.
 * The app comes with a list, and the server can replace it without an update.
 */
class HelpLineRepository(
    private val client: ApiClient,
    folder: String?,
) {
    private val file = folder?.let { AtomicFile(it, "help-lines.json") }
    private val json = Json { ignoreUnknownKeys = true }

    /** Never empty. */
    suspend fun saved(): List<HelpLine> = withContext(Dispatchers.Default) {
        try {
            file?.read()?.let { json.decodeFromString<List<HelpLine>>(it.decodeToString()) }
        } catch (_: Exception) {
            null
        }?.takeIf { it.isNotEmpty() } ?: BUILT_IN
    }

    /** Null when there is nothing newer. An empty list would help nobody. */
    suspend fun load(): List<HelpLine>? {
        val result = client.get<List<HelpLine>>("/crisis-resources?country=$COUNTRY")
        val lines = (result as? ApiResult.Success)?.data?.takeIf { it.isNotEmpty() } ?: return null

        withContext(Dispatchers.Default) {
            try {
                file?.write(json.encodeToString(lines).encodeToByteArray())
            } catch (_: Exception) {
                // Then it is loaded again next time.
            }
        }
        return lines
    }

    companion object {
        /** The only country with checked numbers so far. */
        private const val COUNTRY = "KE"

        val BUILT_IN = listOf(
            HelpLine(
                name = "Emergency services",
                description = "Police, ambulance and fire service in Kenya, when someone is in danger now.",
                phone = "999",
                availability = "Day and night",
            ),
            HelpLine(
                name = "Befrienders Kenya",
                description = "Someone who listens when you feel very low or think about ending your life.",
                phone = "+254 722 178 177",
                availability = "Monday to Friday, 9:00 to 17:00",
            ),
        )
    }
}
