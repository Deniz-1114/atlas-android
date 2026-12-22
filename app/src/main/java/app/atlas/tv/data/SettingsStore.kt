package app.atlas.tv.data

import android.content.Context
import android.net.Uri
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
import java.util.UUID
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import android.util.Base64

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_settings")

val HOME_SECTION_IDS = listOf("library", "trending", "popular_movies", "popular_series", "popular_anime", "top_movies", "top_series")

fun isValidLanCredentials(username: String, password: String): Boolean =
    username.trim().matches(Regex("[A-Za-z0-9._-]{1,64}")) &&
        password.length in 8..128 && password.none { it.isISOControl() }

enum class ServerMode {
    ON_DEVICE,
    EXTERNAL
}

data class AtlasSettings(
    val serverMode: ServerMode = ServerMode.EXTERNAL,
    val externalUrl: String = "http://127.0.0.1:8085",
    val bindLan: Boolean = false,
    val localPort: Int = 8085,
    val lanUsername: String = "",
    val lanPassword: String = "",
    val externalUsername: String = "",
    val externalPassword: String = "",
    val externalAdminToken: String = "",
    val themeMode: String = "dark",
    val colorPalette: String = "coral",
    val appLanguage: String = "tr"
) {
    val activeBaseUrl: String
        get() = if (serverMode == ServerMode.ON_DEVICE) "http://127.0.0.1:$localPort" else externalUrl.trim().trimEnd('/').ifEmpty { "http://127.0.0.1:8085" }

    val hasValidLanCredentials: Boolean
        get() = isValidLanCredentials(lanUsername, lanPassword)
}

class SettingsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_SERVER_MODE = stringPreferencesKey("server_mode")
        private val KEY_EXTERNAL_URL = stringPreferencesKey("external_url")
        private val KEY_BIND_LAN = booleanPreferencesKey("bind_lan")
        private val KEY_LOCAL_PORT = intPreferencesKey("local_port")
        private val KEY_HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        private val KEY_HIDDEN_LIVE_CATEGORIES = stringPreferencesKey("hidden_live_categories")
        private val KEY_LAN_USERNAME = stringPreferencesKey("lan_username")
        private val KEY_LAN_PASSWORD = stringPreferencesKey("lan_password")
        private val KEY_EXTERNAL_USERNAME = stringPreferencesKey("external_username")
        private val KEY_EXTERNAL_PASSWORD = stringPreferencesKey("external_password")
        private val KEY_EXTERNAL_ADMIN_TOKEN = stringPreferencesKey("external_admin_token")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_COLOR_PALETTE = stringPreferencesKey("color_palette")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")

        private val KEY_PROFILES = stringPreferencesKey("user_profiles_json")
        private val KEY_ACTIVE_PROFILE = stringPreferencesKey("active_profile_id")
        private val KEY_OFFLINE_DOWNLOADS = stringPreferencesKey("offline_downloads_json")

        private const val BASE_RESUME_MAP = "resume_positions_json"
        private const val BASE_CONTINUE_WATCHING = "continue_watching_json"
        private const val BASE_FAVORITE_LIVE_IDS = "favorite_live_ids_json"
        private const val BASE_RECENT_SEARCHES = "recent_searches_json"
        private const val BASE_PLAYBACK_SPEED = "playback_speed"
        private const val BASE_ASPECT_MODE = "playback_aspect_mode"
        private const val BASE_SUBTITLE_LANGUAGE = "playback_subtitle_language"
        private const val BASE_LOCAL_SUBTITLE_URI = "playback_local_subtitle_uri"
        private const val BASE_AUTO_PLAY_NEXT = "playback_auto_next"
        private const val BASE_CAPTION_SCALE = "playback_caption_scale"
        private const val BASE_CAPTION_BACKGROUND = "playback_caption_background"
        private const val BASE_CAPTION_BOTTOM_PADDING = "playback_caption_bottom_padding"
        private const val BASE_CAPTION_COLOR = "playback_caption_color"
        private const val BASE_CAPTION_OUTLINE = "playback_caption_outline"
        private const val BASE_WATCHLIST = "vod_watchlist_json"
        private const val BASE_WATCH_HISTORY = "vod_watch_history_json"
        private const val BASE_EPG_REMINDERS = "epg_reminders_json"
        private const val BASE_COLLECTIONS = "vod_collections_json"
        private const val BASE_PARENTAL_ENABLED = "profile_parental_enabled"
        private const val BASE_PARENTAL_PIN = "profile_parental_pin_hash"
        private const val BASE_ADULT_CONTENT_ALLOWED = "profile_adult_content_allowed"
        private const val BASE_MAXIMUM_AGE = "profile_maximum_age"
        private const val BASE_ALLOW_UNRATED = "profile_allow_unrated"
        private const val BASE_SOURCE_RELIABILITY = "source_reliability_json"

        private fun profileKey(base: String, profileId: String): Preferences.Key<String> =
            if (profileId.isBlank() || profileId == "default") {
                stringPreferencesKey(base)
            } else {
                stringPreferencesKey("${base}_$profileId")
            }
    }

    val settingsFlow: Flow<AtlasSettings> = context.dataStore.data.map { prefs ->
        val mode = prefs[KEY_SERVER_MODE]?.let { runCatching { ServerMode.valueOf(it) }.getOrNull() } ?: ServerMode.EXTERNAL
        AtlasSettings(
            serverMode = mode,
            externalUrl = prefs[KEY_EXTERNAL_URL] ?: "http://127.0.0.1:8085",
            bindLan = prefs[KEY_BIND_LAN] ?: false,
            localPort = (prefs[KEY_LOCAL_PORT] ?: 8085).coerceIn(1024, 65535),
            lanUsername = prefs[KEY_LAN_USERNAME].orEmpty(),
            lanPassword = prefs[KEY_LAN_PASSWORD].orEmpty(),
            externalUsername = prefs[KEY_EXTERNAL_USERNAME].orEmpty(),
            externalPassword = prefs[KEY_EXTERNAL_PASSWORD].orEmpty(),
            externalAdminToken = prefs[KEY_EXTERNAL_ADMIN_TOKEN].orEmpty(),
            themeMode = prefs[KEY_THEME_MODE]?.takeIf { it in setOf("dark", "light") } ?: "dark",
            colorPalette = prefs[KEY_COLOR_PALETTE]?.takeIf { it in setOf("coral", "ocean", "forest", "violet") } ?: "coral",
            appLanguage = prefs[KEY_APP_LANGUAGE]?.takeIf { it == "en" || it == "tr" } ?: "tr"
        )
    }

    val hiddenLiveCategoriesFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        decodeStringList(prefs[KEY_HIDDEN_LIVE_CATEGORIES]).toSet()
    }

    val homeSectionOrderFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_HOME_SECTION_ORDER]
        if (raw == null) HOME_SECTION_IDS
        else decodeStringList(raw).filter { it in HOME_SECTION_IDS }.distinct()
    }

    val profilesFlow: Flow<List<UserProfile>> = context.dataStore.data.map { prefs ->
        val decoded = decodeProfiles(prefs[KEY_PROFILES])
        if (decoded.isEmpty()) listOf(UserProfile("default", "Ana Profil")) else decoded
    }

    val activeProfileIdFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
    }

    val sourceReliabilityFlow: Flow<Map<String, SourceReliability>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeSourceReliability(prefs[profileKey(BASE_SOURCE_RELIABILITY, pid)])
    }

    val activeProfileProtectionFlow: Flow<ProfileProtection> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        ProfileProtection(
            enabled = prefs[profileKey(BASE_PARENTAL_ENABLED, pid)]?.toBooleanStrictOrNull() ?: false,
            pinConfigured = !prefs[profileKey(BASE_PARENTAL_PIN, pid)].isNullOrBlank(),
            adultContentAllowed = prefs[profileKey(BASE_ADULT_CONTENT_ALLOWED, pid)]?.toBooleanStrictOrNull() ?: false,
            maximumAge = prefs[profileKey(BASE_MAXIMUM_AGE, pid)]?.toIntOrNull()?.coerceIn(0, 18) ?: 18,
            allowUnrated = prefs[profileKey(BASE_ALLOW_UNRATED, pid)]?.toBooleanStrictOrNull() ?: true
        )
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

    val watchlistFlow: Flow<List<MediaItemSummary>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeMediaList(prefs[profileKey(BASE_WATCHLIST, pid)])
    }

    val watchHistoryFlow: Flow<List<MediaItemSummary>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeMediaList(prefs[profileKey(BASE_WATCH_HISTORY, pid)])
    }

    val collectionsFlow: Flow<List<MediaCollection>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeCollections(prefs[profileKey(BASE_COLLECTIONS, pid)])
    }

    val epgRemindersFlow: Flow<List<EPGReminder>> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        decodeEPGReminders(prefs[profileKey(BASE_EPG_REMINDERS, pid)])
            .filter { it.startUnix * 1000L > System.currentTimeMillis() }
            .sortedBy { it.startUnix }
    }

    val offlineDownloadsFlow: Flow<List<OfflineDownloadItem>> = context.dataStore.data.map { prefs ->
        decodeOfflineDownloads(prefs[KEY_OFFLINE_DOWNLOADS])
            .sortedByDescending { it.createdAtMs }
    }

    val playbackPreferencesFlow: Flow<PlaybackPreferences> = context.dataStore.data.map { prefs ->
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        playbackPreferencesFrom(prefs, pid)
    }

    suspend fun exportBackupJson(): String {
        val prefs = context.dataStore.data.first()
        val profiles = decodeProfiles(prefs[KEY_PROFILES]).ifEmpty { listOf(UserProfile("default", "Ana Profil")) }
        val data = profiles.associate { profile ->
            val id = profile.id
            id to ProfileBackup(
                resumePositions = decodeResumeMap(prefs[profileKey(BASE_RESUME_MAP, id)]),
                continueWatching = decodeContinueWatching(prefs[profileKey(BASE_CONTINUE_WATCHING, id)]),
                favoriteLiveIds = decodeStringList(prefs[profileKey(BASE_FAVORITE_LIVE_IDS, id)]),
                recentSearches = decodeStringList(prefs[profileKey(BASE_RECENT_SEARCHES, id)]),
                playbackPreferences = playbackPreferencesFrom(prefs, id).copy(localSubtitleUri = ""),
                watchlist = decodeMediaList(prefs[profileKey(BASE_WATCHLIST, id)]),
                watchHistory = decodeMediaList(prefs[profileKey(BASE_WATCH_HISTORY, id)]),
                epgReminders = decodeEPGReminders(prefs[profileKey(BASE_EPG_REMINDERS, id)]),
                collections = decodeCollections(prefs[profileKey(BASE_COLLECTIONS, id)])
            )
        }
        return json.encodeToString(
            AtlasBackup(
                exportedAtMs = System.currentTimeMillis(),
                profiles = profiles,
                activeProfileId = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default",
                profileData = data
            )
        )
    }

    /** Merge another device's exported profile backup without discarding local history or progress.
     * Lists are unioned, resume positions keep the furthest point, and imported playback choices win.
     */
    suspend fun mergeBackupJson(raw: String) {
        require(raw.length <= 8_000_000) { "Backup file is too large" }
        val incoming = runCatching { json.decodeFromString<AtlasBackup>(raw) }
            .getOrElse { throw IllegalArgumentException("Invalid Atlas backup", it) }
        require(incoming.schemaVersion == 1) { "Unsupported backup version" }
        val local = runCatching { json.decodeFromString<AtlasBackup>(exportBackupJson()) }
            .getOrElse { throw IllegalStateException("Could not read local profile data", it) }
        val mergedProfiles = (local.profiles + incoming.profiles)
            .filter { it.id.matches(Regex("[A-Za-z0-9_-]{1,64}")) }
            .distinctBy { it.id }
            .take(6)
            .toMutableList()
        if (mergedProfiles.none { it.id == "default" }) mergedProfiles.add(0, UserProfile("default", "Ana Profil"))
        val mergedData = mergedProfiles.associate { profile ->
            val mine = local.profileData[profile.id] ?: ProfileBackup()
            val theirs = incoming.profileData[profile.id] ?: mine
            val mergedCollections = (mine.collections + theirs.collections).groupBy { it.id }
                .map { (id, rows) ->
                    val newest = rows.last()
                    newest.copy(items = (rows.flatMap { it.items }).distinctBy { "${it.type}:${it.id}" }.take(500))
                }.take(100)
            profile.id to ProfileBackup(
                resumePositions = (mine.resumePositions.keys + theirs.resumePositions.keys).associateWith { key ->
                    maxOf(mine.resumePositions[key] ?: 0L, theirs.resumePositions[key] ?: 0L)
                },
                continueWatching = (theirs.continueWatching + mine.continueWatching).groupBy { it.key }
                    .map { (_, rows) -> rows.maxBy { it.updatedAtMs }.copy(positionMs = rows.maxOf { it.positionMs }) }
                    .sortedByDescending { it.updatedAtMs }.take(24),
                favoriteLiveIds = (mine.favoriteLiveIds + theirs.favoriteLiveIds).distinct().take(500),
                recentSearches = (theirs.recentSearches + mine.recentSearches).distinct().take(8),
                playbackPreferences = theirs.playbackPreferences,
                watchlist = (mine.watchlist + theirs.watchlist).distinctBy { "${it.type}:${it.id}" }.take(500),
                watchHistory = (theirs.watchHistory + mine.watchHistory).distinctBy { "${it.type}:${it.id}" }.take(500),
                epgReminders = (mine.epgReminders + theirs.epgReminders).distinctBy { it.id }.take(100),
                collections = mergedCollections
            )
        }
        val currentActive = local.activeProfileId.takeIf { id -> mergedProfiles.any { it.id == id } } ?: "default"
        restoreBackupJson(json.encodeToString(AtlasBackup(
            exportedAtMs = System.currentTimeMillis(), profiles = mergedProfiles,
            activeProfileId = currentActive, profileData = mergedData
        )))
    }

    suspend fun restoreBackupJson(raw: String) {
        require(raw.length <= 8_000_000) { "Backup file is too large" }
        val backup = runCatching { json.decodeFromString<AtlasBackup>(raw) }
            .getOrElse { throw IllegalArgumentException("Invalid Atlas backup", it) }
        require(backup.schemaVersion == 1) { "Unsupported backup version" }
        val validProfiles = backup.profiles
            .filter { it.id.matches(Regex("[A-Za-z0-9_-]{1,64}")) }
            .distinctBy { it.id }
            .take(6)
            .map { it.copy(name = it.name.trim().take(24).ifBlank { "Profil" }) }
            .toMutableList()
        if (validProfiles.none { it.id == "default" }) validProfiles.add(0, UserProfile("default", "Ana Profil"))
        val activeId = backup.activeProfileId.takeIf { id -> validProfiles.any { it.id == id } } ?: "default"
        val allowedIds = validProfiles.map { it.id }.toSet()
        val incoming = backup.profileData.filterKeys { it in allowedIds }
        val before = context.dataStore.data.first()
        decodeProfiles(before[KEY_PROFILES]).flatMap { profile ->
            decodeEPGReminders(before[profileKey(BASE_EPG_REMINDERS, profile.id)])
        }.forEach { EPGReminderScheduler.cancel(context, it.id) }

        context.dataStore.edit { prefs ->
            val oldIds = decodeProfiles(prefs[KEY_PROFILES]).map { it.id } + validProfiles.map { it.id }
            oldIds.distinct().forEach { id ->
                listOf(
                    BASE_RESUME_MAP, BASE_CONTINUE_WATCHING, BASE_FAVORITE_LIVE_IDS,
                    BASE_RECENT_SEARCHES, BASE_PLAYBACK_SPEED, BASE_ASPECT_MODE,
                    BASE_SUBTITLE_LANGUAGE, BASE_LOCAL_SUBTITLE_URI, BASE_AUTO_PLAY_NEXT, BASE_CAPTION_SCALE, BASE_CAPTION_BACKGROUND, BASE_CAPTION_BOTTOM_PADDING, BASE_CAPTION_COLOR, BASE_CAPTION_OUTLINE,
                    BASE_WATCHLIST, BASE_WATCH_HISTORY,
                    BASE_EPG_REMINDERS, BASE_COLLECTIONS
                ).forEach { base -> prefs.remove(profileKey(base, id)) }
            }
            prefs[KEY_PROFILES] = json.encodeToString(validProfiles)
            prefs[KEY_ACTIVE_PROFILE] = activeId
            incoming.forEach { (id, data) ->
                prefs[profileKey(BASE_RESUME_MAP, id)] = json.encodeToString(data.resumePositions)
                prefs[profileKey(BASE_CONTINUE_WATCHING, id)] = json.encodeToString(data.continueWatching.take(24))
                prefs[profileKey(BASE_FAVORITE_LIVE_IDS, id)] = json.encodeToString(data.favoriteLiveIds.distinct().take(500))
                prefs[profileKey(BASE_RECENT_SEARCHES, id)] = json.encodeToString(data.recentSearches.distinct().take(8))
                prefs[profileKey(BASE_PLAYBACK_SPEED, id)] = data.playbackPreferences.speed.coerceIn(0.5f, 2.0f).toString()
                prefs[profileKey(BASE_ASPECT_MODE, id)] = data.playbackPreferences.aspectMode.takeIf { it in setOf("FIT", "FILL", "STRETCH") } ?: "FIT"
                prefs[profileKey(BASE_SUBTITLE_LANGUAGE, id)] = data.playbackPreferences.subtitleLanguage.takeIf { it in setOf("tr", "en", "off") } ?: "tr"
                // Persisted document URIs may not be readable on a different device after restore.
                prefs[profileKey(BASE_LOCAL_SUBTITLE_URI, id)] = ""
                prefs[profileKey(BASE_AUTO_PLAY_NEXT, id)] = data.playbackPreferences.autoPlayNextEpisode.toString()
                prefs[profileKey(BASE_CAPTION_SCALE, id)] = data.playbackPreferences.captionScale.coerceIn(0.75f, 1.5f).toString()
                prefs[profileKey(BASE_CAPTION_BACKGROUND, id)] = data.playbackPreferences.captionBackground.takeIf { it in setOf("SHADOW", "DARK", "BOX") } ?: "SHADOW"
                prefs[profileKey(BASE_CAPTION_BOTTOM_PADDING, id)] = data.playbackPreferences.captionBottomPadding.coerceIn(0.02f, 0.25f).toString()
                prefs[profileKey(BASE_CAPTION_COLOR, id)] = data.playbackPreferences.captionColor.takeIf { it in setOf("WHITE", "YELLOW", "CYAN") } ?: "WHITE"
                prefs[profileKey(BASE_CAPTION_OUTLINE, id)] = data.playbackPreferences.captionOutline.takeIf { it in setOf("NONE", "SHADOW", "OUTLINE") } ?: "SHADOW"
                prefs[profileKey(BASE_WATCHLIST, id)] = json.encodeToString(data.watchlist.take(200))
                prefs[profileKey(BASE_WATCH_HISTORY, id)] = json.encodeToString(data.watchHistory.take(100))
                prefs[profileKey(BASE_EPG_REMINDERS, id)] = json.encodeToString(data.epgReminders.take(100))
                prefs[profileKey(BASE_COLLECTIONS, id)] = json.encodeToString(sanitizeCollections(data.collections))
            }
        }
        incoming.values.flatMap { it.epgReminders }.forEach { EPGReminderScheduler.schedule(context, it) }
    }

    suspend fun getSettings(): AtlasSettings = settingsFlow.first()

    suspend fun updateServerMode(mode: ServerMode) {
        context.dataStore.edit { it[KEY_SERVER_MODE] = mode.name }
    }

    suspend fun updateExternalUrl(url: String) {
        val normalized = normalizeUrl(url)
        context.dataStore.edit { it[KEY_EXTERNAL_URL] = normalized }
    }

    suspend fun updateExternalCredentials(username: String, password: String, adminToken: String = "") {
        require(username.length <= 128 && password.length <= 256 && adminToken.length <= 1024 &&
            username.none { it.isISOControl() } && password.none { it.isISOControl() } && adminToken.none { it.isISOControl() }) {
            "Credentials contain unsupported characters or are too long."
        }
        context.dataStore.edit { prefs ->
            prefs[KEY_EXTERNAL_USERNAME] = username.trim()
            prefs[KEY_EXTERNAL_PASSWORD] = password
            prefs[KEY_EXTERNAL_ADMIN_TOKEN] = adminToken.trim()
        }
    }

    suspend fun updateThemeMode(mode: String) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.takeIf { it in setOf("dark", "light") } ?: "dark" }
    }

    suspend fun updateColorPalette(palette: String) {
        context.dataStore.edit { it[KEY_COLOR_PALETTE] = palette.takeIf { it in setOf("coral", "ocean", "forest", "violet") } ?: "coral" }
    }

    suspend fun updateAppLanguage(language: String) {
        context.dataStore.edit { it[KEY_APP_LANGUAGE] = language.takeIf { it == "tr" || it == "en" } ?: "tr" }
    }

    suspend fun updateBindLan(bindLan: Boolean) {
        context.dataStore.edit { it[KEY_BIND_LAN] = bindLan }
    }

    suspend fun updateLocalPort(port: Int) {
        context.dataStore.edit { it[KEY_LOCAL_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setLiveCategoryHidden(category: String, hidden: Boolean) {
        val clean = category.trim().take(120)
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val categories = decodeStringList(prefs[KEY_HIDDEN_LIVE_CATEGORIES]).toMutableSet()
            if (hidden) categories.add(clean) else categories.remove(clean)
            prefs[KEY_HIDDEN_LIVE_CATEGORIES] = json.encodeToString(categories.sorted())
        }
    }

    suspend fun updateHomeSectionOrder(sectionIds: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HOME_SECTION_ORDER] = json.encodeToString(sectionIds.filter { it in HOME_SECTION_IDS }.distinct())
        }
    }

    suspend fun updateLanCredentials(username: String, password: String) {
        val cleanUsername = username.trim()
        require(isValidLanCredentials(cleanUsername, password)) {
            "Username must be 1–64 letters, numbers, dots, underscores, or hyphens; password must be 8–128 characters."
        }
        context.dataStore.edit { prefs ->
            prefs[KEY_LAN_USERNAME] = cleanUsername
            prefs[KEY_LAN_PASSWORD] = password
        }
    }

    suspend fun updatePlaybackSpeed(speed: Float) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_PLAYBACK_SPEED, pid)] = speed.coerceIn(0.5f, 2.0f).toString()
        }
    }

    suspend fun updatePlaybackAspectMode(mode: String) {
        val clean = mode.takeIf { it in setOf("FIT", "FILL", "STRETCH") } ?: "FIT"
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_ASPECT_MODE, pid)] = clean
        }
    }

    suspend fun updateSubtitleLanguage(language: String) {
        val clean = language.takeIf { it in setOf("tr", "en", "off") } ?: "tr"
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_SUBTITLE_LANGUAGE, pid)] = clean
        }
    }

    suspend fun updateLocalSubtitleUri(uri: String) {
        val prefs = context.dataStore.data.first()
        val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        val key = profileKey(BASE_LOCAL_SUBTITLE_URI, pid)
        val previousUri = prefs[key].orEmpty()
        val cleanUri = uri.take(4_000)
        context.dataStore.edit { it[key] = cleanUri }
        if (previousUri.isNotBlank() && previousUri != cleanUri) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(previousUri),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    suspend fun updateAutoPlayNextEpisode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_AUTO_PLAY_NEXT, pid)] = enabled.toString()
        }
    }

    suspend fun updateCaptionScale(scale: Float) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_CAPTION_SCALE, pid)] = scale.coerceIn(0.75f, 1.5f).toString()
        }
    }

    suspend fun updateCaptionBackground(mode: String) {
        val clean = mode.takeIf { it in setOf("SHADOW", "DARK", "BOX") } ?: "SHADOW"
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_CAPTION_BACKGROUND, pid)] = clean
        }
    }

    suspend fun updateCaptionBottomPadding(value: Float) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_CAPTION_BOTTOM_PADDING, pid)] = value.coerceIn(0.02f, 0.25f).toString()
        }
    }

    suspend fun updateCaptionColor(color: String) {
        val clean = color.takeIf { it in setOf("WHITE", "YELLOW", "CYAN") } ?: "WHITE"
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_CAPTION_COLOR, pid)] = clean
        }
    }

    suspend fun updateCaptionOutline(outline: String) {
        val clean = outline.takeIf { it in setOf("NONE", "SHADOW", "OUTLINE") } ?: "SHADOW"
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_CAPTION_OUTLINE, pid)] = clean
        }
    }

    suspend fun getProfileProtection(profileId: String): ProfileProtection {
        val prefs = context.dataStore.data.first()
        val pin = prefs[profileKey(BASE_PARENTAL_PIN, profileId)].orEmpty()
        return ProfileProtection(
            enabled = prefs[profileKey(BASE_PARENTAL_ENABLED, profileId)]?.toBooleanStrictOrNull() ?: false,
            pinConfigured = pin.isNotBlank(),
            adultContentAllowed = prefs[profileKey(BASE_ADULT_CONTENT_ALLOWED, profileId)]?.toBooleanStrictOrNull() ?: false,
            maximumAge = prefs[profileKey(BASE_MAXIMUM_AGE, profileId)]?.toIntOrNull()?.coerceIn(0, 18) ?: 18,
            allowUnrated = prefs[profileKey(BASE_ALLOW_UNRATED, profileId)]?.toBooleanStrictOrNull() ?: true
        )
    }

    suspend fun recordSourceFeedback(providerId: String, working: Boolean) {
        val key = providerId.trim().lowercase().take(120)
        if (key.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val prefKey = profileKey(BASE_SOURCE_RELIABILITY, pid)
            val feedback = decodeSourceReliability(prefs[prefKey]).toMutableMap()
            val current = feedback[key] ?: SourceReliability()
            feedback[key] = if (working) current.copy(working = (current.working + 1).coerceAtMost(9999))
                else current.copy(problems = (current.problems + 1).coerceAtMost(9999))
            prefs[prefKey] = json.encodeToString(feedback)
        }
    }

    suspend fun updateAdultContentAllowed(allowed: Boolean) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_ADULT_CONTENT_ALLOWED, pid)] = allowed.toString()
        }
    }

    suspend fun updateMaximumAge(age: Int) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_MAXIMUM_AGE, pid)] = age.coerceIn(0, 18).toString()
        }
    }

    suspend fun updateAllowUnrated(allowed: Boolean) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            prefs[profileKey(BASE_ALLOW_UNRATED, pid)] = allowed.toString()
        }
    }

    suspend fun profileSwitchRequiresPin(targetProfileId: String): Boolean {
        val prefs = context.dataStore.data.first()
        val currentId = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        if (currentId == targetProfileId) return false
        val currentEnabled = prefs[profileKey(BASE_PARENTAL_ENABLED, currentId)]?.toBooleanStrictOrNull() ?: false
        val targetEnabled = prefs[profileKey(BASE_PARENTAL_ENABLED, targetProfileId)]?.toBooleanStrictOrNull() ?: false
        return currentEnabled || targetEnabled
    }

    suspend fun verifyProfilePin(profileId: String, pin: String): Boolean {
        val stored = context.dataStore.data.first()[profileKey(BASE_PARENTAL_PIN, profileId)].orEmpty()
        return verifyPinHash(stored, pin)
    }

    suspend fun setProfileParentalPin(profileId: String, pin: String) {
        require(pin.matches(Regex("[0-9]{4,12}"))) { "PIN must contain 4–12 digits" }
        context.dataStore.edit { prefs ->
            prefs[profileKey(BASE_PARENTAL_PIN, profileId)] = createPinHash(pin)
            prefs[profileKey(BASE_PARENTAL_ENABLED, profileId)] = "true"
        }
    }

    suspend fun clearProfileParentalPin(profileId: String, pin: String) {
        require(verifyProfilePin(profileId, pin)) { "Incorrect PIN" }
        context.dataStore.edit { prefs ->
            prefs.remove(profileKey(BASE_PARENTAL_PIN, profileId))
            prefs.remove(profileKey(BASE_ADULT_CONTENT_ALLOWED, profileId))
            prefs.remove(profileKey(BASE_MAXIMUM_AGE, profileId))
            prefs.remove(profileKey(BASE_ALLOW_UNRATED, profileId))
            prefs[profileKey(BASE_PARENTAL_ENABLED, profileId)] = "false"
        }
    }

    suspend fun selectProfile(profileId: String, pin: String? = null) {
        val clean = profileId.trim().ifEmpty { "default" }
        val prefs = context.dataStore.data.first()
        val currentId = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
        if (clean != currentId) {
            val currentLocked = prefs[profileKey(BASE_PARENTAL_ENABLED, currentId)]?.toBooleanStrictOrNull() ?: false
            val targetLocked = prefs[profileKey(BASE_PARENTAL_ENABLED, clean)]?.toBooleanStrictOrNull() ?: false
            if (currentLocked || targetLocked) {
                val pinAccepted = pin != null && (
                    (currentLocked && verifyPinHash(prefs[profileKey(BASE_PARENTAL_PIN, currentId)].orEmpty(), pin)) ||
                        (targetLocked && verifyPinHash(prefs[profileKey(BASE_PARENTAL_PIN, clean)].orEmpty(), pin))
                    )
                require(pinAccepted) { "A valid profile PIN is required" }
            }
        }
        context.dataStore.edit { it[KEY_ACTIVE_PROFILE] = clean }
    }

    private fun createPinHash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    private fun verifyPinHash(stored: String, pin: String): Boolean {
        if (stored.isBlank() || !pin.matches(Regex("[0-9]{4,12}"))) return false
        val parts = stored.split(":", limit = 2)
        if (parts.size != 2) return false
        return runCatching {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = Base64.decode(parts[1], Base64.NO_WRAP)
            val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, expected.size * 8)
            val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            spec.clearPassword()
            java.security.MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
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
            }
        }
        return created
    }

    suspend fun deleteProfile(profileId: String) {
        if (profileId == "default") return
        val oldReminders = decodeEPGReminders(context.dataStore.data.first()[profileKey(BASE_EPG_REMINDERS, profileId)])
        oldReminders.forEach { EPGReminderScheduler.cancel(context, it.id) }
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
            prefs.remove(profileKey(BASE_PLAYBACK_SPEED, profileId))
            prefs.remove(profileKey(BASE_ASPECT_MODE, profileId))
            prefs.remove(profileKey(BASE_SUBTITLE_LANGUAGE, profileId))
            prefs.remove(profileKey(BASE_LOCAL_SUBTITLE_URI, profileId))
            prefs.remove(profileKey(BASE_AUTO_PLAY_NEXT, profileId))
            prefs.remove(profileKey(BASE_CAPTION_SCALE, profileId))
            prefs.remove(profileKey(BASE_CAPTION_BACKGROUND, profileId))
            prefs.remove(profileKey(BASE_CAPTION_BOTTOM_PADDING, profileId))
            prefs.remove(profileKey(BASE_CAPTION_COLOR, profileId))
            prefs.remove(profileKey(BASE_CAPTION_OUTLINE, profileId))
            prefs.remove(profileKey(BASE_WATCHLIST, profileId))
            prefs.remove(profileKey(BASE_WATCH_HISTORY, profileId))
            prefs.remove(profileKey(BASE_COLLECTIONS, profileId))
            prefs.remove(profileKey(BASE_EPG_REMINDERS, profileId))
            prefs.remove(profileKey(BASE_PARENTAL_ENABLED, profileId))
            prefs.remove(profileKey(BASE_PARENTAL_PIN, profileId))
            prefs.remove(profileKey(BASE_ADULT_CONTENT_ALLOWED, profileId))
            prefs.remove(profileKey(BASE_MAXIMUM_AGE, profileId))
            prefs.remove(profileKey(BASE_ALLOW_UNRATED, profileId))
            prefs.remove(profileKey(BASE_SOURCE_RELIABILITY, profileId))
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
        var completedItem: MediaItemSummary? = null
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
                    updatedAtMs = System.currentTimeMillis(),
                    seasonEpisodeCounts = args.seasonEpisodeCounts
                )
                list.add(0, item)
                syncedItem = item
            } else {
                removedOldKey = key
                if (finished) {
                    completedItem = MediaItemSummary(
                        id = args.tmdbId,
                        title = args.title,
                        originalTitle = args.originalTitle,
                        year = args.year,
                        type = args.mediaType,
                        posterUrl = args.posterUrl,
                        backdropUrl = args.backdropUrl
                    )
                }
            }
            val trimmed = list.sortedByDescending { it.updatedAtMs }.take(24)
            prefs[cwKey] = json.encodeToString(trimmed)
        }

        removedOldKey?.let { TvWatchNextHelper.removeWatchNext(context, it) }
        syncedItem?.let { TvWatchNextHelper.syncWatchNext(context, it) }
        completedItem?.let { markWatched(it) }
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

    suspend fun addEPGReminder(reminder: EPGReminder) {
        if (reminder.id.isBlank() || reminder.startUnix * 1000L <= System.currentTimeMillis()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_EPG_REMINDERS, pid)
            val list = decodeEPGReminders(prefs[key]).toMutableList()
            list.removeAll { it.id == reminder.id }
            list.add(reminder)
            prefs[key] = json.encodeToString(list.sortedBy { it.startUnix }.take(100))
        }
        EPGReminderScheduler.schedule(context, reminder)
    }

    suspend fun removeEPGReminder(reminderId: String) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_EPG_REMINDERS, pid)
            prefs[key] = json.encodeToString(decodeEPGReminders(prefs[key]).filterNot { it.id == reminderId })
        }
        EPGReminderScheduler.cancel(context, reminderId)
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

    suspend fun toggleWatchlist(item: MediaItemSummary) {
        if (item.id <= 0 || item.title.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_WATCHLIST, pid)
            val list = decodeMediaList(prefs[key]).toMutableList()
            val wasSaved = list.removeAll { it.id == item.id && it.type == item.type }
            if (!wasSaved) list.add(0, item)
            prefs[key] = json.encodeToString(list.take(200))
        }
    }

    suspend fun removeFromWatchlist(item: MediaItemSummary) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_WATCHLIST, pid)
            val list = decodeMediaList(prefs[key]).filterNot { it.id == item.id && it.type == item.type }
            prefs[key] = json.encodeToString(list)
        }
    }

    suspend fun markWatched(item: MediaItemSummary) {
        if (item.id <= 0 || item.title.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_WATCH_HISTORY, pid)
            val list = decodeMediaList(prefs[key]).toMutableList()
            list.removeAll { it.id == item.id && it.type == item.type }
            list.add(0, item)
            prefs[key] = json.encodeToString(list.take(100))
        }
    }

    suspend fun removeFromWatchHistory(item: MediaItemSummary) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_WATCH_HISTORY, pid)
            val list = decodeMediaList(prefs[key]).filterNot { it.id == item.id && it.type == item.type }
            prefs[key] = json.encodeToString(list)
        }
    }

    suspend fun createCollection(name: String): MediaCollection {
        val cleanName = name.trim().take(32)
        require(cleanName.isNotBlank()) { "Collection name is required" }
        val newCollection = MediaCollection(id = UUID.randomUUID().toString(), name = cleanName)
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_COLLECTIONS, pid)
            val current = decodeCollections(prefs[key])
            require(current.size < 30) { "You can create up to 30 collections" }
            require(current.none { it.name.equals(cleanName, ignoreCase = true) }) { "A collection with that name already exists" }
            prefs[key] = json.encodeToString((current + newCollection).take(30))
        }
        return newCollection
    }

    suspend fun deleteCollection(collectionId: String) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_COLLECTIONS, pid)
            prefs[key] = json.encodeToString(decodeCollections(prefs[key]).filterNot { it.id == collectionId })
        }
    }

    suspend fun addItemToCollection(collectionId: String, item: MediaItemSummary) {
        if (item.id <= 0 || item.title.isBlank()) return
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_COLLECTIONS, pid)
            val collections = decodeCollections(prefs[key]).map { collection ->
                if (collection.id != collectionId || collection.items.any { it.id == item.id && it.type == item.type }) collection
                else collection.copy(items = (listOf(item) + collection.items).take(500))
            }
            prefs[key] = json.encodeToString(collections)
        }
    }

    suspend fun removeItemFromCollection(collectionId: String, item: MediaItemSummary) {
        context.dataStore.edit { prefs ->
            val pid = prefs[KEY_ACTIVE_PROFILE]?.takeIf { it.isNotBlank() } ?: "default"
            val key = profileKey(BASE_COLLECTIONS, pid)
            val collections = decodeCollections(prefs[key]).map { collection ->
                if (collection.id != collectionId) collection
                else collection.copy(items = collection.items.filterNot { it.id == item.id && it.type == item.type })
            }
            prefs[key] = json.encodeToString(collections)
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

    private fun playbackPreferencesFrom(prefs: Preferences, profileId: String): PlaybackPreferences = PlaybackPreferences(
        speed = prefs[profileKey(BASE_PLAYBACK_SPEED, profileId)]?.toFloatOrNull()?.coerceIn(0.5f, 2.0f) ?: 1.0f,
        aspectMode = prefs[profileKey(BASE_ASPECT_MODE, profileId)]?.takeIf { it in setOf("FIT", "FILL", "STRETCH") } ?: "FIT",
        subtitleLanguage = prefs[profileKey(BASE_SUBTITLE_LANGUAGE, profileId)]?.takeIf { it in setOf("tr", "en", "off") } ?: "tr",
        autoPlayNextEpisode = prefs[profileKey(BASE_AUTO_PLAY_NEXT, profileId)]?.toBooleanStrictOrNull() ?: true,
        localSubtitleUri = prefs[profileKey(BASE_LOCAL_SUBTITLE_URI, profileId)].orEmpty(),
        captionScale = prefs[profileKey(BASE_CAPTION_SCALE, profileId)]?.toFloatOrNull()?.coerceIn(0.75f, 1.5f) ?: 1.0f,
        captionBackground = prefs[profileKey(BASE_CAPTION_BACKGROUND, profileId)]?.takeIf { it in setOf("SHADOW", "DARK", "BOX") } ?: "SHADOW",
        captionBottomPadding = prefs[profileKey(BASE_CAPTION_BOTTOM_PADDING, profileId)]?.toFloatOrNull()?.coerceIn(0.02f, 0.25f) ?: 0.08f,
        captionColor = prefs[profileKey(BASE_CAPTION_COLOR, profileId)]?.takeIf { it in setOf("WHITE", "YELLOW", "CYAN") } ?: "WHITE",
        captionOutline = prefs[profileKey(BASE_CAPTION_OUTLINE, profileId)]?.takeIf { it in setOf("NONE", "SHADOW", "OUTLINE") } ?: "SHADOW"
    )

    private fun decodeSourceReliability(raw: String?): Map<String, SourceReliability> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, SourceReliability>>(raw) }.getOrDefault(emptyMap())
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

    private fun decodeEPGReminders(raw: String?): List<EPGReminder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<EPGReminder>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeMediaList(raw: String?): List<MediaItemSummary> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<MediaItemSummary>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeCollections(raw: String?): List<MediaCollection> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<MediaCollection>>(raw) }.getOrDefault(emptyList())
    }

    private fun sanitizeCollections(collections: List<MediaCollection>): List<MediaCollection> =
        collections.asSequence()
            .filter { it.id.matches(Regex("[A-Za-z0-9_-]{1,64}")) && it.name.isNotBlank() }
            .distinctBy { it.id }
            .map { collection ->
                collection.copy(
                    name = collection.name.trim().take(32),
                    items = collection.items.distinctBy { "${it.type}:${it.id}" }.take(500)
                )
            }
            .distinctBy { it.name.lowercase() }
            .take(30)
            .toList()

    private fun decodeOfflineDownloads(raw: String?): List<OfflineDownloadItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<OfflineDownloadItem>>(raw) }.getOrDefault(emptyList())
    }

    private fun normalizeUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.isEmpty()) return "http://127.0.0.1:8085"
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        return u
    }
}
