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
        private val KEY_RESUME_MAP = stringPreferencesKey("resume_positions_json")
        private val KEY_CONTINUE_WATCHING = stringPreferencesKey("continue_watching_json")
        private val KEY_FAVORITE_LIVE_IDS = stringPreferencesKey("favorite_live_ids_json")
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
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

    val continueWatchingFlow: Flow<List<ContinueWatchingItem>> = context.dataStore.data.map { prefs ->
        decodeContinueWatching(prefs[KEY_CONTINUE_WATCHING])
            .sortedByDescending { it.updatedAtMs }
    }

    val favoriteLiveIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        decodeStringList(prefs[KEY_FAVORITE_LIVE_IDS]).toSet()
    }

    val recentSearchesFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        decodeStringList(prefs[KEY_RECENT_SEARCHES])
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

    suspend fun saveResumePosition(key: String, positionMs: Long, durationMs: Long) {
        if (key.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = decodeResumeMap(prefs[KEY_RESUME_MAP]).toMutableMap()
            if (positionMs < 10_000L || (durationMs > 0 && positionMs >= durationMs - 20_000L)) {
                current.remove(key)
            } else {
                current[key] = positionMs
                if (current.size > 200) {
                    val oldest = current.keys.firstOrNull()
                    if (oldest != null) current.remove(oldest)
                }
            }
            prefs[KEY_RESUME_MAP] = json.encodeToString(current)
        }
    }

    suspend fun saveContinueWatching(args: PlaybackArgs, positionMs: Long, durationMs: Long) {
        if (args.isLive || args.tmdbId <= 0 || args.title.isBlank()) return
        val key = args.resumeKey()
        if (key.isBlank()) return

        saveResumePosition(key, positionMs, durationMs)

        context.dataStore.edit { prefs ->
            val list = decodeContinueWatching(prefs[KEY_CONTINUE_WATCHING]).toMutableList()
            // Remove existing entry for the same title (or same episode)
            list.removeAll { it.tmdbId == args.tmdbId && it.mediaType == args.mediaType }

            val finished = durationMs > 0L && positionMs >= durationMs - 20_000L
            if (!finished && positionMs >= 10_000L) {
                list.add(
                    0,
                    ContinueWatchingItem(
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
                )
            }
            val trimmed = list.sortedByDescending { it.updatedAtMs }.take(24)
            prefs[KEY_CONTINUE_WATCHING] = json.encodeToString(trimmed)
        }
    }

    suspend fun removeContinueWatching(key: String) {
        if (key.isBlank()) return
        context.dataStore.edit { prefs ->
            val list = decodeContinueWatching(prefs[KEY_CONTINUE_WATCHING]).filterNot { it.key == key }
            prefs[KEY_CONTINUE_WATCHING] = json.encodeToString(list)
            val resumeMap = decodeResumeMap(prefs[KEY_RESUME_MAP]).toMutableMap()
            resumeMap.remove(key)
            prefs[KEY_RESUME_MAP] = json.encodeToString(resumeMap)
        }
    }

    suspend fun getResumePosition(key: String): Long {
        if (key.isBlank()) return 0L
        val raw = context.dataStore.data.first()[KEY_RESUME_MAP]
        return decodeResumeMap(raw)[key] ?: 0L
    }

    suspend fun clearResumePositions() {
        context.dataStore.edit {
            it.remove(KEY_RESUME_MAP)
            it.remove(KEY_CONTINUE_WATCHING)
        }
    }

    suspend fun toggleFavoriteLiveChannel(channelId: String) {
        if (channelId.isBlank()) return
        context.dataStore.edit { prefs ->
            val list = decodeStringList(prefs[KEY_FAVORITE_LIVE_IDS]).toMutableList()
            if (list.contains(channelId)) {
                list.removeAll { it == channelId }
            } else {
                list.add(0, channelId)
            }
            prefs[KEY_FAVORITE_LIVE_IDS] = json.encodeToString(list)
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.dataStore.edit { prefs ->
            val list = decodeStringList(prefs[KEY_RECENT_SEARCHES]).toMutableList()
            list.removeAll { it.equals(clean, ignoreCase = true) }
            list.add(0, clean)
            prefs[KEY_RECENT_SEARCHES] = json.encodeToString(list.take(8))
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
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

    private fun normalizeUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.isEmpty()) return "http://debian:8085"
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        return u
    }
}
