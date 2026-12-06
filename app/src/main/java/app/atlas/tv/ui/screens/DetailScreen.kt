package app.atlas.tv.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.ProfileProtection
import app.atlas.tv.data.CastMember
import app.atlas.tv.data.DiscoveredSource
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.OfflineDownloadItem
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.TMDBEpisode
import app.atlas.tv.data.TMDBFullDetails
import app.atlas.tv.ui.components.MediaCarousel
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.tvClickable
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import app.atlas.tv.ui.theme.mediaTypeLabel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    mediaType: String,
    tmdbId: Int,
    requestedSeason: Int = 0,
    requestedEpisode: Int = 0,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onPlay: (PlaybackArgs) -> Unit,
    onOpenPerson: (personId: Int, name: String) -> Unit
) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val offlineDownloads by app.settings.offlineDownloadsFlow.collectAsState(initial = emptyList())
    val continueWatching by app.settings.continueWatchingFlow.collectAsState(initial = emptyList())
    val watchlist by app.settings.watchlistFlow.collectAsState(initial = emptyList())
    val collections by app.settings.collectionsFlow.collectAsState(initial = emptyList())
    val profileProtection by app.settings.activeProfileProtectionFlow.collectAsState(initial = ProfileProtection())

    var details by remember { mutableStateOf<TMDBFullDetails?>(null) }
    var showCollectionPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var selectedSeason by remember { mutableIntStateOf(1) }
    var episodes by remember { mutableStateOf<List<TMDBEpisode>>(emptyList()) }
    var loadingEpisodes by remember { mutableStateOf(false) }

    var sources by remember { mutableStateOf<List<DiscoveredSource>>(emptyList()) }
    var loadingSources by remember { mutableStateOf(false) }
    var selectedSource by remember { mutableStateOf<DiscoveredSource?>(null) }

    var inLibrary by remember { mutableStateOf(false) }
    var resumeMs by remember { mutableStateOf(0L) }
    var deepLinkPlaybackStarted by remember { mutableStateOf(false) }
    val playFocus = remember { FocusRequester() }

    LaunchedEffect(isTv, details?.id) {
        if (isTv && details != null) {
            runCatching { playFocus.requestFocus() }
        }
    }

    LaunchedEffect(mediaType, tmdbId, profileProtection.adultContentAllowed, profileProtection.maximumAge, profileProtection.allowUnrated, profileProtection.enabled) {
        loading = true
        details = null
        errorMsg = null
        sources = emptyList()
        selectedSource = null
        try {
            val det = app.repository.getDetails(mediaType, tmdbId)
            if ((det.isAdult == true && !profileProtection.adultContentAllowed) || !profileProtection.allowsRating(det.contentRating)) {
                details = null
                errorMsg = "Bu içerik, profilin yaş derecelendirmesi veya derecelendirilmemiş içerik politikası tarafından kısıtlanmıştır. Ayarları değiştirmek için profil PIN'i gerekir."
                loading = false
                return@LaunchedEffect
            }
            details = det
            episodes = det.episodes
            if (det.seasons.isNotEmpty()) {
                selectedSeason = det.seasons.first().seasonNumber
            }
            val lib = runCatching { app.repository.getLibrary() }.getOrDefault(emptyList())
            inLibrary = lib.any { it.tmdbId == det.id }
            resumeMs = app.settings.getResumePosition("${det.type}:${det.id}:s1e1")
            loading = false

            loadingSources = true
            val found = runCatching {
                app.repository.discoverSources(
                    mediaType = det.type,
                    tmdbId = det.id,
                    title = det.title,
                    originalTitle = det.originalTitle,
                    year = det.year,
                    season = selectedSeason,
                    episode = 1
                )
            }.getOrDefault(emptyList())
            sources = found
            selectedSource = found.firstOrNull()
            loadingSources = false
        } catch (e: Exception) {
            loading = false
            loadingSources = false
            errorMsg = e.message ?: "Detaylar yüklenemedi"
        }
    }

    LaunchedEffect(details?.id, requestedSeason, requestedEpisode) {
        val det = details ?: return@LaunchedEffect
        if (requestedSeason > 0 && requestedEpisode > 0 && !deepLinkPlaybackStarted) {
            val episode = runCatching {
                app.repository.getSeasonEpisodes(det.id, requestedSeason)
                    .firstOrNull { it.episodeNumber == requestedEpisode }
            }.getOrNull()
            if (episode != null) {
                deepLinkPlaybackStarted = true
                onPlay(
                    PlaybackArgs(
                        title = det.title,
                        subtitle = "S${requestedSeason} • E${requestedEpisode}",
                        mediaType = det.type,
                        tmdbId = det.id,
                        originalTitle = det.originalTitle,
                        year = det.year,
                        season = requestedSeason,
                        episode = requestedEpisode,
                        totalEpisodes = det.seasons.firstOrNull { it.seasonNumber == requestedSeason }?.episodeCount ?: 1,
                        posterUrl = det.posterUrl,
                        backdropUrl = det.backdropUrl,
                        seasonEpisodeCounts = det.seasons.associate { it.seasonNumber to it.episodeCount }.filterValues { it > 0 }
                    )
                )
            } else {
                Toast.makeText(context, "Bu bölüm bulunamadı; başlık detayları açıldı", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startOfflineDownload(args: PlaybackArgs) {
        scope.launch {
            runCatching {
                val base = app.repository.baseUrl()
                val streamUrl = app.repository.buildStreamUrl(base, args)
                val probe = runCatching { app.repository.probeStream(streamUrl) }.getOrNull()
                if (probe?.mimeType == "application/x-mpegURL") {
                    Toast.makeText(
                        context,
                        "HLS canlı/parçalı yayın doğrudan indirilemiyor. Farklı bir MP4/MKV kaynağı deneyin.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val targetUrl = probe?.finalUrl?.ifBlank { streamUrl } ?: streamUrl
                val safeTitle = args.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(32)
                val ext = if (probe?.mimeType == "video/x-matroska") "mkv" else "mp4"
                val fileName = "atlas_${safeTitle}_${args.tmdbId}_s${args.season}e${args.episode}.$ext"
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val outFile = File(dir, fileName)
                if (outFile.exists()) outFile.delete()

                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val req = DownloadManager.Request(Uri.parse(targetUrl))
                    .setTitle(args.title)
                    .setDescription(args.subtitle.ifBlank { "Atlas Çevrimdışı İndirme" })
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationUri(Uri.fromFile(outFile))
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(false)

                val dlId = dm.enqueue(req)
                val itemId = args.resumeKey().ifBlank { "${args.mediaType}:${args.tmdbId}:s${args.season}e${args.episode}" }
                app.settings.addOfflineDownload(
                    OfflineDownloadItem(
                        id = itemId,
                        title = args.title,
                        subtitle = args.subtitle,
                        mediaType = args.mediaType,
                        tmdbId = args.tmdbId,
                        season = args.season,
                        episode = args.episode,
                        posterUrl = args.posterUrl,
                        backdropUrl = args.backdropUrl,
                        filePath = outFile.absolutePath,
                        downloadId = dlId,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
                Toast.makeText(context, "İndirme başlatıldı: ${args.title}", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "İndirme başlatılamadı: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AtlasColors.Accent)
        }
        return
    }

    val det = details
    if (det == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(errorMsg ?: "Bulunamadı", color = AtlasColors.Error)
                Spacer(modifier = Modifier.height(12.dp))
                TvPillButton(text = "Geri Dön", onClick = onBack)
            }
        }
        return
    }

    val summary = MediaItemSummary(
        id = det.id,
        title = det.title,
        originalTitle = det.originalTitle,
        year = det.year,
        type = det.type,
        posterUrl = det.posterUrl,
        backdropUrl = det.backdropUrl,
        overview = det.overview,
        rating = det.rating
    )

    val isSeries = det.type == "series" || det.type == "anime" || det.seasons.isNotEmpty()

    fun shareEpisode(episode: TMDBEpisode) {
        val link = Uri.Builder()
            .scheme("atlas")
            .authority("open")
            .appendQueryParameter("type", det.type)
            .appendQueryParameter("id", det.id.toString())
            .appendQueryParameter("season", episode.seasonNumber.toString())
            .appendQueryParameter("episode", episode.episodeNumber.toString())
            .build()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${det.title} • S${episode.seasonNumber} E${episode.episodeNumber}\\n$link")
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Bölümü Atlas ile paylaş")) }
            .onFailure { Toast.makeText(context, "Paylaşım açılamadı", Toast.LENGTH_SHORT).show() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Hero Backdrop
        item(key = "backdrop") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTv) 340.dp else 290.dp)
            ) {
                AsyncImage(
                    model = det.backdropUrl.ifBlank { det.posterUrl },
                    contentDescription = det.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    AtlasColors.Backdrop.copy(alpha = 0.7f),
                                    AtlasColors.Backdrop
                                )
                            )
                        )
                )
                TvIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Geri",
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = AtlasColors.Violet, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = mediaTypeLabel(det.type),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (det.year.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(det.year, color = AtlasColors.TextSecondary, fontSize = 13.sp)
                        }
                        if (det.runtime > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${det.runtime} dk", color = AtlasColors.TextSecondary, fontSize = 13.sp)
                        }
                        if (det.rating > 0.1) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("★ ${String.format("%.1f", det.rating)}", color = AtlasColors.AccentGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = det.title,
                        color = Color.White,
                        fontSize = if (isTv) 28.sp else 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (det.genres.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(det.genres.joinToString(" • "), color = AtlasColors.Sky, fontSize = 12.sp)
                    }
                    if (det.director.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Yönetmen: ${det.director}", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        // Action Buttons & Overview
        item(key = "actions") {
            Column(modifier = Modifier.padding(horizontal = if (isTv) 22.dp else 16.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val resumeEntry = continueWatching.firstOrNull { it.tmdbId == det.id && it.mediaType == det.type }
                    val epNum = resumeEntry?.episode ?: episodes.firstOrNull()?.episodeNumber ?: 1
                    val playSeason = resumeEntry?.season ?: selectedSeason
                    val primaryPlayArgs = PlaybackArgs(
                        title = det.title,
                        subtitle = if (isSeries) "S${playSeason} • E${epNum}" else det.year,
                        mediaType = det.type,
                        tmdbId = det.id,
                        originalTitle = det.originalTitle,
                        year = det.year,
                        season = playSeason,
                        episode = epNum,
                        totalEpisodes = resumeEntry?.totalEpisodes ?: episodes.size.coerceAtLeast(1),
                        provider = selectedSource?.providerId.orEmpty(),
                        audio = selectedSource?.audioType.orEmpty(),
                        posterUrl = det.posterUrl,
                        backdropUrl = det.backdropUrl,
                        seasonEpisodeCounts = det.seasons.associate { it.seasonNumber to it.episodeCount }.filterValues { it > 0 }
                    )

                    val resumeText = when {
                        resumeEntry != null -> "Devam Et • S${resumeEntry.season} E${resumeEntry.episode}"
                        !isSeries && resumeMs > 10_000L -> {
                            val mins = (resumeMs / 60000L)
                            val secs = (resumeMs / 1000L) % 60L
                            String.format("Devam Et (%d:%02d)", mins, secs)
                        }
                        isSeries -> "1. Bölümü İzle"
                        else -> "İzle"
                    }

                    TvPillButton(
                        text = resumeText,
                        icon = Icons.Default.PlayArrow,
                        primary = true,
                        onClick = { onPlay(primaryPlayArgs) },
                        modifier = if (isTv) Modifier.focusRequester(playFocus) else Modifier
                    )
                    if (resumeEntry != null) {
                        TvPillButton(
                            text = "Baştan Oynat",
                            icon = Icons.Default.Refresh,
                            primary = false,
                            onClick = {
                                onPlay(primaryPlayArgs.copy(season = 1, episode = 1, subtitle = if (isSeries) "S1 • E1" else det.year))
                            }
                        )
                    }

                    TvPillButton(
                        text = if (inLibrary) "Kitaplıkta" else "Kitaplığa Ekle",
                        icon = if (inLibrary) Icons.Default.Check else Icons.Default.Add,
                        primary = false,
                        onClick = {
                            scope.launch {
                                if (inLibrary) {
                                    val libId = "${if (det.type == "movie") "movie" else "tv"}:${det.id}"
                                    if (app.repository.removeFromLibrary(libId)) inLibrary = false
                                } else {
                                    if (app.repository.addToLibrary(summary)) inLibrary = true
                                }
                            }
                        }
                    )

                    val inWatchlist = watchlist.any { it.id == det.id && it.type == det.type }
                    TvPillButton(
                        text = if (inWatchlist) "İzleme Listesinde" else "İzleme Listeme Ekle",
                        icon = if (inWatchlist) Icons.Default.Check else Icons.Default.Bookmarks,
                        primary = false,
                        onClick = { scope.launch { app.settings.toggleWatchlist(summary) } }
                    )
                    TvPillButton(
                        text = "Koleksiyonlara Ekle",
                        icon = Icons.Default.Add,
                        primary = false,
                        onClick = { showCollectionPicker = true }
                    )
                    TvPillButton(
                        text = "İzlendi olarak işaretle",
                        icon = Icons.Default.Check,
                        primary = false,
                        onClick = { scope.launch { app.settings.markWatched(summary) } }
                    )

                    TvPillButton(
                        text = "Paylaş",
                        icon = Icons.Default.Share,
                        primary = false,
                        onClick = {
                            val deepLink = Uri.Builder()
                                .scheme("atlas")
                                .authority("open")
                                .appendQueryParameter("type", det.type)
                                .appendQueryParameter("id", det.id.toString())
                                .build()
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${det.title}\n$deepLink")
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Atlas ile paylaş"))
                            }.onFailure {
                                Toast.makeText(context, "Paylaşım açılamadı", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    if (!isTv && !isSeries) {
                        val dlItem = offlineDownloads.firstOrNull { it.id == primaryPlayArgs.resumeKey() }
                        val downloadedFileReady = dlItem != null && File(dlItem.filePath).exists() && File(dlItem.filePath).length() > 1024L
                        TvPillButton(
                            text = when {
                                downloadedFileReady -> "Çevrimdışı İzle"
                                dlItem != null -> "İndiriliyor..."
                                else -> "İndir"
                            },
                            icon = if (dlItem != null) Icons.Default.DownloadDone else Icons.Default.Download,
                            primary = false,
                            onClick = {
                                if (downloadedFileReady && dlItem != null) {
                                    onPlay(dlItem.toPlaybackArgs())
                                } else {
                                    startOfflineDownload(primaryPlayArgs)
                                }
                            }
                        )
                    }

                    if (det.trailerKey.isNotBlank()) {
                        TvPillButton(
                            text = "Fragman",
                            icon = Icons.Default.OndemandVideo,
                            primary = false,
                            onClick = {
                                val ytUri = Uri.parse("https://www.youtube.com/watch?v=${det.trailerKey}")
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, ytUri))
                                }.onFailure {
                                    Toast.makeText(context, "Fragman açılacak uygulama bulunamadı", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    TvPillButton(
                        text = "Harici Oynatıcı",
                        icon = Icons.Default.OpenInNew,
                        primary = false,
                        onClick = {
                            scope.launch {
                                val base = app.repository.baseUrl()
                                val streamUrl = app.repository.buildStreamUrl(base, primaryPlayArgs)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(streamUrl), "video/*")
                                    putExtra("title", det.title)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Harici Oynatıcı Seç (VLC / MX)"))
                                }.onFailure {
                                    Toast.makeText(context, "VLC veya MX Player bulunamadı", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                if (det.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        det.overview,
                        color = AtlasColors.TextSecondary,
                        fontSize = if (isTv) 15.sp else 14.sp,
                        lineHeight = if (isTv) 22.sp else 20.sp
                    )
                }

                // Discovered Sources Preview
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kaynaklar:", color = AtlasColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(8.dp))
                    if (loadingSources) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AtlasColors.Sky)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sağlayıcılar taranıyor...", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    } else if (sources.isEmpty()) {
                        Text("Oynatma sırasında otomatik seçilecek", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                if (sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sources) { src ->
                            val isSel = selectedSource?.providerId == src.providerId && selectedSource?.audioType == src.audioType
                            val audioBadge = when {
                                src.audioLabel.isNotBlank() -> " • ${src.audioLabel}"
                                src.audioType == "dub" -> " • Dublaj"
                                src.audioType == "sub" -> " • Altyazı"
                                else -> ""
                            }
                            TvChip(
                                label = "${src.providerName} (${src.quality.ifBlank { "HD" }}$audioBadge)",
                                selected = isSel,
                                onClick = { selectedSource = src }
                            )
                        }
                    }
                }
            }
        }

        // Cast & Crew Row
        if (det.cast.isNotEmpty()) {
            item(key = "cast") {
                Column(modifier = Modifier.padding(top = 18.dp)) {
                    Text(
                        text = "Oyuncular",
                        color = AtlasColors.TextPrimary,
                        fontSize = if (isTv) 20.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = if (isTv) 22.dp else 16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = if (isTv) 22.dp else 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(det.cast, key = { "${it.id}:${it.name}" }) { member ->
                            CastMemberCard(
                                member = member,
                                isTv = isTv,
                                onClick = { onOpenPerson(member.id, member.name) }
                            )
                        }
                    }
                }
            }
        }

        // Seasons & Episodes
        if (isSeries && det.seasons.isNotEmpty()) {
            item(key = "seasons") {
                Column(modifier = Modifier.padding(top = 18.dp, start = if (isTv) 22.dp else 16.dp, end = if (isTv) 22.dp else 16.dp)) {
                    Text("Bölümler", color = AtlasColors.TextPrimary, fontSize = if (isTv) 20.sp else 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(det.seasons, key = { it.seasonNumber }) { s ->
                            TvChip(
                                label = "${s.seasonNumber}. Sezon",
                                selected = selectedSeason == s.seasonNumber,
                                onClick = {
                                    selectedSeason = s.seasonNumber
                                    scope.launch {
                                        loadingEpisodes = true
                                        episodes = runCatching {
                                            app.repository.getSeasonEpisodes(det.id, s.seasonNumber)
                                        }.getOrDefault(emptyList())
                                        loadingEpisodes = false
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (loadingEpisodes) {
                item(key = "ep_loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AtlasColors.Accent)
                    }
                }
            } else {
                items(episodes, key = { "${it.seasonNumber}:${it.episodeNumber}" }) { ep ->
                    val epArgs = PlaybackArgs(
                        title = det.title,
                        subtitle = "S${ep.seasonNumber} • E${ep.episodeNumber} — ${ep.name}",
                        mediaType = det.type,
                        tmdbId = det.id,
                        originalTitle = det.originalTitle,
                        year = det.year,
                        season = ep.seasonNumber,
                        episode = ep.episodeNumber,
                        totalEpisodes = episodes.size.coerceAtLeast(1),
                        provider = selectedSource?.providerId.orEmpty(),
                        audio = selectedSource?.audioType.orEmpty(),
                        posterUrl = det.posterUrl,
                        backdropUrl = det.backdropUrl,
                        seasonEpisodeCounts = det.seasons.associate { it.seasonNumber to it.episodeCount }.filterValues { it > 0 }
                    )
                    val epDl = offlineDownloads.firstOrNull { it.id == epArgs.resumeKey() }
                    EpisodeRow(
                        episode = ep,
                        isTv = isTv,
                        downloadedItem = epDl,
                        onClick = { onPlay(epArgs) },
                        onShareClick = { shareEpisode(ep) },
                        onDownloadClick = {
                            if (epDl != null && File(epDl.filePath).exists() && File(epDl.filePath).length() > 1024L) {
                                onPlay(epDl.toPlaybackArgs())
                            } else {
                                startOfflineDownload(epArgs)
                            }
                        }
                    )
                }
            }
        }

        // TMDB Recommendations
        if (det.recommendations.isNotEmpty()) {
            item(key = "recommendations") {
                Spacer(modifier = Modifier.height(16.dp))
                MediaCarousel(
                    title = "Benzer Öneriler",
                    items = det.recommendations,
                    onItemClick = onOpenDetails,
                    isTv = isTv
                )
            }
        }
    }

    if (showCollectionPicker) {
        AlertDialog(
            onDismissRequest = { showCollectionPicker = false },
            title = { Text("Koleksiyonlara ekle") },
            text = {
                Column {
                    if (collections.isEmpty()) {
                        Text("Henüz koleksiyon yok. Kitaplık bölümünden bir koleksiyon oluşturun.")
                    } else {
                        Text("${summary.title} için koleksiyon seçin:", color = AtlasColors.TextSecondary)
                        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                            items(collections, key = { it.id }) { collection ->
                                val containsItem = collection.items.any { it.id == summary.id && it.type == summary.type }
                                TextButton(onClick = {
                                    scope.launch {
                                        if (containsItem) app.settings.removeItemFromCollection(collection.id, summary)
                                        else app.settings.addItemToCollection(collection.id, summary)
                                    }
                                }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (containsItem) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(collection.name)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollectionPicker = false }) { Text("Bitti") }
            }
        )
    }
}

@Composable
private fun CastMemberCard(
    member: CastMember,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tween(75),
        label = "castScale"
    )
    val avatarSize = if (isTv) 86.dp else 74.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(if (isTv) 104.dp else 90.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
            .padding(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = AtlasColors.SurfaceVariant,
            border = if (focused) BorderStroke(2.5.dp, AtlasColors.Accent) else BorderStroke(1.dp, AtlasColors.CardBorder),
            modifier = Modifier.size(avatarSize)
        ) {
            if (member.profileUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(member.profileUrl).size(200, 200).build(),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = AtlasColors.TextSecondary)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            color = AtlasColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (member.character.isNotBlank()) {
            Text(
                text = member.character,
                color = AtlasColors.TextSecondary,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: TMDBEpisode,
    isTv: Boolean,
    downloadedItem: OfflineDownloadItem?,
    onClick: () -> Unit,
    onShareClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.018f else 1f,
        animationSpec = tween(75),
        label = "epScale"
    )
    val stillReq = remember(episode.stillUrl) {
        ImageRequest.Builder(context)
            .data(episode.stillUrl)
            .size(360, 200)
            .build()
    }

    Surface(
        shape = AtlasShapes.Control,
        color = if (focused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
        border = if (focused) BorderStroke(2.5.dp, AtlasColors.Accent) else BorderStroke(1.dp, AtlasColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(if (isTv) 152.dp else 120.dp)
                    .height(if (isTv) 86.dp else 68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AtlasColors.SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (episode.stillUrl.isNotBlank()) {
                    AsyncImage(
                        model = stillReq,
                        contentDescription = episode.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.name.ifBlank { "Bölüm ${episode.episodeNumber}" }}",
                    color = AtlasColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = episode.overview,
                        color = AtlasColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            TvIconButton(
                icon = Icons.Default.Share,
                contentDescription = "Bölümü paylaş",
                onClick = onShareClick,
                size = 36.dp,
                iconSize = 18.dp
            )
            if (!isTv) {
                Spacer(modifier = Modifier.width(6.dp))
                TvIconButton(
                    icon = if (downloadedItem != null) Icons.Default.DownloadDone else Icons.Default.Download,
                    contentDescription = "İndir",
                    onClick = onDownloadClick,
                    size = 36.dp,
                    iconSize = 18.dp,
                    containerColor = if (downloadedItem != null) AtlasColors.Accent.copy(alpha = 0.22f) else AtlasColors.SurfaceVariant
                )
            }
        }
    }
}
