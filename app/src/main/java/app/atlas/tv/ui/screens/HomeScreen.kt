package app.atlas.tv.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.TMDBHomeResponse
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.ui.components.HeroBanner
import app.atlas.tv.ui.components.MediaCarousel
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
    val scope = rememberCoroutineScope()

    var homeData by remember { mutableStateOf<TMDBHomeResponse?>(null) }
    var libraryItems by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ATLAS",
                    color = AtlasColors.Accent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    onClick = onOpenSettings,
                    color = AtlasColors.SurfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, AtlasColors.CardBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.serverMode == ServerMode.ON_DEVICE) Icons.Default.PhoneAndroid else Icons.Default.Cloud,
                            contentDescription = null,
                            tint = AtlasColors.Sky,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (settings.serverMode == ServerMode.ON_DEVICE) {
                                "Cihaz İçi :${settings.localPort}"
                            } else {
                                settings.externalUrl.removePrefix("http://").removePrefix("https://")
                            },
                            color = AtlasColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { scope.launch { loadData(withStartupRetry = false) } },
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = AtlasColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { scope.launch { loadData(withStartupRetry = false) } },
                            colors = ButtonDefaults.buttonColors(containerColor = AtlasColors.Accent)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tekrar Dene")
                        }
                        OutlinedButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sunucu Ayarları", color = Color.White)
                        }
                    }
                }
            }
        } else {
            val data = homeData ?: return
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                data.hero?.let { hero ->
                    item(key = "hero") {
                        HeroBanner(
                            item = hero,
                            isTv = isTv,
                            onPlayClick = {
                                onPlayNow(
                                    PlaybackArgs(
                                        title = hero.title,
                                        mediaType = hero.type,
                                        tmdbId = hero.id,
                                        originalTitle = hero.originalTitle,
                                        year = hero.year,
                                        season = 1,
                                        episode = 1
                                    )
                                )
                            },
                            onDetailsClick = { onOpenDetails(hero) }
                        )
                    }
                }

                if (libraryItems.isNotEmpty()) {
                    item(key = "library") {
                        MediaCarousel("Kitaplığım", libraryItems, onOpenDetails, isTv)
                    }
                }
                item(key = "trending") {
                    MediaCarousel("Haftanın Trendleri", data.trending, onOpenDetails, isTv)
                }
                item(key = "pop_movies") {
                    MediaCarousel("Popüler Filmler", data.popularMovies, onOpenDetails, isTv)
                }
                item(key = "pop_series") {
                    MediaCarousel("Popüler Diziler", data.popularSeries, onOpenDetails, isTv)
                }
                item(key = "pop_anime") {
                    MediaCarousel("Popüler Animeler", data.popularAnime, onOpenDetails, isTv)
                }
                item(key = "top_movies") {
                    MediaCarousel("En Yüksek Puanlı Filmler", data.topRatedMovies, onOpenDetails, isTv)
                }
                item(key = "top_series") {
                    MediaCarousel("En Yüksek Puanlı Diziler", data.topRatedSeries, onOpenDetails, isTv)
                }
            }
        }
    }
}
