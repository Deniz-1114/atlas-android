package app.atlas.tv.ui.screens

import android.app.Activity
import android.net.Uri
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.DiscoveredSource
import app.atlas.tv.data.LiveSourceInfo
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class EmbeddedTrackItem(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    initialArgs: PlaybackArgs,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()

    var currentArgs by remember { mutableStateOf(initialArgs) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    // Embedded HLS/Media tracks + VOD/Live Source & Subtitle dialogs
    var audioTracks by remember { mutableStateOf<List<EmbeddedTrackItem>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<EmbeddedTrackItem>>(emptyList()) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showSubtitlesDialog by remember { mutableStateOf(false) }
    var availableSources by remember { mutableStateOf<List<DiscoveredSource>>(emptyList()) }
    var availableLiveSources by remember { mutableStateOf<List<LiveSourceInfo>>(emptyList()) }
    var loadingSources by remember { mutableStateOf(false) }
    var selectedSubLang by remember { mutableStateOf("tr") }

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
                20_000, // minBufferMs
                50_000, // maxBufferMs
                3_500,  // bufferForPlaybackMs (prevents initial frame drops/A-V drift on Live TV)
                6_000   // bufferForPlaybackAfterRebufferMs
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
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackLists(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMsg = error.cause?.message ?: error.localizedMessage ?: "Oynatma hatası"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val key = currentArgs.resumeKey()
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration
            scope.launch { app.settings.saveResumePosition(key, pos, dur) }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Probe stream MIME type (HLS vs MP4/MKV) and start playback immediately
    LaunchedEffect(currentArgs, selectedSubLang, reloadNonce) {
        errorMsg = null
        isBuffering = true
        try {
            val base = app.repository.baseUrl()
            val streamUrl = app.repository.buildStreamUrl(base, currentArgs)
            val probe = app.repository.probeStream(streamUrl)

            val builder = MediaItem.Builder()
                .setUri(Uri.parse(probe.finalUrl.ifBlank { streamUrl }))
            if (!probe.mimeType.isNullOrBlank()) {
                builder.setMimeType(probe.mimeType)
            }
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
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true

            // Check external subtitle in background without delaying video start
            if (!currentArgs.isLive && selectedSubLang != "off") {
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
            isBuffering = false
            errorMsg = e.message ?: "Yayın çözümlenemedi"
        }
    }

    // Poll position + auto-save resume every 10s
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (tick % 10 == 0 && !currentArgs.isLive) {
                app.settings.saveResumePosition(currentArgs.resumeKey(), positionMs, durationMs)
            }
            delay(1000)
        }
    }

    // Auto-hide OSD after 5s when playing
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying && !showSourcesDialog && !showSubtitlesDialog) {
            delay(5000)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.key) {
                        Key.DirectionCenter, Key.Enter -> {
                            if (!showControls) {
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionLeft -> {
                            if (!showControls && !currentArgs.isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!showControls && !currentArgs.isLive) {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                showControls = true
                                true
                            } else false
                        }
                        Key.MediaPlayPause -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            showControls = true
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMsg == null) {
            CircularProgressIndicator(
                color = AtlasColors.Accent,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (errorMsg != null) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { reloadNonce++ }) {
                            Text("Tekrar Dene", color = AtlasColors.Sky)
                        }
                        TextButton(onClick = { openSourceSwitcher() }) {
                            Text("Başka Kaynak Seç", color = AtlasColors.Accent)
                        }
                        TextButton(onClick = onBack) {
                            Text("Geri Dön", color = Color.White)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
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
                        .padding(16.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentArgs.title,
                            color = Color.White,
                            fontSize = 18.sp,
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
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Live TV source switcher + resync buttons
                    if (currentArgs.isLive) {
                        IconButton(onClick = { openSourceSwitcher() }) {
                            Icon(Icons.Default.Tune, contentDescription = "Yayın Sağlayıcısı Seç", tint = Color.White)
                        }
                        IconButton(onClick = { reloadNonce++ }) {
                            Icon(Icons.Default.Sync, contentDescription = "Yeniden Senkronize Et", tint = Color.White)
                        }
                    } else {
                        // VOD-only controls: Source/Mirror & Subtitle
                        IconButton(onClick = { openSourceSwitcher() }) {
                            Icon(Icons.Default.Tune, contentDescription = "Kaynak ve Ses", tint = Color.White)
                        }
                        IconButton(onClick = { showSubtitlesDialog = true }) {
                            Icon(Icons.Default.ClosedCaption, contentDescription = "Altyazı", tint = Color.White)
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
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = "-10sn", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }
                    IconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        modifier = Modifier.size(68.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Oynat/Duraklat",
                            tint = Color.White,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                    if (!currentArgs.isLive) {
                        IconButton(
                            onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = "+10sn", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }
                }

                // Bottom Progress / Next Episode
                if (!currentArgs.isLive && durationMs > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { exoPlayer.seekTo(it.toLong()) },
                            valueRange = 0f..durationMs.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = AtlasColors.Accent,
                                activeTrackColor = AtlasColors.Accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${formatTime(positionMs)} / ${formatTime(durationMs)}", color = Color.White, fontSize = 12.sp)
                            if (currentArgs.mediaType != "movie" && currentArgs.episode < currentArgs.totalEpisodes) {
                                TextButton(onClick = {
                                    val nextEp = currentArgs.episode + 1
                                    currentArgs = currentArgs.copy(
                                        episode = nextEp,
                                        subtitle = "S${currentArgs.season} • E$nextEp"
                                    )
                                }) {
                                    Text("Sonraki Bölüm", color = AtlasColors.Accent, fontWeight = FontWeight.Bold)
                                    Icon(Icons.Default.SkipNext, contentDescription = null, tint = AtlasColors.Accent)
                                }
                            }
                        }
                    }
                } else if (currentArgs.isLive) {
                    Surface(
                        color = AtlasColors.Accent,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "● CANLI YAYIN",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    // VOD Source, Mirror & Embedded Audio Track Switcher Dialog
    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            containerColor = AtlasColors.Surface,
            title = { Text("Kaynak & Ses Seç", color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    if (audioTracks.size > 1) {
                        item {
                            Text("Yayın Ses Kanalları", color = AtlasColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        items(audioTracks) { tr ->
                            Surface(
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(tr.group, tr.trackIndex))
                                        .build()
                                    showSourcesDialog = false
                                },
                                color = if (tr.selected) AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(tr.label, color = Color.White, modifier = Modifier.padding(10.dp))
                            }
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
                        Spacer(modifier = Modifier.height(4.dp))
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
                            Surface(
                                onClick = {
                                    currentArgs = currentArgs.copy(provider = "")
                                    reloadNonce++
                                    showSourcesDialog = false
                                },
                                color = if (currentArgs.provider.isBlank())
                                    AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Otomatik (Önerilen • Senkron Kontrollü)",
                                    color = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        if (availableLiveSources.isEmpty()) {
                            item {
                                Text("Ek canlı yayın sağlayıcısı bulunamadı.", color = AtlasColors.TextSecondary, modifier = Modifier.padding(8.dp))
                            }
                        } else {
                            items(availableLiveSources) { src ->
                                val statusDot = if (src.alive) "● Aktif" else "○ Çevrimdışı"
                                val q = src.quality.ifBlank { "HD" }
                                val label = "${src.name} • $q • $statusDot"
                                val selected = currentArgs.provider.equals(src.name, ignoreCase = true)
                                Surface(
                                    onClick = {
                                        currentArgs = currentArgs.copy(provider = src.name)
                                        reloadNonce++
                                        showSourcesDialog = false
                                    },
                                    color = if (selected) AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = label,
                                        color = if (src.alive) Color.White else AtlasColors.TextSecondary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    } else if (availableSources.isEmpty()) {
                        item {
                            Text("Ek sağlayıcı bulunamadı.", color = AtlasColors.TextSecondary, modifier = Modifier.padding(8.dp))
                        }
                    } else {
                        items(availableSources) { src ->
                            val label = "${src.providerName} • ${src.quality.ifBlank { "HD" }}" +
                                (if (src.audioLabel.isNotBlank()) " • ${src.audioLabel}" else "")
                            Surface(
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
                                },
                                color = if (currentArgs.provider == src.providerId && currentArgs.audio == src.audioType)
                                    AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(label, color = Color.White, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourcesDialog = false }) { Text("Kapat", color = Color.White) }
            }
        )
    }

    // Subtitle Switcher Dialog (embedded HLS tracks + external /sub/resolve)
    if (showSubtitlesDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitlesDialog = false },
            containerColor = AtlasColors.Surface,
            title = { Text("Altyazı Seçimi", color = Color.White) },
            text = {
                Column {
                    if (subtitleTracks.isNotEmpty()) {
                        Text("Yayın Altyazıları", color = AtlasColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        subtitleTracks.forEach { tr ->
                            Surface(
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(tr.group, tr.trackIndex))
                                        .build()
                                    showSubtitlesDialog = false
                                },
                                color = if (tr.selected) AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(tr.label, color = Color.White, modifier = Modifier.padding(10.dp))
                            }
                        }
                        HorizontalDivider(color = AtlasColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))
                    }

                    listOf("tr" to "Türkçe (Otomatik)", "en" to "İngilizce", "off" to "Altyazı Kapalı").forEach { (code, name) ->
                        Surface(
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
                                    }
                                    showSubtitlesDialog = false
                                }
                            },
                            color = if (selectedSubLang == code) AtlasColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(name, color = Color.White, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitlesDialog = false }) { Text("Kapat", color = Color.White) }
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
