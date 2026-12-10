package app.atlas.tv.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.atlas.tv.AtlasApp
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject

private data class RadioStationItem(
    val id: String,
    val name: String,
    val genre: String,
    val country: String,
    val url: String,
    val enabled: Boolean
)

@Composable
fun RadioScreen(isTv: Boolean = false) {
    val app = AtlasApp.instance
    val context = LocalContext.current
    val player = remember(context) { ExoPlayer.Builder(context).build() }
    val scope = rememberCoroutineScope()
    var stations by remember { mutableStateOf<List<RadioStationItem>>(emptyList()) }
    var selectedStation by remember { mutableStateOf<RadioStationItem?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isLoading = true
        runCatching {
            withContext(Dispatchers.IO) {
                val root = JSONObject(app.repository.serverApiRequest("api/radio"))
                val array = root.optJSONArray("stations")
                buildList {
                    if (array != null) for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        add(RadioStationItem(
                            id = item.optString("id"),
                            name = item.optString("name", "İsimsiz istasyon"),
                            genre = item.optString("genre"),
                            country = item.optString("country"),
                            url = item.optString("url"),
                            enabled = item.optBoolean("enabled", true)
                        ))
                    }
                }
            }
        }.onSuccess { stations = it.filter { station -> station.enabled && station.url.isNotBlank() } }
            .onFailure { error = "İstasyonlar yüklenemedi: ${it.message}" }
        isLoading = false
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(playbackException: PlaybackException) {
                error = "Radyo yayını açılamadı: ${playbackException.message ?: "akış hatası"}"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Column(
        Modifier.fillMaxSize().background(AtlasColors.Background)
            .padding(horizontal = if (isTv) 26.dp else 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Radio, contentDescription = null, tint = AtlasColors.Accent, modifier = Modifier.padding(4.dp))
            Column(Modifier.weight(1f)) {
                Text("Radyo", color = AtlasColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Atlas Sunucusu üzerinden internet radyolarını dinleyin", color = AtlasColors.TextSecondary, fontSize = 13.sp)
            }
            if (isLoading) CircularProgressIndicator(color = AtlasColors.Accent)
            TvPillButton(text = "Yenile", icon = Icons.Default.Refresh, onClick = {
                error = null
                isLoading = true
                // Re-run by loading directly; the screen remains native and server credentials are applied by the repository.
                scope.launch {
                    runCatching {
                        val root = JSONObject(app.repository.serverApiRequest("api/radio"))
                        val array = root.optJSONArray("stations")
                        buildList {
                            if (array != null) for (index in 0 until array.length()) {
                                val item = array.optJSONObject(index) ?: continue
                                add(RadioStationItem(item.optString("id"), item.optString("name", "İsimsiz istasyon"), item.optString("genre"), item.optString("country"), item.optString("url"), item.optBoolean("enabled", true)))
                            }
                        }
                    }.onSuccess { stations = it.filter { station -> station.enabled && station.url.isNotBlank() } }
                        .onFailure { error = "İstasyonlar yüklenemedi: ${it.message}" }
                    isLoading = false
                }
            })
        }
        error?.let { Text(it, color = AtlasColors.Error, fontSize = 13.sp) }
        selectedStation?.let { station ->
            Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = androidx.compose.foundation.BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvPillButton(
                        text = if (isPlaying) "Duraklat" else "Oynat",
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        primary = true,
                        onClick = { if (player.isPlaying) player.pause() else player.play() }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • "), color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
        if (stations.isEmpty() && !isLoading && error == null) {
            Text("Etkin radyo istasyonu bulunamadı. Sunucu ayarlarından istasyon ekleyebilirsiniz.", color = AtlasColors.TextSecondary)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(stations, key = { it.id }) { station ->
                val selected = selectedStation?.id == station.id
                Surface(
                    shape = AtlasShapes.Card,
                    color = if (selected) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                    border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AtlasColors.Accent else AtlasColors.CardBorder),
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedStation = station
                        error = null
                        player.setMediaItem(MediaItem.fromUri(Uri.parse(station.url)))
                        player.prepare()
                        player.playWhenReady = true
                    }
                ) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (selected && isPlaying) Icons.Default.Pause else Icons.Default.Radio, contentDescription = null, tint = AtlasColors.Accent)
                        Column(Modifier.weight(1f)) {
                            Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • ").ifBlank { "Canlı yayın" }, color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                        if (selected) Text("ŞİMDİ ÇALIYOR", color = AtlasColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
