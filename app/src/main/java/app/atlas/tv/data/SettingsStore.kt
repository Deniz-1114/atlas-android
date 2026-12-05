package app.atlas.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_settings")

enum class ServerMode {
    ON_DEVICE,
    EXTERNAL
}

data class AtlasSettings(
    val serverMode: ServerMode = ServerMode.ON_DEVICE,
    val externalUrl: String = "http://debian:8085",
    val bindLan: Boolean = false,
    val localPort: Int = 8085
) {
    val activeBaseUrl: String
        get() = when (serverMode) {
            ServerMode.ON_DEVICE -> "http://127.0.0.1:$localPort"
            ServerMode.EXTERNAL -> externalUrl.trim().trimEnd('/').ifEmpty { "http://debian:8085" }
        }
}

class SettingsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_SERVER_MODE = stringPreferencesKey("server_mode")
        private val KEY_EXTERNAL_URL = stringPreferencesKey("external_url")
        private val KEY_BIND_LAN = booleanPreferencesKey("bind_lan")
        private val KEY_LOCAL_PORT = intPreferencesKey("local_port")

        private val KEY_PROFILES = stringPreferencesKey("user_profiles_json")
        private val KEY_ACTIVE_PROFILE = stringPreferencesKey("active_profile_id")
        private val KEY_OFFLINE_DOWNLOADS = stringPreferencesKey("offline_downloads_json")

        private const val BASE_RESUME_MAP = "resume_positions_json"
        private const val BASE_CONTINUE_WATCHING = "continue_watching_json"
        private const val BASE_FAVORITE_LIVE_IDS = "favorite_live_ids_json"
        private const val BASE_RECENT_SEARCHES = "recent_searches_json"

        private fun profileKey(base: String, profileId: String): Preferences.Key<String> =
            if (profileId.isBlank() || profileId == "default") {
                stringPreferencesKey(base)
            } else {
                stringPreferencesKey("${base}_$profileId")
            }
    }

    val settingsFlow: Flow<AtlasSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[KEY_SERVER_MODE] ?: ServerMode.ON_DEVICE.name
        val mode = runCatching { ServerMode.valueOf(modeName) }.getOrDefault(ServerMode.ON_DEVICE)
        AtlasSettings(
            serverMode = mode,
            externalUrl = prefs[KEY_EXTERNAL_URL] ?: "http://debian:8085",
            bindLan = prefs[KEY_BIND_LAN] ?: false,
            localPort = (prefs[KEY_LOCAL_PORT] ?: 8085).coerceIn(1024, 65535)
        )
    }

    val profilesFlow: Flow<List<UserProfile>> = context.dataStore.data.map { prefs ->
        val decoded = decodeProfiles(prefs[KEY_PROFILES])
        if (decoded.isEmpty()) listOf(UserProfile("default", "Ana Profil")) else decoded
    }

    val activeProfileIdFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
    }

    val continueWatchingFlow: Flow<List<ContinueWatchingItem>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeContinueWatching(prefs[profileKey(BASE_CONTINUE_WATCHING, pid)])
            .sortedByDescending { it.updatedAtMs }
    }

    val favoriteLiveIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeStringList(prefs[profileKey(BASE_FAVORITE_LIVE_IDS, pid)]).toSet()
    }

    val recentSearchesFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeStringList(prefs[profileKey(BASE_RECENT_SEARCHES, pid)])
    }

    val offlineDownloadsFlow: Flow<List<OfflineDownloadItem>> = context.dataStore.data.map { prefs ->
        decodeOfflineDownloads(prefs[KEY_OFFLINE_DOWNLOADS])
            .sortedByDescending { it.createdAtMs }
    }

    suspend fun getSettings(): AtlasSettings = settingsFlow.first()

    suspend fun updateServerMode(mode: ServerMode) {
        context.dataStore.edit { it[KEY_SERVER_MODE] = mode.name }
    }

    suspend fun updateExternalUrl(url: String) {
        val normalized = normalizeUrl(url)
        context.dataStore.edit { it[KEY_EXTERNAL_URL] = normalized }
    }

    suspend fun updateBindLan(bindLan: Boolean) {
        context.dataStore.edit { it[KEY_BIND_LAN] = bindLan }
    }

    suspend fun updateLocalPort(port: Int) {
        context.dataStore.edit { it[KEY_LOCAL_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun selectProfile(profileId: String) {
        val clean = profileId.trim().ifEmpty { "default" }
        context.dataStore.edit { it[KEY_ACTIVE_PROFILE] = clean }
    }

    suspend fun addProfile(name: String): UserProfile {
        val cleanName = name.trim().take(24).ifEmpty { "Profil" }
        val newId = "p_${System.currentTimeMillis()}"
        val created = UserProfile(id = newId, name = cleanName)
        context.dataStore.edit { prefs ->
            val current = decodeProfiles(prefs[KEY_PROFILES]).ifEmpty {
                listOf(UserProfile("default", "Ana Profil"))
            }.toMutableList()
            if (current.size < 6) {
                current.add(created)
                prefs[KEY_PROFILES] = json.encodeToString(current)
                prefs[KEY_ACTIVE_PROFILE] = created.id
            }
        }
        return created
    }

    suspend fun deleteProfile(profileId: String) {
        if (profileId == "default") return
        context.dataStore.edit { prefs ->
            val current = decodeProfiles(prefs[KEY_PROFILES]).ifEmpty {
                listOf(UserProfile("default", "Ana Profil"))
            }.filterNot { it.id == profileId }
            prefs[KEY_PROFILES] = json.encodeToString(current)
            if (prefs[KEY_ACTIVE_PROFILE] == profileId) {
                prefs[KEY_ACTIVE_PROFILE] = "default"
            }
            prefs.remove(profileKey(BASE_RESUME_MAP, profileId))
            prefs.remove(profileKey(BASE_CONTINUE_WATCHING, profileId))
            prefs.remove(profileKey(BASE_FAVORITE_LIVE_IDS, profileId))
            prefs.remove(profileKey(BASE_RECENT_SEARCHES, profileId))
        }
    }

    suspend fun saveResumePosition(key: String, positionMs: Long, durationMs: Long) {
        if (key.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val pKey = profileKey(BASE_RESUME_MAP, pid)
            val current = decodeResumeMap(prefs[pKey]).toMutableMap()
            if (positionMs < 10_000L || (durationMs > 0 && positionMs >= durationMs - 20_000L)) {
                current.remove(key)
            } else {
                current[key] = positionMs
                if (current.size > 200) {
                    val oldest = current.keys.firstOrNull()
                    if (oldest != null) current.remove(oldest)
                }
            }
            prefs[pKey] = json.encodeToString(current)
        }
    }

    suspend fun saveContinueWatching(args: PlaybackArgs, positionMs: Long, durationMs: Long) {
        if (args.isLive || args.tmdbId <= 0 || args.title.isBlank()) return
        val key = args.resumeKey()
        if (key.isBlank()) return

        saveResumePosition(key, positionMs, durationMs)

        var syncedItem: ContinueWatchingItem? = null
        var removedOldKey: String? = null

        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val cwKey = profileKey(BASE_CONTINUE_WATCHING, pid)
            val list = decodeContinueWatching(prefs[cwKey]).toMutableList()
            val previous = list.firstOrNull { it.tmdbId == args.tmdbId && it.mediaType == args.mediaType }
            if (previous != null && previous.key != key) {
                removedOldKey = previous.key
            }
            list.removeAll { it.tmdbId == args.tmdbId && it.mediaType == args.mediaType }

            val finished = durationMs > 0L && positionMs >= durationMs - 20_000L
            if (!finished && positionMs >= 10_000L) {
                val item = ContinueWatchingItem(
                    key = key,
                    title = args.title,
                    subtitle = args.subtitle,
                    mediaType = args.mediaType,
                    tmdbId = args.tmdbId,
                    originalTitle = args.originalTitle,
                    year = args.year,
                    season = args.season,
                    episode = args.episode,
                    totalEpisodes = args.totalEpisodes,
                    posterUrl = args.posterUrl,
                    backdropUrl = args.backdropUrl,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtMs = System.currentTimeMillis()
                )
                list.add(0, item)
                syncedItem = item
            } else {
                removedOldKey = key
            }
            val trimmed = list.sortedByDescending { it.updatedAtMs }.take(24)
            prefs[cwKey] = json.encodeToString(trimmed)
        }

        removedOldKey?.let { TvWatchNextHelper.removeWatchNext(context, it) }
        syncedItem?.let { TvWatchNextHelper.syncWatchNext(context, it) }
    }

    suspend fun removeContinueWatching(key: String) {
        if (key.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val cwKey = profileKey(BASE_CONTINUE_WATCHING, pid)
            val rKey = profileKey(BASE_RESUME_MAP, pid)
            val list = decodeContinueWatching(prefs[cwKey]).filterNot { it.key == key }
            prefs[cwKey] = json.encodeToString(list)
            val resumeMap = decodeResumeMap(prefs[rKey]).toMutableMap()
            resumeMap.remove(key)
            prefs[rKey] = json.encodeToString(resumeMap)
        }
        TvWatchNextHelper.removeWatchNext(context, key)
    }

    suspend fun getResumePosition(key: String): Long {
        if (key.isBlank()) return 0L
        val prefs = context.dataStore.data.first()
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        val raw = prefs[profileKey(BASE_RESUME_MAP, pid)]
        return decodeResumeMap(raw)[key] ?: 0L
    }

    suspend fun clearResumePositions() {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs.remove(profileKey(BASE_RESUME_MAP, pid))
            prefs.remove(profileKey(BASE_CONTINUE_WATCHING, pid))
        }
    }

    suspend fun toggleFavoriteLiveChannel(channelId: String) {
        if (channelId.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val fKey = profileKey(BASE_FAVORITE_LIVE_IDS, pid)
            val list = decodeStringList(prefs[fKey]).toMutableList()
            if (list.contains(channelId)) {
                list.removeAll { it == channelId }
            } else {
                list.add(0, channelId)
            }
            prefs[fKey] = json.encodeToString(list)
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val sKey = profileKey(BASE_RECENT_SEARCHES, pid)
            val list = decodeStringList(prefs[sKey]).toMutableList()
            list.removeAll { it.equals(clean, ignoreCase = true) }
            list.add(0, clean)
            prefs[sKey] = json.encodeToString(list.take(8))
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs.remove(profileKey(BASE_RECENT_SEARCHES, pid))
        }
    }

    suspend fun addOfflineDownload(item: OfflineDownloadItem) {
        context.dataStore.edit { prefs ->
            val list = decodeOfflineDownloads(prefs[KEY_OFFLINE_DOWNLOADS]).toMutableList()
            list.removeAll { it.id == item.id }
            list.add(0, item)
            prefs[KEY_OFFLINE_DOWNLOADS] = json.encodeToString(list.take(50))
        }
    }

    suspend fun removeOfflineDownload(id: String) {
        context.dataStore.edit { prefs ->
            val list = decodeOfflineDownloads(prefs[KEY_OFFLINE_DOWNLOADS]).filterNot { it.id == id }
            prefs[KEY_OFFLINE_DOWNLOADS] = json.encodeToString(list)
        }
    }

    private fun decodeResumeMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrDefault(emptyMap())
    }

    private fun decodeContinueWatching(raw: String?): List<ContinueWatchingItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ContinueWatchingItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeProfiles(raw: String?): List<UserProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<UserProfile>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeOfflineDownloads(raw: String?): List<OfflineDownloadItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<OfflineDownloadItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun normalizeUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.isEmpty()) return "http://debian:8085"
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        return u
    }
}
