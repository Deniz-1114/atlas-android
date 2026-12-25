package app.atlas.tv.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.util.TypedValue
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import app.atlas.tv.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import app.atlas.tv.data.ChannelNowNext
import app.atlas.tv.data.LiveChannel
import app.atlas.tv.ui.components.LiveChannelPicker
import app.atlas.tv.ui.components.LiveChannelPickerState
import app.atlas.tv.ui.components.LivePickerIndex
import app.atlas.tv.ui.components.toPlaybackArgs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.DiscoveredSource
import app.atlas.tv.data.LiveSourceInfo
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.PlaybackPreferences
import app.atlas.tv.ui.components.TvDialogOptionRow
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private data class EmbeddedTrackItem(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean
)

private enum class AspectRatioMode(val label: String, val resizeMode: Int) {
    FIT("Sığdır", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Doldur", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("16:9", AspectRatioFrameLayout.RESIZE_MODE_FILL)
}

private val SPEED_OPTIONS = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)

private fun sourceReliabilityScore(feedback: app.atlas.tv.data.SourceReliability?): Double =
    feedback?.let { (it.working + 1.0) / (it.working + it.problems + 2.0) } ?: 0.5

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    initialArgs: PlaybackArgs,
    liveChannelQueue: List<PlaybackArgs> = emptyList(),
    isTv: Boolean = false,
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    onPlaybackStateForPip: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val playbackPreferences by app.settings.playbackPreferencesFlow.collectAsState(initial = PlaybackPreferences())
    val sourceReliability by app.settings.sourceReliabilityFlow.collectAsState(initial = emptyMap())
    var sourceSuccessRecorded by remember { mutableStateOf(false) }

    var currentArgs by remember { mutableStateOf(initialArgs) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var lastManualSeekAtMs by remember { mutableLongStateOf(0L) }
    var osdInteractionNonce by remember { mutableIntStateOf(0) }

    var aspectMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var introSkippedThisEpisode by remember { mutableStateOf(false) }

    // Live TV auto-reconnect & automatic fallback state
    var liveAutoRetryCount by remember { mutableIntStateOf(0) }
    var triedLiveProviders by remember { mutableStateOf(setOf<String>()) }
    var liveStatusBanner by remember { mutableStateOf<String?>(null) }

    // Embedded HLS/Media tracks + VOD/Live Source & Subtitle dialogs
    var audioTracks by remember { mutableStateOf<List<EmbeddedTrackItem>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<EmbeddedTrackItem>>(emptyList()) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showSubtitlesDialog by remember { mutableStateOf(false) }
    // TV channel picker (Groups -> Channels / Search), live playback only
    var showChannelPicker by remember { mutableStateOf(false) }
    val channelPickerState = remember { LiveChannelPickerState() }
    var liveChannelsAll by remember { mutableStateOf<List<LiveChannel>?>(null) }
    var liveChannelsFailed by remember { mutableStateOf(false) }
    var liveEpg by remember { mutableStateOf<Map<String, ChannelNowNext>>(emptyMap()) }
    val hiddenLiveGroups by app.settings.hiddenLiveCategoriesFlow.collectAsState(initial = emptySet())
    val pickerIndex = remember(liveChannelsAll, hiddenLiveGroups) {
        LivePickerIndex(liveChannelsAll.orEmpty(), hiddenLiveGroups)
    }
    val pickerQueue = remember(pickerIndex, liveEpg) { pickerIndex.visible.map { it.toPlaybackArgs(liveEpg) } }
    val playerRootFocus = remember { FocusRequester() }
    var availableSources by remember { mutableStateOf<List<DiscoveredSource>>(emptyList()) }
    var availableLiveSources by remember { mutableStateOf<List<LiveSourceInfo>>(emptyList()) }
    var loadingSources by remember { mutableStateOf(false) }
    var selectedSubLang by remember { mutableStateOf("tr") }
    var autoPlayNextEpisode by remember { mutableStateOf(true) }
    val autoPlayNextEpisodeState by rememberUpdatedState(autoPlayNextEpisode)
    var showNextCountdown by remember { mutableStateOf(false) }
    var nextCountdownSec by remember { mutableIntStateOf(5) }
    val playPauseFocus = remember { FocusRequester() }
    val nextNowFocus = remember { FocusRequester() }

    LaunchedEffect(playbackPreferences) {
        playbackSpeed = playbackPreferences.speed
        aspectMode = AspectRatioMode.entries.firstOrNull { it.name == playbackPreferences.aspectMode } ?: AspectRatioMode.FIT
        selectedSubLang = playbackPreferences.subtitleLanguage
        autoPlayNextEpisode = playbackPreferences.autoPlayNextEpisode
        if (!autoPlayNextEpisode) showNextCountdown = false
    }

    LaunchedEffect(currentArgs.tmdbId, currentArgs.mediaType) {
        if (currentArgs.tmdbId > 0 && currentArgs.mediaType != "movie" && currentArgs.seasonEpisodeCounts.isEmpty()) {
            val details = runCatching { app.repository.getDetails(currentArgs.mediaType, currentArgs.tmdbId) }.getOrNull()
            val counts = details?.seasons.orEmpty().associate { it.seasonNumber to it.episodeCount }.filterValues { it > 0 }
            if (counts.isNotEmpty()) {
                currentArgs = currentArgs.copy(
                    totalEpisodes = counts[currentArgs.season] ?: currentArgs.totalEpisodes,
                    seasonEpisodeCounts = counts
                )
            }
        }
    }

    LaunchedEffect(isPlaying) {
        onPlaybackStateForPip(isPlaying)
    }

    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            showControls = false
            showSourcesDialog = false
            showSubtitlesDialog = false
        }
    }

    fun playNextEpisodeNow() {
        val nextArgs = currentArgs.nextEpisode() ?: run {
            showNextCountdown = false
            return
        }
        showNextCountdown = false
        introSkippedThisEpisode = false
        currentArgs = nextArgs
    }

    fun openChannelPicker() {
        channelPickerState.open(pickerIndex, currentArgs.liveChannelId)
        showControls = false
        showChannelPicker = true
    }

    fun closeChannelPicker() {
        showChannelPicker = false
        runCatching { playerRootFocus.requestFocus() }
    }

    fun playPickedChannel(channel: LiveChannel) {
        availableLiveSources = emptyList()
        liveAutoRetryCount = 0
        triedLiveProviders = emptySet()
        liveStatusBanner = null
        currentArgs = channel.toPlaybackArgs(liveEpg)
        closeChannelPicker()
        showControls = true
        reloadNonce++
    }

    fun zapLiveChannel(delta: Int) {
        if (!currentArgs.isLive) return
        // Channels picked from the picker may sit outside the Live tab queue; zap the full list then.
        val inQueue = liveChannelQueue.any { it.liveChannelId == currentArgs.liveChannelId }
        val queue = if (!inQueue && pickerQueue.size > 1) pickerQueue else liveChannelQueue
        if (queue.size <= 1) return
        val idx = queue.indexOfFirst { it.liveChannelId == currentArgs.liveChannelId }
        val nextIdx = if (idx < 0) 0 else (idx + delta + queue.size) % queue.size
        availableLiveSources = emptyList()
        liveAutoRetryCount = 0
        triedLiveProviders = emptySet()
        liveStatusBanner = null
        currentArgs = queue[nextIdx]
        showControls = true
        reloadNonce++
    }

    BackHandler(enabled = showChannelPicker || showControls || showSourcesDialog || showSubtitlesDialog || showNextCountdown) {
        when {
            showChannelPicker -> closeChannelPicker()
            showNextCountdown -> showNextCountdown = false
            showSourcesDialog -> showSourcesDialog = false
            showSubtitlesDialog -> showSubtitlesDialog = false
            showControls -> showControls = false
        }
    }

    fun openSourceSwitcher() {
        showSourcesDialog = true
        if (currentArgs.isLive) {
            if (availableLiveSources.isEmpty() && !loadingSources) {
                scope.launch {
                    loadingSources = true
                    availableLiveSources = runCatching {
                        app.repository.discoverLiveSources(currentArgs.liveChannelId)
                    }.getOrDefault(emptyList())
                    loadingSources = false
                }
            }
        } else if (availableSources.isEmpty() && !loadingSources) {
            scope.launch {
                loadingSources = true
                availableSources = runCatching {
                    app.repository.discoverSources(
                        currentArgs.mediaType,
                        currentArgs.tmdbId,
                        currentArgs.title,
                        currentArgs.originalTitle,
                        currentArgs.year,
                        currentArgs.season,
                        currentArgs.episode
                    )
                }.getOrDefault(emptyList())
                loadingSources = false
            }
        }
    }

    val dataSourceFactory = remember {
        OkHttpDataSource.Factory(app.repository.httpClient)
            .setUserAgent("AtlasPlayer/1.0 (Android)")
    }

    val exoPlayer = remember {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                20_000,
                50_000,
                3_500,
                6_000
            )
            .build()
        val liveSpeedControl = DefaultLivePlaybackSpeedControl.Builder()
            .setFallbackMinPlaybackSpeed(1.0f)
            .setFallbackMaxPlaybackSpeed(1.0f)
            .build()

        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setLivePlaybackSpeedControl(liveSpeedControl)
            .build().apply {
                val attrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.CONTENT_TYPE_MOVIE)
                    .build()
                setAudioAttributes(attrs, true)
                setWakeMode(C.WAKE_MODE_NETWORK)
                playWhenReady = true
            }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && (context as? Activity)?.isInPictureInPictureMode != true) {
                // Car host hides parked-app activities when driving restrictions engage.
                // Never leave movie/live video playing behind the car's blocking UI.
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun buildLocalSubtitleConfiguration(): MediaItem.SubtitleConfiguration? {
        val rawUri = playbackPreferences.localSubtitleUri
        if (rawUri.isBlank()) return null
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return null
        val contentType = runCatching { context.contentResolver.getType(uri).orEmpty().lowercase() }.getOrDefault("")
        val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mimeType = when {
            extension == "srt" || contentType.contains("subrip") -> MimeTypes.APPLICATION_SUBRIP
            extension == "vtt" || contentType.contains("vtt") -> MimeTypes.TEXT_VTT
            else -> return null
        }
        return MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLanguage(selectedSubLang.takeIf { it != "off" } ?: "und")
            .setLabel("Yerel altyazı")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }

    val subtitleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch {
                app.settings.saveResumePosition(currentArgs.resumeKey(), exoPlayer.currentPosition, exoPlayer.duration)
                app.settings.updateLocalSubtitleUri(uri.toString())
                app.settings.updateSubtitleLanguage("tr")
            }
        }
    }

    fun seekToTarget(targetMs: Long) {
        val maxDur = durationMs.coerceAtLeast(exoPlayer.duration.coerceAtLeast(0L))
        val clamped = if (maxDur > 0L) targetMs.coerceIn(0L, maxDur) else targetMs.coerceAtLeast(0L)
        positionMs = clamped
        lastManualSeekAtMs = System.currentTimeMillis()
        exoPlayer.seekTo(clamped)
        osdInteractionNonce++
    }

    fun handleLivePlaybackFailure(reason: String) {
        currentArgs.provider.trim().takeIf { it.isNotBlank() }?.let { provider ->
            scope.launch { app.settings.recordSourceFeedback(provider, working = false) }
        }
        if (!currentArgs.isLive) {
            isBuffering = false
            errorMsg = reason
            return
        }
        scope.launch {
            if (liveAutoRetryCount < 1) {
                liveAutoRetryCount++
                liveStatusBanner = "Bağlantı yenileniyor..."
                delay(1200)
                reloadNonce++
                return@launch
            }
            val currentProv = currentArgs.provider.trim()
            val updatedTried = if (currentProv.isNotBlank()) triedLiveProviders + currentProv.lowercase() else triedLiveProviders
            triedLiveProviders = updatedTried
            if (updatedTried.size <= 3) {
                liveStatusBanner = "Alternatif kaynak aranıyor..."
                val sources = availableLiveSources.ifEmpty {
                    runCatching { app.repository.discoverLiveSources(currentArgs.liveChannelId) }
                        .getOrDefault(emptyList())
                        .also { availableLiveSources = it }
                }
                val fallback = sources
                    .filterNot { updatedTried.contains(it.name.lowercase()) }
                    .sortedWith(
                        compareByDescending<LiveSourceInfo> { it.alive }
                            .thenByDescending { sourceReliabilityScore(sourceReliability[it.name.trim().lowercase()]) }
                    )
                    .firstOrNull()
                if (fallback != null) {
                    triedLiveProviders = updatedTried + fallback.name.lowercase()
                    liveStatusBanner = "Yedek kaynağa geçildi: ${fallback.name}"
                    currentArgs = currentArgs.copy(provider = fallback.name)
                    reloadNonce++
                    return@launch
                }
            }
            liveStatusBanner = null
            isBuffering = false
            errorMsg = reason
        }
    }

    fun refreshTrackLists(tracks: Tracks) {
        val auds = mutableListOf<EmbeddedTrackItem>()
        val subs = mutableListOf<EmbeddedTrackItem>()
        for (groupInfo in tracks.groups) {
            val mg = groupInfo.mediaTrackGroup
            for (i in 0 until groupInfo.length) {
                if (!groupInfo.isTrackSupported(i)) continue
                val fmt = groupInfo.getTrackFormat(i)
                val name = fmt.label?.takeIf { it.isNotBlank() }
                    ?: fmt.language?.uppercase()?.takeIf { it.isNotBlank() }
                    ?: "Parça ${i + 1}"
                val item = EmbeddedTrackItem(
                    group = mg,
                    trackIndex = i,
                    label = name,
                    selected = groupInfo.isTrackSelected(i)
                )
                when (groupInfo.type) {
                    C.TRACK_TYPE_AUDIO -> auds.add(item)
                    C.TRACK_TYPE_TEXT -> subs.add(item)
                }
            }
        }
        audioTracks = auds
        subtitleTracks = subs
    }

    // Keep screen awake during playback
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    if (!sourceSuccessRecorded) {
                        sourceSuccessRecorded = true
                        currentArgs.provider.trim().takeIf { it.isNotBlank() }?.let { provider ->
                            scope.launch { app.settings.recordSourceFeedback(provider, working = true) }
                        }
                    }
                    liveAutoRetryCount = 0
                    if (liveStatusBanner != null) {
                        scope.launch {
                            delay(2500)
                            liveStatusBanner = null
                        }
                    }
                }
                if (state == Player.STATE_ENDED &&
                    !currentArgs.isLive &&
                    currentArgs.mediaType != "movie" &&
                    autoPlayNextEpisodeState && currentArgs.nextEpisode() != null
                ) {
                    nextCountdownSec = 5
                    showNextCountdown = true
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackLists(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                val msg = error.cause?.message ?: error.localizedMessage ?: "Oynatma hatası"
                handleLivePlaybackFailure(msg)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onPlaybackStateForPip(false)
            val argsSnapshot = currentArgs
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration
            scope.launch { app.settings.saveContinueWatching(argsSnapshot, pos, dur) }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Probe stream MIME type (or play offline local file) and start playback immediately
    LaunchedEffect(currentArgs, selectedSubLang, playbackPreferences.localSubtitleUri, reloadNonce) {
        sourceSuccessRecorded = false
        showNextCountdown = false
        introSkippedThisEpisode = false
        errorMsg = null
        isBuffering = true
        try {
            val subtitleParams = exoPlayer.trackSelectionParameters.buildUpon()
            if (selectedSubLang == "off") {
                subtitleParams.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            } else {
                subtitleParams.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                subtitleParams.setPreferredTextLanguage(selectedSubLang)
            }
            exoPlayer.trackSelectionParameters = subtitleParams.build()

            val localFile = currentArgs.localFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (localFile != null && localFile.exists() && localFile.length() > 1024L) {
                val resumePos = app.settings.getResumePosition(currentArgs.resumeKey())
                val localItem = MediaItem.Builder().setUri(Uri.fromFile(localFile)).apply {
                    buildLocalSubtitleConfiguration()?.let { setSubtitleConfigurations(listOf(it)) }
                }.build()
                exoPlayer.setMediaItem(localItem)
                if (resumePos > 10_000L) exoPlayer.seekTo(resumePos)
                exoPlayer.setPlaybackSpeed(playbackSpeed)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
                return@LaunchedEffect
            }

            val base = app.repository.baseUrl()
            val streamUrl = app.repository.buildStreamUrl(base, currentArgs)
            val probe = app.repository.probeStream(streamUrl)

            val builder = MediaItem.Builder()
                .setUri(Uri.parse(probe.finalUrl.ifBlank { streamUrl }))
            if (!probe.mimeType.isNullOrBlank()) {
                builder.setMimeType(probe.mimeType)
            }
            buildLocalSubtitleConfiguration()?.let { builder.setSubtitleConfigurations(listOf(it)) }
            if (currentArgs.isLive) {
                builder.setLiveConfiguration(
                    MediaItem.LiveConfiguration.Builder()
                        .setMinPlaybackSpeed(1.0f)
                        .setMaxPlaybackSpeed(1.0f)
                        .setTargetOffsetMs(8_000L)
                        .build()
                )
            }

            val mediaItem = builder.build()
            val resumePos = if (!currentArgs.isLive) {
                app.settings.getResumePosition(currentArgs.resumeKey())
            } else 0L

            if (currentArgs.isLive && probe.mimeType == MimeTypes.APPLICATION_M3U8) {
                val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(false)
                    .createMediaSource(mediaItem)
                exoPlayer.setMediaSource(hlsSource)
            } else {
                exoPlayer.setMediaItem(mediaItem)
            }
            if (resumePos > 10_000L) {
                exoPlayer.seekTo(resumePos)
            }
            exoPlayer.setPlaybackSpeed(if (currentArgs.isLive) 1.0f else playbackSpeed)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true

            // Check external subtitle in background without delaying video start
            if (!currentArgs.isLive && selectedSubLang != "off" && playbackPreferences.localSubtitleUri.isBlank()) {
                val subUrl = app.repository.buildSubtitleUrl(base, currentArgs, selectedSubLang)
                if (app.repository.probeSubtitleAvailable(subUrl) && subtitleTracks.isEmpty()) {
                    val curPos = exoPlayer.currentPosition.coerceAtLeast(resumePos)
                    val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                        .setMimeType(MimeTypes.TEXT_VTT)
                        .setLanguage(selectedSubLang)
                        .setLabel(if (selectedSubLang == "tr") "Türkçe (Harici)" else "İngilizce (Harici)")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                    val withSub = MediaItem.Builder()
                        .setUri(Uri.parse(probe.finalUrl.ifBlank { streamUrl }))
                        .apply {
                            if (!probe.mimeType.isNullOrBlank()) setMimeType(probe.mimeType)
                        }
                        .setSubtitleConfigurations(listOf(subConfig))
                        .build()
                    exoPlayer.setMediaItem(withSub)
                    if (curPos > 2_000L) {
                        exoPlayer.seekTo(curPos)
                    }
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }
            }
        } catch (e: Exception) {
            handleLivePlaybackFailure(e.message ?: "Yayın çözümlenemedi")
        }
    }

    // Poll position + auto-save resume every 10s
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            durationMs = dur
            if (!isScrubbing && System.currentTimeMillis() - lastManualSeekAtMs > 600L) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            tick++
            if (tick % 25 == 0 && !currentArgs.isLive) {
                app.settings.saveContinueWatching(currentArgs, positionMs, dur)
            }
            delay(400)
        }
    }

    // TV channel picker: load the visible channel list and now/next titles once per player session.
    // A failed load is retried the next time the picker opens.
    LaunchedEffect(showChannelPicker) {
        if (showChannelPicker && liveChannelsAll == null) {
            liveChannelsFailed = false
            runCatching { app.repository.getLiveChannels() }
                .onSuccess { liveChannelsAll = it }
                .onFailure { liveChannelsFailed = true }
            liveEpg = runCatching { app.repository.getLiveEPG() }.getOrDefault(liveEpg)
        }
    }

    // Auto-play countdown when a series/anime episode finishes
    LaunchedEffect(showNextCountdown) {
        if (!showNextCountdown) return@LaunchedEffect
        if (isTv) {
            runCatching { nextNowFocus.requestFocus() }
        }
        for (sec in 5 downTo 1) {
            nextCountdownSec = sec
            delay(1000)
            if (!showNextCountdown) return@LaunchedEffect
        }
        if (showNextCountdown) {
            playNextEpisodeNow()
        }
    }

    // Focus Play/Pause only when OSD opens
    LaunchedEffect(showControls) {
        if (showControls && isTv && !showSourcesDialog && !showSubtitlesDialog && errorMsg == null && !isInPipMode) {
            runCatching { playPauseFocus.requestFocus() }
        }
    }

    // Auto-hide OSD after 5s of inactivity when playing
    LaunchedEffect(showControls, isPlaying, showSourcesDialog, showSubtitlesDialog, osdInteractionNonce, isScrubbing) {
        if (showControls && isPlaying && !isScrubbing && !showSourcesDialog && !showSubtitlesDialog) {
            delay(5000)
            showControls = false
        }
    }

    val isEpisode = !currentArgs.isLive && currentArgs.mediaType != "movie"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerRootFocus)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (!isInPipMode) showControls = !showControls }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    if (showControls) osdInteractionNonce++
                    when (ev.key) {
                        Key.DirectionCenter, Key.Enter -> {
                            if (!showControls) {
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionLeft -> {
                            if (!showControls) {
                                if (currentArgs.isLive && isTv) {
                                    openChannelPicker()
                                } else {
                                    if (!currentArgs.isLive) {
                                        seekToTarget(exoPlayer.currentPosition - 15_000L)
                                    }
                                    showControls = true
                                }
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!showControls) {
                                if (!currentArgs.isLive) {
                                    seekToTarget(exoPlayer.currentPosition + 15_000L)
                                }
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionUp -> {
                            if (!showControls) {
                                if (currentArgs.isLive && liveChannelQueue.size > 1) {
                                    zapLiveChannel(-1)
                                } else {
                                    showControls = true
                                }
                                true
                            } else false
                        }
                        Key.DirectionDown -> {
                            if (!showControls) {
                                if (currentArgs.isLive && liveChannelQueue.size > 1) {
                                    zapLiveChannel(1)
                                } else {
                                    showControls = true
                                }
                                true
                            } else false
                        }
                        Key.Menu -> {
                            if (isTv && currentArgs.isLive) {
                                if (showChannelPicker) closeChannelPicker() else openChannelPicker()
                                true
                            } else false
                        }
                        Key.ChannelUp -> {
                            if (currentArgs.isLive) {
                                zapLiveChannel(-1)
                                true
                            } else false
                        }
                        Key.ChannelDown -> {
                            if (currentArgs.isLive) {
                                zapLiveChannel(1)
                                true
                            } else false
                        }
                        Key.MediaPlayPause -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            showControls = true
                            true
                        }
                        Key.MediaPlay -> {
                            exoPlayer.play()
                            showControls = true
                            true
                        }
                        Key.MediaPause -> {
                            exoPlayer.pause()
                            showControls = true
                            true
                        }
                        Key.MediaRewind -> {
                            if (!currentArgs.isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                showControls = true
                                true
                            } else false
                        }
                        Key.MediaFastForward -> {
                            if (!currentArgs.isLive) {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                showControls = true
                                true
                            } else false
                        }
                        Key.Menu, Key.Info -> {
                            if (ev.key == Key.Menu && currentArgs.isLive) {
                                openSourceSwitcher()
                            } else {
                                showControls = !showControls
                            }
                            true
                        }
                        Key.Captions -> {
                            if (!currentArgs.isLive) {
                                showSubtitlesDialog = true
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        fun applyCaptionStyle(view: PlayerView) {
            view.subtitleView?.apply {
                setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 22f * playbackPreferences.captionScale)
                setBottomPaddingFraction(playbackPreferences.captionBottomPadding)
                val foreground = when (playbackPreferences.captionColor) {
                    "YELLOW" -> AndroidColor.YELLOW
                    "CYAN" -> AndroidColor.CYAN
                    else -> AndroidColor.WHITE
                }
                val edgeType = when (playbackPreferences.captionOutline) {
                    "OUTLINE" -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                    "NONE" -> CaptionStyleCompat.EDGE_TYPE_NONE
                    else -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                }
                val backgroundColor = when (playbackPreferences.captionBackground) {
                    "DARK" -> 0xCC000000.toInt()
                    "BOX" -> AndroidColor.BLACK
                    else -> AndroidColor.TRANSPARENT
                }
                setStyle(CaptionStyleCompat(
                    foreground, backgroundColor, AndroidColor.TRANSPARENT,
                    edgeType, AndroidColor.BLACK, null
                ))
            }
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = aspectMode.resizeMode
                    applyCaptionStyle(this)
                }
            },
            update = { pv ->
                if (pv.resizeMode != aspectMode.resizeMode) {
                    pv.resizeMode = aspectMode.resizeMode
                }
                applyCaptionStyle(pv)
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMsg == null && !isInPipMode) {
            CircularProgressIndicator(
                color = AtlasColors.Accent,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (liveStatusBanner != null && !isInPipMode) {
            Surface(
                color = AtlasColors.Surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AtlasColors.Accent),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            ) {
                Text(
                    text = liveStatusBanner.orEmpty(),
                    color = AtlasColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Touch-only quick Skip Intro pill during the first 7 minutes when OSD is hidden
        if (!isTv && !isInPipMode && !showControls && isEpisode && !introSkippedThisEpisode && positionMs in 5_000L..420_000L && errorMsg == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 24.dp)
            ) {
                TvPillButton(
                    text = "İntroyu Geç +85sn",
                    icon = Icons.Default.SkipNext,
                    primary = true,
                    onClick = {
                        introSkippedThisEpisode = true
                        seekToTarget(exoPlayer.currentPosition + 85_000L)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        if (errorMsg != null && !isInPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.88f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text("Yayın Açılamadı", color = AtlasColors.Error, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(errorMsg.orEmpty(), color = AtlasColors.TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvPillButton(
                            text = "Tekrar Dene",
                            icon = Icons.Default.Refresh,
                            primary = true,
                            onClick = {
                                liveAutoRetryCount = 0
                                triedLiveProviders = emptySet()
                                reloadNonce++
                            }
                        )
                        TvPillButton(
                            text = "Başka Kaynak Seç",
                            icon = Icons.Default.Tune,
                            primary = false,
                            onClick = { openSourceSwitcher() }
                        )
                        TvPillButton(
                            text = "Harici Oynatıcı",
                            icon = Icons.Default.OpenInNew,
                            primary = false,
                            onClick = {
                                scope.launch {
                                    val base = app.repository.baseUrl()
                                    val streamUrl = app.repository.buildStreamUrl(base, currentArgs)
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(streamUrl), "video/*")
                                        putExtra("title", currentArgs.title)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, "Harici Oynatıcı Seç (VLC / MX)"))
                                    }.onFailure {
                                        Toast.makeText(context, "VLC veya MX Player bulunamadı", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        TvPillButton(
                            text = "Geri Dön",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            primary = false,
                            onClick = onBack
                        )
                    }
                }
            }
        }

        if (showNextCountdown && errorMsg == null && !isInPipMode) {
            val nextEpisodeArgs = currentArgs.nextEpisode()
            Surface(
                color = AtlasColors.Surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, AtlasColors.Accent),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(28.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = nextEpisodeArgs?.let { "Sonraki Bölüm: S${it.season} • B${it.episode}" } ?: "Dizi sona erdi",
                        color = AtlasColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$nextCountdownSec sn içinde otomatik başlıyor...",
                        color = AtlasColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvPillButton(
                            text = "Hemen Başlat",
                            icon = Icons.Default.SkipNext,
                            primary = true,
                            onClick = { playNextEpisodeNow() },
                            modifier = Modifier.focusRequester(nextNowFocus)
                        )
                        TvPillButton(
                            text = "İptal",
                            icon = Icons.Default.Close,
                            primary = false,
                            onClick = { showNextCountdown = false }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls && !isInPipMode,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(90)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
            ) {
                // Top OSD Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(horizontal = if (isTv) 24.dp else 16.dp, vertical = 16.dp)
                ) {
                    TvIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        onClick = onBack,
                        size = 42.dp,
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentArgs.title,
                            color = AtlasColors.TextPrimary,
                            fontSize = if (isTv) 21.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleDisplay = buildString {
                            if (currentArgs.subtitle.isNotBlank()) append(currentArgs.subtitle)
                            if (currentArgs.isLive) {
                                val srcLabel = currentArgs.provider.ifBlank { "Otomatik" }
                                if (isNotEmpty()) append(" • ")
                                append("Kaynak: $srcLabel")
                            }
                        }
                        if (subtitleDisplay.isNotBlank()) {
                            Text(
                                text = subtitleDisplay,
                                color = AtlasColors.Sky,
                                fontSize = if (isTv) 14.sp else 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TvPillButton(
                            text = aspectMode.label,
                            icon = Icons.Default.AspectRatio,
                            primary = false,
                            onClick = {
                                val nextOrd = (aspectMode.ordinal + 1) % AspectRatioMode.entries.size
                                aspectMode = AspectRatioMode.entries[nextOrd]
                                scope.launch { app.settings.updatePlaybackAspectMode(aspectMode.name) }
                                osdInteractionNonce++
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                        )
                        if (!currentArgs.isLive) {
                            TvPillButton(
                                text = "${playbackSpeed}x",
                                icon = Icons.Default.Speed,
                                primary = false,
                                onClick = {
                                    val idx = SPEED_OPTIONS.indexOf(playbackSpeed)
                                    val nextSpeed = SPEED_OPTIONS[(idx + 1) % SPEED_OPTIONS.size]
                                    playbackSpeed = nextSpeed
                                    exoPlayer.setPlaybackSpeed(nextSpeed)
                                    scope.launch { app.settings.updatePlaybackSpeed(nextSpeed) }
                                    osdInteractionNonce++
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        if (!isTv && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            TvIconButton(
                                icon = Icons.Default.PictureInPictureAlt,
                                contentDescription = "PiP",
                                onClick = onEnterPip,
                                size = 38.dp,
                                iconSize = 18.dp
                            )
                        }
                        if (currentArgs.isLive) {
                            TvPillButton(
                                text = "Kaynak",
                                icon = Icons.Default.Tune,
                                primary = false,
                                onClick = { openSourceSwitcher() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                            TvPillButton(
                                text = "Senkron",
                                icon = Icons.Default.Sync,
                                primary = false,
                                onClick = { reloadNonce++ },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                        } else if (currentArgs.localFilePath.isBlank()) {
                            TvPillButton(
                                text = "Kaynak",
                                icon = Icons.Default.Tune,
                                primary = false,
                                onClick = { openSourceSwitcher() },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                            TvPillButton(
                                text = "Altyazı",
                                icon = Icons.Default.ClosedCaption,
                                primary = false,
                                onClick = { showSubtitlesDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Center Play/Pause/Seek
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    if (!currentArgs.isLive) {
                        TvIconButton(
                            icon = Icons.Default.FastRewind,
                            contentDescription = "-15sn",
                            onClick = { seekToTarget(exoPlayer.currentPosition - 15_000L) },
                            size = 54.dp,
                            iconSize = 30.dp
                        )
                    }
                    TvIconButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Oynat/Duraklat",
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            osdInteractionNonce++
                        },
                        size = 70.dp,
                        iconSize = 40.dp,
                        containerColor = AtlasColors.Blue.copy(alpha = 0.88f),
                        modifier = Modifier.focusRequester(playPauseFocus)
                    )
                    if (!currentArgs.isLive) {
                        TvIconButton(
                            icon = Icons.Default.FastForward,
                            contentDescription = "+15sn",
                            onClick = { seekToTarget(exoPlayer.currentPosition + 15_000L) },
                            size = 54.dp,
                            iconSize = 30.dp
                        )
                    }
                }

                // Bottom Progress / Skip Intro / Next Episode
                if (!currentArgs.isLive && durationMs > 0) {
                    val hasNextEpisode = currentArgs.nextEpisode() != null
                    val focusManager = LocalFocusManager.current
                    var sliderFocused by remember { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = if (isTv) 24.dp else 20.dp, vertical = 14.dp)
                    ) {
                        if (isTv) {
                            val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (sliderFocused) Color.Black.copy(alpha = 0.72f) else Color.Transparent,
                                border = if (sliderFocused) BorderStroke(2.dp, Color.White) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { sliderFocused = it.isFocused }
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown) {
                                            val stepMs = if (ev.nativeKeyEvent.repeatCount > 3) 30_000L else 15_000L
                                            when (ev.key) {
                                                Key.DirectionLeft -> {
                                                    seekToTarget(positionMs - stepMs)
                                                    true
                                                }
                                                Key.DirectionRight -> {
                                                    seekToTarget(positionMs + stepMs)
                                                    true
                                                }
                                                Key.DirectionCenter, Key.Enter -> {
                                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                                    osdInteractionNonce++
                                                    true
                                                }
                                                Key.DirectionUp -> {
                                                    osdInteractionNonce++
                                                    focusManager.moveFocus(FocusDirection.Up)
                                                    true
                                                }
                                                Key.DirectionDown -> {
                                                    osdInteractionNonce++
                                                    if (hasNextEpisode || isEpisode) {
                                                        focusManager.moveFocus(FocusDirection.Down)
                                                    }
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else false
                                    }
                                    .focusable()
                            ) {
                                BoxWithConstraints(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 14.dp)
                                ) {
                                    val barWidth = maxWidth
                                    val thumbSize = if (sliderFocused) 18.dp else 12.dp
                                    val trackHeight = if (sliderFocused) 8.dp else 5.dp
                                    val thumbOffset = ((barWidth - thumbSize) * progress).coerceAtLeast(0.dp)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(trackHeight)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.White.copy(alpha = 0.28f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progress.coerceAtLeast(0.001f))
                                            .height(trackHeight)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(AtlasColors.Accent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .offset(x = thumbOffset)
                                            .size(thumbSize)
                                            .clip(CircleShape)
                                            .background(if (sliderFocused) Color.White else AtlasColors.Accent)
                                    )
                                }
                            }
                        } else {
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = {
                                    isScrubbing = true
                                    positionMs = it.toLong()
                                    osdInteractionNonce++
                                },
                                onValueChangeFinished = {
                                    seekToTarget(positionMs)
                                    isScrubbing = false
                                },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = AtlasColors.Accent,
                                    activeTrackColor = AtlasColors.Accent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTv && sliderFocused) {
                                    "${formatTime(positionMs)} / ${formatTime(durationMs)}   •   ◀ -15sn  /  +15sn ▶"
                                } else {
                                    "${formatTime(positionMs)} / ${formatTime(durationMs)}"
                                },
                                color = if (isTv && sliderFocused) AtlasColors.Accent else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isTv && sliderFocused) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isEpisode) {
                                    TvPillButton(
                                        text = "İntroyu Geç +85sn",
                                        icon = Icons.Default.FastForward,
                                        primary = false,
                                        onClick = {
                                            introSkippedThisEpisode = true
                                            seekToTarget(exoPlayer.currentPosition + 85_000L)
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                if (hasNextEpisode) {
                                    TvPillButton(
                                        text = "Sonraki Bölüm",
                                        icon = Icons.Default.SkipNext,
                                        primary = true,
                                        onClick = { playNextEpisodeNow() },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (currentArgs.isLive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = if (isTv) 24.dp else 20.dp, vertical = 18.dp)
                    ) {
                        Surface(
                            color = AtlasColors.Accent,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "● CANLI YAYIN",
                                color = AtlasColors.OnAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (isTv && liveChannelQueue.size > 1) {
                            Text(
                                text = "CH+ / CH- veya ▲/▼ Kanal Değiştir • Menü: Kaynak Seç",
                                color = AtlasColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // TV live channel picker overlay (left panel, Tizen-style Groups -> Channels / Search)
    if (isTv && currentArgs.isLive && showChannelPicker) {
        Box(modifier = Modifier.fillMaxSize()) {
            LiveChannelPicker(
                index = pickerIndex,
                state = channelPickerState,
                currentChannelId = currentArgs.liveChannelId,
                loading = liveChannelsAll == null && !liveChannelsFailed,
                loadFailed = liveChannelsFailed,
                onPlay = { playPickedChannel(it) },
                onClose = { closeChannelPicker() },
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
    }

    // VOD Source, Mirror & Embedded Audio Track Switcher Dialog
    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            containerColor = AtlasColors.Surface,
            title = { Text("Kaynak & Ses Seç", color = AtlasColors.TextPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    if (currentArgs.provider.isNotBlank()) {
                        item {
                            val providerKey = currentArgs.provider.trim().lowercase()
                            val feedback = sourceReliability[providerKey]
                            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                Text(
                                    "Kaynak geri bildirimi${feedback?.let { " • ${it.working} çalıştı / ${it.problems} sorun" }.orEmpty()}",
                                    color = AtlasColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    TvPillButton(
                                        text = "Çalıştı",
                                        primary = true,
                                        onClick = { scope.launch { app.settings.recordSourceFeedback(providerKey, working = true) } }
                                    )
                                    TvPillButton(
                                        text = "Sorunlu",
                                        primary = false,
                                        onClick = { scope.launch { app.settings.recordSourceFeedback(providerKey, working = false) } }
                                    )
                                }
                            }
                        }
                    }
                    if (audioTracks.size > 1) {
                        item {
                            Text("Yayın Ses Kanalları", color = AtlasColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        items(audioTracks) { tr ->
                            TvDialogOptionRow(
                                text = tr.label,
                                selected = tr.selected,
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(tr.group, tr.trackIndex))
                                        .build()
                                    showSourcesDialog = false
                                }
                            )
                        }
                        item {
                            HorizontalDivider(color = AtlasColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }

                    item {
                        Text(
                            if (currentArgs.isLive) "Canlı Yayın Sağlayıcıları" else "Sağlayıcılar",
                            color = AtlasColors.Sky,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (loadingSources) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AtlasColors.Accent)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Sağlayıcılar aranıyor...", color = AtlasColors.TextSecondary)
                            }
                        }
                    } else if (currentArgs.isLive) {
                        item {
                            TvDialogOptionRow(
                                text = "Otomatik (Önerilen • Senkron Kontrollü)",
                                selected = currentArgs.provider.isBlank(),
                                onClick = {
                                    currentArgs = currentArgs.copy(provider = "")
                                    liveAutoRetryCount = 0
                                    triedLiveProviders = emptySet()
                                    reloadNonce++
                                    showSourcesDialog = false
                                }
                            )
                        }
                        if (availableLiveSources.isEmpty()) {
                            item {
                                Text("Ek canlı yayın sağlayıcısı bulunamadı.", color = AtlasColors.TextSecondary, modifier = Modifier.padding(8.dp))
                            }
                        } else {
                            items(availableLiveSources.sortedWith(
                                compareByDescending<LiveSourceInfo> { it.alive }
                                    .thenByDescending { sourceReliabilityScore(sourceReliability[it.name.trim().lowercase()]) }
                            )) { src ->
                                val statusDot = if (src.alive) "● Aktif" else "○ Çevrimdışı"
                                val q = src.quality.ifBlank { "HD" }
                                val stats = sourceReliability[src.name.trim().lowercase()]
                                val feedbackLabel = stats?.let { " • 👍${it.working} / ⚠${it.problems}" }.orEmpty()
                                val label = "${src.name} • $q • $statusDot$feedbackLabel"
                                val selected = currentArgs.provider.equals(src.name, ignoreCase = true)
                                TvDialogOptionRow(
                                    text = label,
                                    selected = selected,
                                    textColor = if (src.alive) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                                    onClick = {
                                        currentArgs = currentArgs.copy(provider = src.name)
                                        liveAutoRetryCount = 0
                                        reloadNonce++
                                        showSourcesDialog = false
                                    }
                                )
                            }
                        }
                    } else if (availableSources.isEmpty()) {
                        item {
                            Text("Ek sağlayıcı bulunamadı.", color = AtlasColors.TextSecondary, modifier = Modifier.padding(8.dp))
                        }
                    } else {
                        items(availableSources.sortedByDescending { src ->
                            sourceReliabilityScore(sourceReliability[src.providerId.trim().lowercase()])
                        }) { src ->
                            val stats = sourceReliability[src.providerId.trim().lowercase()]
                            val feedbackLabel = stats?.let { " • 👍${it.working} / ⚠${it.problems}" }.orEmpty()
                            val label = "${src.providerName} • ${src.quality.ifBlank { "HD" }}" +
                                (if (src.audioLabel.isNotBlank()) " • ${src.audioLabel}" else "") + feedbackLabel
                            TvDialogOptionRow(
                                text = label,
                                selected = currentArgs.provider == src.providerId && currentArgs.audio == src.audioType,
                                onClick = {
                                    scope.launch {
                                        app.settings.saveResumePosition(
                                            currentArgs.resumeKey(),
                                            exoPlayer.currentPosition,
                                            exoPlayer.duration
                                        )
                                        currentArgs = currentArgs.copy(
                                            provider = src.providerId,
                                            audio = src.audioType
                                        )
                                        showSourcesDialog = false
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TvPillButton(text = "Kapat", onClick = { showSourcesDialog = false })
            }
        )
    }

    // Subtitle Switcher Dialog (embedded HLS tracks + external /sub/resolve)
    if (showSubtitlesDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitlesDialog = false },
            containerColor = AtlasColors.Surface,
            title = { Text("Altyazı Seçimi", color = AtlasColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TvPillButton(
                        text = if (playbackPreferences.localSubtitleUri.isBlank()) "Cihazdan altyazı dosyası seç" else "Yerel altyazıyı değiştir",
                        icon = Icons.Default.ClosedCaption,
                        primary = false,
                        onClick = { subtitleFileLauncher.launch(arrayOf("text/vtt", "application/x-subrip", "text/plain")) }
                    )
                    if (playbackPreferences.localSubtitleUri.isNotBlank()) {
                        TvDialogOptionRow(
                            text = "Yerel altyazıyı kaldır",
                            selected = false,
                            onClick = {
                                scope.launch {
                                    app.settings.updateLocalSubtitleUri("")
                                    showSubtitlesDialog = false
                                }
                            }
                        )
                    }
                    if (subtitleTracks.isNotEmpty()) {
                        Text("Yayın Altyazıları", color = AtlasColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        subtitleTracks.forEach { tr ->
                            TvDialogOptionRow(
                                text = tr.label,
                                selected = tr.selected,
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(tr.group, tr.trackIndex))
                                        .build()
                                    showSubtitlesDialog = false
                                }
                            )
                        }
                        HorizontalDivider(color = AtlasColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))
                    }

                    listOf("tr" to "Türkçe (Otomatik)", "en" to "İngilizce", "off" to "Altyazı Kapalı").forEach { (code, name) ->
                        TvDialogOptionRow(
                            text = name,
                            selected = selectedSubLang == code,
                            onClick = {
                                scope.launch {
                                    app.settings.saveResumePosition(
                                        currentArgs.resumeKey(),
                                        exoPlayer.currentPosition,
                                        exoPlayer.duration
                                    )
                                    val trackParams = exoPlayer.trackSelectionParameters.buildUpon()
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    if (code == "off") {
                                        trackParams.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    } else {
                                        trackParams.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        trackParams.setPreferredTextLanguage(code)
                                    }
                                    exoPlayer.trackSelectionParameters = trackParams.build()
                                    if (selectedSubLang != code) {
                                        selectedSubLang = code
                                        app.settings.updateSubtitleLanguage(code)
                                    }
                                    showSubtitlesDialog = false
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TvPillButton(text = "Kapat", onClick = { showSubtitlesDialog = false })
            }
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
