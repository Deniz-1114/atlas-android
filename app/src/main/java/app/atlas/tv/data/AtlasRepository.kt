package app.atlas.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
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

    suspend fun discoverServers(
        extraCandidates: List<String> = emptyList(),
        localPort: Int = 8085
    ): List<DiscoveredServer> = withContext(Dispatchers.IO) {
        val probeClient = httpClient.newBuilder()
            .connectTimeout(450, TimeUnit.MILLISECONDS)
            .readTimeout(900, TimeUnit.MILLISECONDS)
            .writeTimeout(450, TimeUnit.MILLISECONDS)
            .build()

        suspend fun probeOne(rawUrl: String): DiscoveredServer? {
            val clean = rawUrl.trim().trimEnd('/')
            if (clean.isBlank()) return null
            return runCatching {
                val req = Request.Builder().url("$clean/health").get().build()
                probeClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val health = json.decodeFromString<ServerHealth>(body)
                    if (health.status.equals("ok", ignoreCase = true) ||
                        health.providerCount > 0 ||
                        health.liveChannelsCount > 0
                    ) {
                        DiscoveredServer(url = clean, health = health)
                    } else null
                }
            }.getOrNull()
        }

        val selfIps = HashSet<String>()
        val subnetPrefixes = LinkedHashSet<String>()
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        selfIps.add(ip)
                        if (!ip.startsWith("169.254.") && !ip.startsWith("127.")) {
                            val parts = ip.split(".")
                            if (parts.size == 4) {
                                // Only scan private LAN / Tailscale-like /24s cleanly
                                subnetPrefixes.add("${parts[0]}.${parts[1]}.${parts[2]}")
                            }
                        }
                    }
                }
            }
        }

        val quickCandidates = LinkedHashSet<String>()
        extraCandidates.forEach { raw ->
            val u = raw.trim().trimEnd('/')
            if (u.isNotBlank()) {
                val normalized = if (u.startsWith("http://") || u.startsWith("https://")) u else "http://$u"
                if (!normalized.contains("127.0.0.1") && !normalized.contains("localhost")) {
                    quickCandidates.add(normalized)
                }
            }
        }
        listOf(
            "http://debian:$localPort",
            "http://debian.local:$localPort",
            "http://anthology:$localPort",
            "http://anthology.local:$localPort",
            "http://atlas:$localPort",
            "http://atlas.local:$localPort",
            "http://192.168.0.237:$localPort",
            "http://100.87.104.11:$localPort"
        ).forEach { quickCandidates.add(it) }

        val found = LinkedHashMap<String, DiscoveredServer>()
        val sem = Semaphore(48)

        coroutineScope {
            // Phase 1: Quick check of known hostnames & presets
            val quickJobs = quickCandidates.map { candidate ->
                async {
                    sem.withPermit { probeOne(candidate) }
                }
            }
            quickJobs.awaitAll().filterNotNull().forEach { srv ->
                found.putIfAbsent(srv.url, srv)
            }

            // Phase 2: Parallel /24 LAN scan across active non-loopback IPv4 subnets
            val lanTargets = ArrayList<String>()
            for (prefix in subnetPrefixes.take(2)) {
                for (host in 1..254) {
                    val ip = "$prefix.$host"
                    if (selfIps.contains(ip)) continue
                    val url = "http://$ip:$localPort"
                    if (!found.containsKey(url)) {
                        lanTargets.add(url)
                    }
                }
            }
            val lanJobs = lanTargets.map { target ->
                async {
                    sem.withPermit { probeOne(target) }
                }
            }
            lanJobs.awaitAll().filterNotNull().forEach { srv ->
                found.putIfAbsent(srv.url, srv)
            }
        }

        found.values.toList()
    }

    suspend fun checkLatestRelease(): AppReleaseInfo? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/Deniz-1114/atlas-android/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AtlasAndroidApp")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@withContext null
            val obj = JSONObject(body)
            val tag = obj.optString("tag_name").trim()
            if (tag.isBlank()) return@withContext null
            val htmlUrl = obj.optString("html_url").ifBlank {
                "https://github.com/Deniz-1114/atlas-android/releases/latest"
            }
            val notes = obj.optString("body").trim()
            var apkUrl = ""
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val dl = asset.optString("browser_download_url")
                    if (name.endsWith("release.apk", ignoreCase = true) && dl.isNotBlank()) {
                        apkUrl = dl
                        break
                    }
                    if (apkUrl.isBlank() && name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                        apkUrl = dl
                    }
                }
            }
            AppReleaseInfo(
                tagName = tag,
                versionName = tag.removePrefix("v").removePrefix("V"),
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkUrl.ifBlank { htmlUrl },
                releaseNotes = notes
            )
        }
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

    suspend fun discoverCatalog(
        category: String = "",
        mediaType: String = "",
        genreId: Int = 0,
        page: Int = 1
    ): List<MediaItemSummary> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val u = "$base/api/tmdb/discover?category=${Uri.encode(category)}&type=${Uri.encode(mediaType)}&genre_id=$genreId&page=$page"
        val res: DiscoverCatalogResponse = getJson(u)
        res.items
    }

    suspend fun getPersonCredits(personId: Int): List<MediaItemSummary> = withContext(Dispatchers.IO) {
        if (personId <= 0) return@withContext emptyList()
        val base = baseUrl()
        val res: PersonCreditsResponse = getJson("$base/api/tmdb/person?id=$personId")
        res.items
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

    suspend fun getLiveGuide(limitPerChannel: Int = 20): List<EPGChannelSchedule> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = Uri.parse("$base/api/live/epg").buildUpon()
            .appendQueryParameter("mode", "guide")
            .appendQueryParameter("limit", limitPerChannel.coerceIn(1, 48).toString())
            .build()
            .toString()
        val res: LiveGuideResponse = getJson(url)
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
