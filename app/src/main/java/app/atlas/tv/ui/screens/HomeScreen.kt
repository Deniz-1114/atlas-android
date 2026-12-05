package app.atlas.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.R
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.TMDBHomeResponse
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.ui.components.ContinueWatchingCarousel
import app.atlas.tv.ui.components.HeroBanner
import app.atlas.tv.ui.components.MediaCarousel
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    isTv: Boolean,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onPlayNow: (PlaybackArgs) -> Unit,
    onOpenSettings: () -> Unit
) {
    val app = AtlasApp.instance
    val settings by app.settings.settingsFlow.collectAsState(initial = AtlasSettings())
    val continueWatching by app.settings.continueWatchingFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var homeData by remember { mutableStateOf<TMDBHomeResponse?>(null) }
    var libraryItems by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var selectedGenre by remember { mutableStateOf("Tümü") }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val heroPlayFocus = remember { FocusRequester() }

    suspend fun loadData(withStartupRetry: Boolean) {
        loading = true
        errorMsg = null
        var attempt = 0
        val maxAttempts = if (withStartupRetry) 5 else 1
        while (attempt < maxAttempts) {
            try {
                val h = app.repository.getHome()
                val lib = runCatching { app.repository.getLibrary().map { it.toSummary() } }.getOrDefault(emptyList())
                homeData = h
                libraryItems = lib
                loading = false
                errorMsg = null
                return
            } catch (e: Exception) {
                attempt++
                if (attempt >= maxAttempts) {
                    loading = false
                    errorMsg = e.message ?: "Sunucuya bağlanılamadı"
                    return
                }
                delay(750)
            }
        }
    }

    LaunchedEffect(settings.serverMode, settings.externalUrl, settings.localPort) {
        loadData(withStartupRetry = true)
    }

    LaunchedEffect(isTv, homeData?.hero?.id) {
        if (isTv && homeData?.hero != null) {
            runCatching { heroPlayFocus.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isTv) {
                    Image(
                        painter = painterResource(id = R.drawable.atlas_logo),
                        contentDescription = "Atlas",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ATLAS",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                val modeLabel = if (settings.serverMode == ServerMode.ON_DEVICE) {
                    "Cihaz İçi :${settings.localPort}"
                } else {
                    settings.externalUrl.removePrefix("http://").removePrefix("https://")
                }
                TvPillButton(
                    text = modeLabel,
                    icon = if (settings.serverMode == ServerMode.ON_DEVICE) Icons.Default.PhoneAndroid else Icons.Default.Cloud,
                    primary = false,
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            TvIconButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Yenile",
                onClick = { scope.launch { loadData(withStartupRetry = false) } },
                size = 38.dp,
                iconSize = 18.dp
            )
        }

        if (loading && homeData == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AtlasColors.Accent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Atlas içerikleri yükleniyor...", color = AtlasColors.TextSecondary)
                }
            }
        } else if (errorMsg != null && homeData == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Sunucu Bağlantı Hatası",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        color = AtlasColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvPillButton(
                            text = "Tekrar Dene",
                            icon = Icons.Default.Refresh,
                            primary = true,
                            onClick = { scope.launch { loadData(withStartupRetry = false) } }
                        )
                        TvPillButton(
                            text = "Sunucu Ayarları",
                            icon = Icons.Default.Settings,
                            primary = false,
                            onClick = onOpenSettings
                        )
                    }
                }
            }
        } else {
            val data = homeData ?: return
            val allUnique = remember(data) {
                (data.trending + data.popularMovies + data.popularSeries + data.popularAnime + data.topRatedMovies + data.topRatedSeries)
                    .distinctBy { "${it.type}:${it.id}" }
            }
            val availableGenres = remember(allUnique) {
                val counts = linkedMapOf<String, Int>()
                allUnique.forEach { item ->
                    item.genres.forEach { g ->
                        if (g.isNotBlank()) counts[g] = (counts[g] ?: 0) + 1
                    }
                }
                val top = counts.entries.sortedByDescending { it.value }.map { it.key }.take(10)
                if (top.isNotEmpty()) listOf("Tümü") + top
                else listOf("Tümü", "Aksiyon", "Komedi", "Dram", "Bilim Kurgu", "Korku", "Animasyon", "Gerilim")
            }
            val genreMatches = remember(allUnique, selectedGenre) {
                if (selectedGenre == "Tümü") emptyList()
                else allUnique.filter { item ->
                    item.genres.any { it.equals(selectedGenre, ignoreCase = true) } ||
                        (selectedGenre == "Animasyon" && item.type == "anime")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                data.hero?.let { hero ->
                    item(key = "hero", contentType = "hero") {
                        HeroBanner(
                            item = hero,
                            isTv = isTv,
                            playFocusRequester = if (isTv) heroPlayFocus else null,
                            onPlayClick = {
                                onPlayNow(
                                    PlaybackArgs(
                                        title = hero.title,
                                        mediaType = hero.type,
                                        tmdbId = hero.id,
                                        originalTitle = hero.originalTitle,
                                        year = hero.year,
                                        season = 1,
                                        episode = 1,
                                        posterUrl = hero.posterUrl,
                                        backdropUrl = hero.backdropUrl
                                    )
                                )
                            },
                            onDetailsClick = { onOpenDetails(hero) }
                        )
                    }
                }

                item(key = "genre_chips", contentType = "chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = if (isTv) 22.dp else 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableGenres, key = { it }) { g ->
                            TvChip(
                                label = g,
                                selected = selectedGenre == g,
                                onClick = { selectedGenre = g }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (selectedGenre != "Tümü") {
                    item(key = "genre_all", contentType = "carousel") {
                        val movies = genreMatches.filter { it.type == "movie" }
                        val series = genreMatches.filter { it.type != "movie" }
                        Column {
                            if (movies.isNotEmpty()) {
                                MediaCarousel("$selectedGenre Filmleri", movies, onOpenDetails, isTv)
                            }
                            if (series.isNotEmpty()) {
                                MediaCarousel("$selectedGenre Dizileri & Animeler", series, onOpenDetails, isTv)
                            }
                            if (genreMatches.isEmpty()) {
                                Text(
                                    text = "Bu türde öne çıkan içerik bulunamadı.",
                                    color = AtlasColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 16.dp)
                                )
                            }
                        }
                    }
                } else {
                    if (continueWatching.isNotEmpty()) {
                        item(key = "continue_watching", contentType = "carousel") {
                            ContinueWatchingCarousel(
                                items = continueWatching,
                                onResumeClick = { entry -> onPlayNow(entry.toPlaybackArgs()) },
                                onRemoveClick = { entry ->
                                    scope.launch { app.settings.removeContinueWatching(entry.key) }
                                },
                                isTv = isTv
                            )
                        }
                    }
                    if (libraryItems.isNotEmpty()) {
                        item(key = "library", contentType = "carousel") {
                            MediaCarousel("Kitaplığım", libraryItems, onOpenDetails, isTv)
                        }
                    }
                    item(key = "trending", contentType = "carousel") {
                        MediaCarousel("Haftanın Trendleri", data.trending, onOpenDetails, isTv)
                    }
                    item(key = "pop_movies", contentType = "carousel") {
                        MediaCarousel("Popüler Filmler", data.popularMovies, onOpenDetails, isTv)
                    }
                    item(key = "pop_series", contentType = "carousel") {
                        MediaCarousel("Popüler Diziler", data.popularSeries, onOpenDetails, isTv)
                    }
                    item(key = "pop_anime", contentType = "carousel") {
                        MediaCarousel("Popüler Animeler", data.popularAnime, onOpenDetails, isTv)
                    }
                    item(key = "top_movies", contentType = "carousel") {
                        MediaCarousel("En Yüksek Puanlı Filmler", data.topRatedMovies, onOpenDetails, isTv)
                    }
                    item(key = "top_series", contentType = "carousel") {
                        MediaCarousel("En Yüksek Puanlı Diziler", data.topRatedSeries, onOpenDetails, isTv)
                    }
                }
            }
        }
    }
}
