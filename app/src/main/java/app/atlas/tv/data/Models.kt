package app.atlas.tv.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class MediaItemSummary(
    val id: Int = 0,
    val title: String = "",
    @SerialName("original_title") val originalTitle: String = "",
    val year: String = "",
    val type: String = "movie", // "movie", "series", "anime"
    @SerialName("poster_url") val posterUrl: String = "",
    @SerialName("backdrop_url") val backdropUrl: String = "",
    val overview: String = "",
    val rating: Double = 0.0,
    val genres: List<String> = emptyList(),
    @SerialName("is_adult") val isAdult: Boolean? = null
) {
    fun toLibraryItem(): LibraryItem = LibraryItem(
        id = "$type:$id",
        tmdbId = id,
        title = title,
        originalTitle = originalTitle,
        year = year,
        type = type,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        overview = overview
    )
}

@Serializable
data class TMDBHomeResponse(
    val hero: MediaItemSummary? = null,
    val trending: List<MediaItemSummary> = emptyList(),
    @SerialName("popular_movies") val popularMovies: List<MediaItemSummary> = emptyList(),
    @SerialName("popular_series") val popularSeries: List<MediaItemSummary> = emptyList(),
    @SerialName("popular_anime") val popularAnime: List<MediaItemSummary> = emptyList(),
    @SerialName("top_rated_movies") val topRatedMovies: List<MediaItemSummary> = emptyList(),
    @SerialName("top_rated_series") val topRatedSeries: List<MediaItemSummary> = emptyList()
)

@Serializable
data class TMDBSeason(
    val id: Int = 0,
    @SerialName("season_number") val seasonNumber: Int = 1,
    val name: String = "",
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("air_date") val airDate: String = "",
    @SerialName("poster_path") val posterPath: String = "",
    val overview: String = ""
)

