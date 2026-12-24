package app.atlas.tv.data

import android.net.Uri
import android.util.Base64
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import app.atlas.tv.AtlasApp
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** Audio-only car media tree: radio stations and live TV channel audio. */
@OptIn(UnstableApi::class)
class AutoMediaLibraryService : MediaLibraryService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var librarySession: MediaLibrarySession

    override fun onCreate() {
        super.onCreate()
        val settings = kotlinx.coroutines.runBlocking(Dispatchers.IO) { AtlasApp.instance.settings.settingsFlow.first() }
        val serverUri = Uri.parse(settings.activeBaseUrl)
        val authHeaders = if (settings.serverMode == ServerMode.EXTERNAL && settings.externalUsername.isNotBlank()) {
            val credentials = "${settings.externalUsername}:${settings.externalPassword}"
            mapOf("Authorization" to "Basic " + Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP))
        } else emptyMap()
        val httpFactory = ResolvingDataSource.Factory(
            OkHttpDataSource.Factory(AtlasApp.instance.repository.httpClient),
            ResolvingDataSource.Resolver { dataSpec: DataSpec ->
                val uri = dataSpec.uri
                if (authHeaders.isNotEmpty() && uri.host?.equals(serverUri.host, ignoreCase = true) == true && uri.port == serverUri.port) {
                    dataSpec.buildUpon().setHttpRequestHeaders(authHeaders).build()
                } else dataSpec
            }
        )
        val sourceFactory = DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory)
        player = ExoPlayer.Builder(this).setMediaSourceFactory(sourceFactory).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                .build()
            setWakeMode(C.WAKE_MODE_NETWORK)
        }
        librarySession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = librarySession

    override fun onDestroy() {
        librarySession.release()
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(
            LibraryResult.ofItem(folder(ROOT_ID, "Atlas"), params)
        )

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val items = runCatching { children(parentId) }.getOrDefault(emptyList())
                    .drop((page.coerceAtLeast(0) * pageSize.coerceAtLeast(1)))
                    .take(pageSize.coerceAtLeast(1))
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch {
                val item = runCatching { findPlayable(mediaId) }.getOrNull()
                if (item == null) future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                else future.set(LibraryResult.ofItem(item, null))
            }
            return future
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> {
            val future = SettableFuture.create<List<MediaItem>>()
            serviceScope.launch {
                val resolved = mediaItems.mapNotNull { requested ->
                    requested.takeIf { it.localConfiguration != null } ?: runCatching { findPlayable(requested.mediaId) }.getOrNull()
                }
                future.set(resolved)
            }
            return future
        }
    }

    private suspend fun children(parentId: String): List<MediaItem> = withContext(Dispatchers.IO) {
        when (parentId) {
            ROOT_ID -> listOf(folder(RADIO_ID, "Radio"), folder(TV_ID, "Live TV audio"))
            RADIO_ID -> radioItems()
            TV_ID -> tvAudioItems()
            else -> emptyList()
        }
    }

    private suspend fun radioItems(): List<MediaItem> {
        val json = AtlasApp.instance.repository.serverApiRequest("api/radio")
        val stations = JSONObject(json).optJSONArray("stations") ?: return emptyList()
        return buildList {
            for (index in 0 until stations.length()) {
                val station = stations.optJSONObject(index) ?: continue
                val id = station.optString("id")
                val title = station.optString("name").ifBlank { "Radio station" }
                val url = station.optString("url")
                if (id.isBlank() || url.isBlank() || !station.optBoolean("enabled", true)) continue
                add(playable("radio:$id", title, station.optString("genre"), url, station.optString("logo")))
            }
        }
    }

    private suspend fun tvAudioItems(): List<MediaItem> {
        val settings = AtlasApp.instance.settings.settingsFlow.first()
        val hidden = AtlasApp.instance.settings.hiddenLiveCategoriesFlow.first()
        return AtlasApp.instance.repository.getLiveChannels()
            .filter { it.cleanGroup !in hidden }
            .map { channel ->
                val url = AtlasApp.instance.repository.buildStreamUrl(
                    settings.activeBaseUrl,
                    PlaybackArgs(title = channel.name, isLive = true, liveChannelId = channel.id)
                )
                playable("tv:${channel.id}", channel.name, channel.cleanGroup, url, channel.logo)
            }
    }

    private suspend fun findPlayable(mediaId: String): MediaItem? {
        val id = mediaId.substringAfter(':', "")
        if (id.isBlank()) return null
        return when (mediaId.substringBefore(':')) {
            "radio" -> radioItems().firstOrNull { it.mediaId == mediaId }
            "tv" -> tvAudioItems().firstOrNull { it.mediaId == mediaId }
            else -> null
        }
    }

    private fun folder(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build())
        .build()

    private fun playable(id: String, title: String, subtitle: String, url: String, artwork: String): MediaItem {
        val metadata = MediaMetadata.Builder().setTitle(title).setSubtitle(subtitle)
            .setIsBrowsable(false).setIsPlayable(true)
            .apply { runCatching { setArtworkUri(Uri.parse(artwork)) } }
            .build()
        return MediaItem.Builder().setMediaId(id).setUri(url).setMediaMetadata(metadata).build()
    }

    companion object {
        private const val ROOT_ID = "atlas-root"
        private const val RADIO_ID = "atlas-radio"
        private const val TV_ID = "atlas-tv-audio"
    }
}
