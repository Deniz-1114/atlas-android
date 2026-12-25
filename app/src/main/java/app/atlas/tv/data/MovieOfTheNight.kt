package app.atlas.tv.data

import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.Inet4Address
import java.net.NetworkInterface

/** A streaming service from the Movie of the Night catalogue (mirrors the server's services payload). */
@Serializable
data class MovieOfTheNightService(
    val id: String = "",
    val name: String = "",
    @SerialName("logo_url") val logoUrl: String = ""
)

@Serializable
private data class MovieOfTheNightServicesResponse(
    val country: String = "",
    val items: List<MovieOfTheNightService> = emptyList()
)

@Serializable
private data class MovieOfTheNightKeyStatus(val configured: Boolean = false)

/** One cursor page of a service's movies. */
@Serializable
data class MovieOfTheNightPage(
    val items: List<MediaItemSummary> = emptyList(),
    val hasMore: Boolean = false,
    val nextCursor: String = ""
)

/**
 * Thin client for the Movie of the Night endpoints on the Atlas server. The server is the source of
 * truth: the API key lives there, and the app only reads status, services and movies.
 */
class MovieOfTheNightApi(private val repository: AtlasRepository) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun keyConfigured(): Boolean {
        val text = repository.serverApiRequest("api/settings/movieofthenight-key")
        return json.decodeFromString<MovieOfTheNightKeyStatus>(text).configured
    }

    suspend fun services(country: String = "tr"): List<MovieOfTheNightService> {
        val text = repository.serverApiRequest("api/movieofthenight/services?country=${Uri.encode(country)}")
        return json.decodeFromString<MovieOfTheNightServicesResponse>(text).items
    }

    suspend fun movies(catalog: String, cursor: String = "", country: String = "tr"): MovieOfTheNightPage {
        val path = buildString {
            append("api/movieofthenight/movies?country=").append(Uri.encode(country))
            append("&catalog=").append(Uri.encode(catalog))
            if (cursor.isNotEmpty()) append("&cursor=").append(Uri.encode(cursor))
        }
        return json.decodeFromString<MovieOfTheNightPage>(repository.serverApiRequest(path))
    }

    /** The server answers 503 with "API key is not configured" when no key is saved. */
    fun isMissingKeyError(error: Throwable): Boolean =
        error.message?.contains("API key is not configured", ignoreCase = true) == true
}

/**
 * Address a phone on the same network can open to reach the server's web settings page.
 * Returns null when the server is only reachable from this device (loopback or LAN access off).
 */
suspend fun resolvePhoneSettingsUrl(settings: SettingsStore): String? {
    val cfg = settings.getSettings()
    if (cfg.serverMode == ServerMode.EXTERNAL) {
        val url = cfg.externalUrl.trim().trimEnd('/')
        val loopback = url.contains("127.0.0.1") || url.contains("localhost")
        return if (url.isNotEmpty() && !loopback) url else null
    }
    if (!cfg.bindLan) return null
    val ip = lanIpv4() ?: return null
    return "http://$ip:${cfg.localPort}"
}

private fun lanIpv4(): String? = runCatching {
    java.util.Collections.list(NetworkInterface.getNetworkInterfaces())
        .filter { it.isUp && !it.isLoopback }
        .flatMap { java.util.Collections.list(it.inetAddresses) }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
        ?.hostAddress
}.getOrNull()