@Immutable
@Serializable
data class TMDBEpisode(
    val id: Int = 0,
    @SerialName("episode_number") val episodeNumber: Int = 1,
    @SerialName("season_number") val seasonNumber: Int = 1,
    val name: String = "",
    val overview: String = "",
    @SerialName("air_date") val airDate: String = "",
    @SerialName("still_path") val stillPath: String = "",
    @SerialName("vote_average") val voteAverage: Double = 0.0
) {
    val stillUrl: String
        get() = if (stillPath.startsWith("http")) stillPath
        else if (stillPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$stillPath"
        else ""
}

@Immutable
@Serializable
data class CastMember(
    val id: Int = 0,
    val name: String = "",
    val character: String = "",
    @SerialName("profile_url") val profileUrl: String = ""
)

@Serializable
data class TMDBFullDetails(
    val id: Int = 0,
    val type: String = "movie",
    val title: String = "",
    @SerialName("original_title") val originalTitle: String = "",
    val year: String = "",
    val runtime: Int = 0,
    val rating: Double = 0.0,
    val overview: String = "",
    @SerialName("is_adult") val isAdult: Boolean? = null,
    @SerialName("content_rating") val contentRating: String = "",
    @SerialName("poster_url") val posterUrl: String = "",
    @SerialName("backdrop_url") val backdropUrl: String = "",
    val genres: List<String> = emptyList(),
    @SerialName("trailer_key") val trailerKey: String = "",
    val director: String = "",
    val cast: List<CastMember> = emptyList(),
    val seasons: List<TMDBSeason> = emptyList(),
    val episodes: List<TMDBEpisode> = emptyList(),
    val recommendations: List<MediaItemSummary> = emptyList()
)

@Serializable
data class DiscoverCatalogResponse(
    val page: Int = 1,
    val items: List<MediaItemSummary> = emptyList()
)

@Serializable
data class PersonCreditsResponse(
    @SerialName("person_id") val personId: Int = 0,
    val items: List<MediaItemSummary> = emptyList()
)

@Serializable
data class SeasonEpisodesResponse(
    @SerialName("tmdb_id") val tmdbId: Int = 0,
    val season: Int = 1,
    val episodes: List<TMDBEpisode> = emptyList()
)

@Serializable
data class DiscoveredSource(
    @SerialName("provider_id") val providerId: String = "",
    @SerialName("provider_name") val providerName: String = "",
    val quality: String = "",
    val format: String = "",
    val title: String = "",
    @SerialName("audio_type") val audioType: String = "",
    @SerialName("audio_label") val audioLabel: String = "",
    @SerialName("has_subtitles") val hasSubtitles: Boolean = false,
    @SerialName("available_qualities") val availableQualities: List<String> = emptyList()
)

@Serializable
data class SourcesResponse(
    val status: String = "",
    val sources: List<DiscoveredSource> = emptyList()
)

@Immutable
@Serializable
data class LibraryItem(
    val id: String = "",
    @SerialName("tmdb_id") val tmdbId: Int = 0,
    val title: String = "",
    @SerialName("original_title") val originalTitle: String = "",
    val year: String = "",
    val type: String = "movie",
    @SerialName("poster_url") val posterUrl: String = "",
    @SerialName("backdrop_url") val backdropUrl: String = "",
    val overview: String = "",
    @SerialName("selected_provider") val selectedProvider: String = ""
) {
    fun toSummary(): MediaItemSummary = MediaItemSummary(
        id = tmdbId,
        title = title,
        originalTitle = originalTitle,
        year = year,
        type = type,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        overview = overview
    )
}

@Immutable
@Serializable
data class LiveChannel(
    val id: String = "",
    val key: String = "",
    val name: String = "",
    val group: String = "",
    @SerialName("clean_group") val cleanGroup: String = "",
    val logo: String = "",
    val lang: String = "",
    @SerialName("is_sport") val isSport: Boolean = false,
    @SerialName("has_kool") val hasKool: Boolean = false
)

@Serializable
data class LiveChannelsResponse(
    val status: String = "",
    val count: Int = 0,
    val channels: List<LiveChannel> = emptyList()
)

@Immutable
@Serializable
data class EPGProgramme(
    @SerialName("channel_key") val channelKey: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("start_unix") val startUnix: Long = 0L,
    @SerialName("stop_unix") val stopUnix: Long = 0L,
    @SerialName("start_iso") val startIso: String = "",
    @SerialName("stop_iso") val stopIso: String = ""
)

@Immutable
@Serializable
data class ChannelNowNext(
    @SerialName("channel_id") val channelId: String = "",
    @SerialName("channel_key") val channelKey: String = "",
    val now: EPGProgramme? = null,
    val next: EPGProgramme? = null
)

@Serializable
data class EPGReminder(
    val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val programmeTitle: String = "",
    val description: String = "",
    val startUnix: Long = 0L
)

@Serializable
data class LiveEPGResponse(
    val status: String = "",
    val count: Int = 0,
    val items: List<ChannelNowNext> = emptyList()
)

@Serializable
data class EPGChannelSchedule(
    @SerialName("channel_id") val channelId: String = "",
    @SerialName("channel_key") val channelKey: String = "",
    @SerialName("channel_name") val channelName: String = "",
    val group: String = "",
    val logo: String = "",
    val programmes: List<EPGProgramme> = emptyList()
)

@Serializable
data class LiveGuideResponse(
    val status: String = "",
    val count: Int = 0,
    val channels: List<EPGChannelSchedule> = emptyList()
)

@Immutable
@Serializable
data class LiveSourceInfo(
    val index: Int = 0,
    val name: String = "",
    val title: String = "",
    val quality: String = "",
    val format: String = "",
    val alive: Boolean = false
)

@Serializable
data class LiveSourcesResponse(
    val status: String = "",
    val sources: List<LiveSourceInfo> = emptyList()
)

@Serializable
data class ServerHealth(
    val status: String = "",
    @SerialName("provider_count") val providerCount: Int = 0,
    @SerialName("library_count") val libraryCount: Int = 0,
    @SerialName("live_channels_count") val liveChannelsCount: Int = 0,
    @SerialName("epg_url") val epgUrl: String = "",
    val lan: LanInfo? = null
)

@Serializable
data class LanInfo(
    @SerialName("primary_ip") val primaryIp: String = "",
    @SerialName("primary_url") val primaryUrl: String = "",
    @SerialName("all_ips") val allIps: List<String> = emptyList()
)

@Immutable
@Serializable
data class PlaybackPreferences(
    val speed: Float = 1.0f,
    val aspectMode: String = "FIT",
    val subtitleLanguage: String = "tr",
    val autoPlayNextEpisode: Boolean = true,
    val localSubtitleUri: String = "",
    val captionScale: Float = 1.0f,
    val captionBackground: String = "SHADOW",
    val captionBottomPadding: Float = 0.08f,
    val captionColor: String = "WHITE",
    val captionOutline: String = "SHADOW"
)

@Immutable
data class PlaybackArgs(
    val title: String,
    val subtitle: String = "",
    val isLive: Boolean = false,
    val liveChannelId: String = "",
    val mediaType: String = "movie",
    val tmdbId: Int = 0,
    val originalTitle: String = "",
    val year: String = "",
    val season: Int = 1,
    val episode: Int = 1,
    val totalEpisodes: Int = 1,
    val provider: String = "",
    val audio: String = "",
    val quality: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val localFilePath: String = "",
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap()
) {
    fun resumeKey(): String = if (isLive) "" else "$mediaType:$tmdbId:s${season}e${episode}"

    fun nextEpisode(): PlaybackArgs? {
        if (isLive || mediaType == "movie") return null
        val currentSeasonCount = (seasonEpisodeCounts[season] ?: totalEpisodes).coerceAtLeast(0)
        if (episode < currentSeasonCount) {
            val next = episode + 1
            return copy(episode = next, subtitle = "S$season • E$next")
        }
        val nextSeason = seasonEpisodeCounts.keys.asSequence().filter { it > season }.minOrNull() ?: return null
        val nextSeasonCount = seasonEpisodeCounts[nextSeason]?.coerceAtLeast(0) ?: 0
        if (nextSeasonCount <= 0) return null
        return copy(
            season = nextSeason,
            episode = 1,
            totalEpisodes = nextSeasonCount,
            subtitle = "S$nextSeason • E1"
        )
    }
}

@Immutable
@Serializable
data class ContinueWatchingItem(
    val key: String = "",
    val title: String = "",
    val subtitle: String = "",
    val mediaType: String = "movie",
    val tmdbId: Int = 0,
    val originalTitle: String = "",
    val year: String = "",
    val season: Int = 1,
    val episode: Int = 1,
    val totalEpisodes: Int = 1,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap()
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingMinutes: Int
        get() = if (durationMs > positionMs) ((durationMs - positionMs) / 60_000L).toInt().coerceAtLeast(1) else 0

    fun toPlaybackArgs(): PlaybackArgs = PlaybackArgs(
        title = title,
        subtitle = subtitle,
        isLive = false,
        mediaType = mediaType,
        tmdbId = tmdbId,
        originalTitle = originalTitle,
        year = year,
        season = season,
        episode = episode,
        totalEpisodes = totalEpisodes,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        seasonEpisodeCounts = seasonEpisodeCounts
    )

    fun toMediaSummary(): MediaItemSummary = MediaItemSummary(
        id = tmdbId,
        title = title,
        originalTitle = originalTitle,
        year = year,
        type = mediaType,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl
    )
}

@Immutable
data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val releaseNotes: String
)

