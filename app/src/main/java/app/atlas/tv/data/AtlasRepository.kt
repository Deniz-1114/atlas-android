package app.atlas.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AtlasRepository(private val settings: SettingsStore) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    data class StreamProbeResult(
        val mimeType: String?,
        val finalUrl: String
    )

    suspend fun probeStream(url: String): StreamProbeResult = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Range", "bytes=0-1023")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = runCatching { resp.body?.string()?.take(200).orEmpty() }.getOrDefault("")
                throw IOException("HTTP ${resp.code}${if (errBody.isNotBlank()) ": $errBody" else ""}")
            }
            val ct = resp.header("Content-Type")?.lowercase().orEmpty()
            val peekBytes = ByteArray(256)
            val n = runCatching {
                resp.body?.byteStream()?.read(peekBytes) ?: 0
            }.getOrDefault(0)
            val headText = if (n > 0) String(peekBytes, 0, n, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n') else ""
            val finalUrl = resp.request.url.toString()

            val mime = when {
                ct.contains("mpegurl") || ct.contains("m3u8") || headText.startsWith("#EXTM3U") ->
                    "application/x-mpegURL"
                ct.contains("mp2t") -> "video/mp2t"
                ct.contains("matroska") -> "video/x-matroska"
                ct.contains("webm") -> "video/webm"
                ct.contains("mp4") -> "video/mp4"
                else -> null
            }
            StreamProbeResult(mimeType = mime, finalUrl = finalUrl)
        }
    }

    suspend fun probeSubtitleAvailable(subUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val subClient = httpClient.newBuilder()
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url(subUrl).get().build()
            subClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body?.string()?.take(512).orEmpty()
                body.contains("WEBVTT") || body.contains("-->")
            }
        }.getOrDefault(false)
    }

    suspend fun baseUrl(): String = settings.getSettings().activeBaseUrl

    suspend fun checkHealth(customBaseUrl: String? = null): ServerHealth = withContext(Dispatchers.IO) {
        val base = (customBaseUrl ?: baseUrl()).trimEnd('/')
        getJson("$base/health")
    }

    suspend fun getHome(): TMDBHomeResponse = withContext(Dispatchers.IO) {
        val base = baseUrl()
        getJson("$base/api/tmdb/home")
    }

    suspend fun getDetails(mediaType: String, tmdbId: Int): TMDBFullDetails = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val u = "$base/api/tmdb/details?id=$tmdbId&type=${Uri.encode(mediaType)}"
        getJson(u)
    }

    suspend fun getSeasonEpisodes(tmdbId: Int, seasonNumber: Int): List<TMDBEpisode> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val res: SeasonEpisodesResponse = getJson("$base/api/tmdb/season?id=$tmdbId&season=$seasonNumber")
        res.episodes
    }

    suspend fun search(query: String): List<MediaItemSummary> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val base = baseUrl()
        getJson("$base/api/search?q=${Uri.encode(query.trim())}")
    }

    suspend fun discoverSources(
        mediaType: String,
        tmdbId: Int,
        title: String,
        originalTitle: String,
        year: String,
        season: Int = 1,
        episode: Int = 1
    ): List<DiscoveredSource> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = Uri.parse("$base/api/sources").buildUpon()
            .appendQueryParameter("type", mediaType)
            .appendQueryParameter("tmdb_id", tmdbId.toString())
            .appendQueryParameter("title", title)
            .appendQueryParameter("original_title", originalTitle)
            .appendQueryParameter("year", year)
            .appendQueryParameter("season", season.toString())
            .appendQueryParameter("episode", episode.toString())
            .build()
            .toString()
        val res: SourcesResponse = getJson(url)
        res.sources
    }

    suspend fun getLibrary(): List<LibraryItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        getJson("$base/api/library")
    }

    suspend fun addToLibrary(item: MediaItemSummary): Boolean = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val payload = LibraryItem(
            id = "${if (item.type == "movie") "movie" else "tv"}:${item.id}",
            tmdbId = item.id,
            title = item.title,
            originalTitle = item.originalTitle,
            year = item.year,
            type = item.type,
            posterUrl = item.posterUrl,
            backdropUrl = item.backdropUrl,
            overview = item.overview
        )
        val bodyStr = json.encodeToString(payload)
        val req = Request.Builder()
            .url("$base/api/library/add")
            .post(bodyStr.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun removeFromLibrary(itemId: String): Boolean = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val bodyStr = """{"id":"$itemId"}"""
        val req = Request.Builder()
            .url("$base/api/library/remove")
            .post(bodyStr.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun getLiveChannels(): List<LiveChannel> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val res: LiveChannelsResponse = getJson("$base/api/live/channels")
        res.channels
    }

    suspend fun getLiveEPG(): Map<String, ChannelNowNext> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val res: LiveEPGResponse = getJson("$base/api/live/epg")
        val map = LinkedHashMap<String, ChannelNowNext>(res.items.size * 2)
        for (item in res.items) {
            if (item.channelId.isNotBlank()) map[item.channelId] = item
            if (item.channelKey.isNotBlank()) map[item.channelKey] = item
        }
        map
    }

    suspend fun discoverLiveSources(channelId: String): List<LiveSourceInfo> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = Uri.parse("$base/api/live/sources").buildUpon()
            .appendQueryParameter("id", channelId)
            .build()
            .toString()
        val res: LiveSourcesResponse = getJson(url)
        res.sources
    }

    fun buildStreamUrl(base: String, args: PlaybackArgs): String {
        val cleanBase = base.trimEnd('/')
        if (args.isLive) {
            val b = Uri.parse("$cleanBase/live/stream").buildUpon()
                .appendQueryParameter("id", args.liveChannelId)
            if (args.provider.isNotBlank()) {
                b.appendQueryParameter("source", args.provider)
            }
            return b.build().toString()
        }
        val b = Uri.parse("$cleanBase/stream/resolve").buildUpon()
            .appendQueryParameter("type", args.mediaType)
            .appendQueryParameter("tmdb_id", args.tmdbId.toString())
            .appendQueryParameter("title", args.title)
            .appendQueryParameter("original_title", args.originalTitle)
            .appendQueryParameter("year", args.year)
            .appendQueryParameter("season", args.season.toString())
            .appendQueryParameter("episode", args.episode.toString())
        if (args.provider.isNotBlank()) b.appendQueryParameter("provider", args.provider)
        if (args.audio.isNotBlank()) b.appendQueryParameter("audio", args.audio)
        if (args.quality.isNotBlank()) b.appendQueryParameter("quality", args.quality)
        return b.build().toString()
    }

    fun buildSubtitleUrl(base: String, args: PlaybackArgs, lang: String): String {
        val cleanBase = base.trimEnd('/')
        val b = Uri.parse("$cleanBase/sub/resolve").buildUpon()
            .appendQueryParameter("type", args.mediaType)
            .appendQueryParameter("tmdb_id", args.tmdbId.toString())
            .appendQueryParameter("title", args.title)
            .appendQueryParameter("original_title", args.originalTitle)
            .appendQueryParameter("year", args.year)
            .appendQueryParameter("season", args.season.toString())
            .appendQueryParameter("episode", args.episode.toString())
            .appendQueryParameter("lang", lang)
            .appendQueryParameter("format", "vtt")
        if (args.provider.isNotBlank()) b.appendQueryParameter("provider", args.provider)
        return b.build().toString()
    }

    private inline fun <reified T> getJson(url: String): T {
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: $body")
            }
            return json.decodeFromString(body)
        }
    }
}
