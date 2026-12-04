package app.atlas.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.DiscoveredSource
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.TMDBEpisode
import app.atlas.tv.data.TMDBFullDetails
import app.atlas.tv.ui.components.MediaCarousel
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.mediaTypeLabel
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    mediaType: String,
    tmdbId: Int,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onPlay: (PlaybackArgs) -> Unit
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()

    var details by remember { mutableStateOf<TMDBFullDetails?>(null) }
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

    LaunchedEffect(mediaType, tmdbId) {
        loading = true
        errorMsg = null
        sources = emptyList()
        selectedSource = null
        try {
            val det = app.repository.getDetails(mediaType, tmdbId)
            details = det
            episodes = det.episodes
            if (det.seasons.isNotEmpty()) {
                selectedSeason = det.seasons.first().seasonNumber
            }
            val lib = runCatching { app.repository.getLibrary() }.getOrDefault(emptyList())
            inLibrary = lib.any { it.tmdbId == det.id }
            resumeMs = app.settings.getResumePosition("${det.type}:${det.id}:s1e1")
            loading = false

            // Pre-warm /api/sources in the background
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
                OutlinedButton(onClick = onBack) { Text("Geri Dön", color = Color.White) }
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
                                    AtlasColors.Background.copy(alpha = 0.7f),
                                    AtlasColors.Background
                                )
                            )
                        )
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = Color.White)
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = AtlasColors.Accent, shape = RoundedCornerShape(6.dp)) {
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
                }
            }
        }

        // Action Buttons & Overview
        item(key = "actions") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            val epNum = episodes.firstOrNull()?.episodeNumber ?: 1
                            onPlay(
                                PlaybackArgs(
                                    title = det.title,
                                    subtitle = if (isSeries) "S${selectedSeason} • E${epNum}" else det.year,
                                    mediaType = det.type,
                                    tmdbId = det.id,
                                    originalTitle = det.originalTitle,
                                    year = det.year,
                                    season = selectedSeason,
                                    episode = epNum,
                                    totalEpisodes = episodes.size.coerceAtLeast(1),
                                    provider = selectedSource?.providerId.orEmpty(),
                                    audio = selectedSource?.audioType.orEmpty()
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AtlasColors.Accent)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        val resumeText = if (!isSeries && resumeMs > 10_000L) {
                            val mins = (resumeMs / 60000L)
                            val secs = (resumeMs / 1000L) % 60L
                            String.format("Devam Et (%d:%02d)", mins, secs)
                        } else if (isSeries) {
                            "1. Bölümü İzle"
                        } else {
                            "İzle"
                        }
                        Text(resumeText, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                if (inLibrary) {
                                    val libId = "${if (det.type == "movie") "movie" else "tv"}:${det.id}"
                                    if (app.repository.removeFromLibrary(libId)) inLibrary = false
                                } else {
                                    if (app.repository.addToLibrary(summary)) inLibrary = true
                                }
                            }
                        },
                        border = BorderStroke(1.dp, AtlasColors.CardBorder)
                    ) {
                        Icon(
                            imageVector = if (inLibrary) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = null,
                            tint = if (inLibrary) AtlasColors.Success else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (inLibrary) "Kitaplıkta" else "Kitaplığa Ekle", color = Color.White)
                    }
                }

                if (det.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(det.overview, color = AtlasColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                }

                // Discovered Sources Preview
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kaynaklar:", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sources) { src ->
                            val isSel = selectedSource?.providerId == src.providerId && selectedSource?.audioType == src.audioType
                            val audioBadge = when {
                                src.audioLabel.isNotBlank() -> " • ${src.audioLabel}"
                                src.audioType == "dub" -> " • Dublaj"
                                src.audioType == "sub" -> " • Altyazı"
                                else -> ""
                            }
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedSource = src },
                                label = { Text("${src.providerName} (${src.quality.ifBlank { "HD" }}$audioBadge)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AtlasColors.Accent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // Seasons & Episodes
        if (isSeries && det.seasons.isNotEmpty()) {
            item(key = "seasons") {
                Column(modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp)) {
                    Text("Bölümler", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(det.seasons, key = { it.seasonNumber }) { s ->
                            FilterChip(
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
                                },
                                label = { Text("${s.seasonNumber}. Sezon") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AtlasColors.Accent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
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
                    EpisodeRow(
                        episode = ep,
                        onClick = {
                            onPlay(
                                PlaybackArgs(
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
                                    audio = selectedSource?.audioType.orEmpty()
                                )
                            )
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
}

@Composable
private fun EpisodeRow(
    episode: TMDBEpisode,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AtlasColors.Surface,
        border = if (focused) BorderStroke(2.dp, AtlasColors.Accent) else BorderStroke(1.dp, AtlasColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AtlasColors.SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (episode.stillUrl.isNotBlank()) {
                    AsyncImage(
                        model = episode.stillUrl,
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
                    color = Color.White,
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
        }
    }
}