@Immutable
data class DiscoveredServer(
    val url: String,
    val health: ServerHealth
)

@Immutable
@Serializable
data class UserProfile(
    val id: String = "default",
    val name: String = "Ana Profil"
)

@Serializable
data class SourceReliability(
    val working: Int = 0,
    val problems: Int = 0
)

@Serializable
data class ProfileProtection(
    val enabled: Boolean = false,
    val pinConfigured: Boolean = false,
    val adultContentAllowed: Boolean = false,
    val maximumAge: Int = 18,
    val allowUnrated: Boolean = true
) {
    fun allowsRating(value: String?): Boolean {
        if (!enabled) return true
        val rating = value?.trim()?.uppercase().orEmpty()
        if (rating.isBlank()) return allowUnrated
        val age = when (rating) {
            "G", "TV-Y", "TV-G" -> 0
            "TV-Y7" -> 7
            "PG", "TV-PG" -> 10
            "PG-13", "TV-14" -> 13
            "R", "TV-MA" -> 17
            "NC-17", "X" -> 18
            else -> return allowUnrated
        }
        return age <= maximumAge
    }
}

@Serializable
data class MediaCollection(
    val id: String = "",
    val name: String = "",
    val items: List<MediaItemSummary> = emptyList()
)

@Serializable
data class ProfileBackup(
    val resumePositions: Map<String, Long> = emptyMap(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val favoriteLiveIds: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val playbackPreferences: PlaybackPreferences = PlaybackPreferences(),
    val watchlist: List<MediaItemSummary> = emptyList(),
    val watchHistory: List<MediaItemSummary> = emptyList(),
    val epgReminders: List<EPGReminder> = emptyList(),
    val collections: List<MediaCollection> = emptyList()
)

@Serializable
data class AtlasBackup(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = 0L,
    val profiles: List<UserProfile> = emptyList(),
    val activeProfileId: String = "default",
    val profileData: Map<String, ProfileBackup> = emptyMap()
)

@Immutable
@Serializable
data class OfflineDownloadItem(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val mediaType: String = "movie",
    val tmdbId: Int = 0,
    val season: Int = 1,
    val episode: Int = 1,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val filePath: String = "",
    val downloadId: Long = -1L,
    val createdAtMs: Long = 0L
) {
    fun toPlaybackArgs(): PlaybackArgs = PlaybackArgs(
        title = title,
        subtitle = subtitle,
        isLive = false,
        mediaType = mediaType,
        tmdbId = tmdbId,
        season = season,
        episode = episode,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        localFilePath = filePath
    )
}
