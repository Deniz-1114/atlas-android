package app.atlas.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Credentials
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

class AtlasRepository(private val settings: SettingsStore) {

    @Volatile private var externalAuth: ExternalAuth? = null
    private data class ExternalAuth(val host: String, val port: Int, val https: Boolean, val username: String, val password: String, val adminToken: String)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            settings.settingsFlow.collect { current ->
                updateExternalAuth(current.externalUrl, current.externalUsername, current.externalPassword, current.externalAdminToken)
            }
        }
    }

    fun updateExternalAuth(baseUrl: String, username: String, password: String, adminToken: String = "") {
        val uri = runCatching { Uri.parse(baseUrl.trim()) }.getOrNull()
        val effectivePort = uri?.let { if (it.port >= 0) it.port else if (it.scheme.equals("https", true)) 443 else 80 }
        externalAuth = if ((username.isNotBlank() || adminToken.isNotBlank()) && uri?.host != null && effectivePort != null) {
            ExternalAuth(uri.host!!.lowercase(), effectivePort, uri.scheme.equals("https", true), username.trim(), password, adminToken.trim())
        } else null
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            val auth = externalAuth
            val url = request.url
            if (auth != null && url.host.equals(auth.host, ignoreCase = true) && url.port == auth.port && url.isHttps == auth.https) {
                val authenticated = request.newBuilder()
                if (auth.username.isNotBlank()) authenticated.header("Authorization", Credentials.basic(auth.username, auth.password))
                if (auth.adminToken.isNotBlank()) authenticated.header("X-Atlas-Token", auth.adminToken)
                chain.proceed(authenticated.build())
            } else {
                chain.proceed(request)
            }
        }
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
        refreshExternalAuth()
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
        refreshExternalAuth()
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

    private suspend fun refreshExternalAuth() {
        val current = settings.getSettings()
        updateExternalAuth(current.externalUrl, current.externalUsername, current.externalPassword, current.externalAdminToken)
    }

    suspend fun baseUrl(): String {
        val current = settings.getSettings()
        updateExternalAuth(current.externalUrl, current.externalUsername, current.externalPassword, current.externalAdminToken)
        return current.activeBaseUrl
    }

    suspend fun serverApiRequest(path: String, method: String = "GET", body: String? = null): String = withContext(Dispatchers.IO) {
        refreshExternalAuth()
        val target = baseUrl().trimEnd('/') + "/" + path.trimStart('/')
        val builder = Request.Builder().url(target)
        val requestBody = body?.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = when (method.uppercase()) {
            "GET" -> builder.get().build()
            "POST" -> builder.post(requestBody ?: ByteArray(0).toRequestBody(null)).build()
            "PUT" -> builder.put(requestBody ?: ByteArray(0).toRequestBody("application/json".toMediaType())).build()
            "DELETE" -> if (requestBody == null) builder.delete().build() else builder.delete(requestBody).build()
            else -> throw IllegalArgumentException("Unsupported HTTP method")
        }
        httpClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${responseText.take(500)}")
            responseText
        }
    }

    suspend fun uploadServerFile(path: String, fileName: String, input: java.io.InputStream, mimeType: String, length: Long = -1): String = withContext(Dispatchers.IO) {
        refreshExternalAuth()
        val uploadBody = object : okhttp3.RequestBody() {
            override fun contentType() = mimeType.toMediaType()
            override fun contentLength() = length
            override fun writeTo(sink: okio.BufferedSink) {
                input.use { stream -> stream.copyTo(sink.outputStream()); sink.flush() }
            }
        }
        val request = Request.Builder()
            .url(baseUrl().trimEnd('/') + "/" + path.trimStart('/'))
            .header("X-File-Name", fileName)
            .post(uploadBody)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${responseText.take(500)}")
            responseText
        }
    }

    suspend fun checkHealth(customBaseUrl: String? = null): ServerHealth = withContext(Dispatchers.IO) {
        refreshExternalAuth()
        val base = (customBaseUrl ?: baseUrl()).trimEnd('/')
        getJson("$base/health")
    }

    suspend fun discoverServers(
        extraCandidates: List<String> = emptyList(),
        localPort: Int = 8085,
        username: String = "",
        password: String = ""
    ): List<DiscoveredServer> = withContext(Dispatchers.IO) {
        val probeClient = httpClient.newBuilder()
            .connectTimeout(400, TimeUnit.MILLISECONDS)
            .readTimeout(800, TimeUnit.MILLISECONDS)
            .writeTimeout(400, TimeUnit.MILLISECONDS)
            .build()

        fun origin(raw: String): Triple<String, Int, Boolean>? = runCatching {
            val uri = Uri.parse(raw.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it" })
            val host = uri.host?.lowercase() ?: return@runCatching null
            Triple(host, uri.port.takeIf { it >= 0 } ?: if (uri.scheme.equals("https", true)) 443 else 80, uri.scheme.equals("https", true))
        }.getOrNull()
        val credentialOrigins = extraCandidates.mapNotNull(::origin).toSet()

        suspend fun probeOne(rawUrl: String, permitAuth: Boolean = false): DiscoveredServer? {
            val clean = rawUrl.trim().trimEnd('/')
            if (clean.isBlank()) return null
            return runCatching {
                val request = Request.Builder().url("$clean/health").get()
                if (permitAuth && username.isNotBlank()) {
                    request.header("Authorization", Credentials.basic(username.trim(), password))
                }
                val req = request.build()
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
        val subnetTargets = LinkedHashSet<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.let { java.util.Collections.list(it) }.orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .sortedBy { iface ->
                    val name = iface.name.lowercase()
                    when {
                        name.contains("wlan") || name.contains("wifi") -> 0
                        name.contains("tailscale") || name.startsWith("tun") -> 1
                        name.startsWith("eth") || name.startsWith("en") -> 2
                        name.startsWith("rmnet") -> 4
                        else -> 3
                    }
                }
            for (iface in interfaces) {
                for (link in iface.interfaceAddresses) {
                    val addr = link.address as? Inet4Address ?: continue
                    if (addr.isLoopbackAddress || addr.isLinkLocalAddress) continue
                    val ip = addr.hostAddress ?: continue
                    selfIps.add(ip)
                    if (subnetTargets.size >= 1024) continue
                    val prefix = link.networkPrefixLength.toInt()
                    if (prefix !in 1..30) continue
                    val parts = ip.split(".").mapNotNull(String::toIntOrNull)
                    if (parts.size != 4) continue
                    val address = (parts[0].toLong() shl 24) or (parts[1].toLong() shl 16) or
                        (parts[2].toLong() shl 8) or parts[3].toLong()
                    val mask = (0xffffffffL shl (32 - prefix)) and 0xffffffffL
                    val network = address and mask
                    val broadcast = network or (mask.inv() and 0xffffffffL)
                    val first = network + 1
                    val last = broadcast - 1
                    if (last < first) continue
                    // Scan the full small LAN; cap very broad phone/VPN networks around this interface address.
                    val start = if (last - first + 1 <= 1024) first else maxOf(first, address - 511)
                    val end = if (last - first + 1 <= 1024) last else minOf(last, address + 512)
                    for (candidate in start..end) {
                        val target = "${(candidate shr 24) and 255}.${(candidate shr 16) and 255}.${(candidate shr 8) and 255}.${candidate and 255}"
                        if (target != ip) subnetTargets.add(target)
                        if (subnetTargets.size >= 1024) break
                    }
                }
                if (subnetTargets.size >= 1024) break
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
                    sem.withPermit { probeOne(candidate, origin(candidate) in credentialOrigins) }
                }
            }
            quickJobs.awaitAll().filterNotNull().forEach { srv ->
                found.putIfAbsent(srv.url, srv)
            }

            // Phase 2: Scan active Wi-Fi/VPN/Ethernet IPv4 ranges using their actual prefix lengths.
            val lanTargets = subnetTargets.asSequence()
                .filterNot(selfIps::contains)
                .map { "http://$it:$localPort" }
                .filterNot(found::containsKey)
                .toList()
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
