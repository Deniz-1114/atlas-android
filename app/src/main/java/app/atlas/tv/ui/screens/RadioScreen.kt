package app.atlas.tv.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.atlas.tv.AtlasApp
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

private data class RadioStationItem(
    val id: String,
    val name: String,
    val genre: String,
    val country: String,
    val url: String,
    val enabled: Boolean
)

private fun parseRadioStations(response: String): List<RadioStationItem> {
    val stations = JSONObject(response).optJSONArray("stations") ?: return emptyList()
    return buildList {
        for (index in 0 until stations.length()) {
            val item = stations.optJSONObject(index) ?: continue
            add(RadioStationItem(
                id = item.optString("id"), name = item.optString("name", "İsimsiz istasyon"),
                genre = item.optString("genre"), country = item.optString("country"),
                url = item.optString("url"), enabled = item.optBoolean("enabled", true)
            ))
        }
    }.filter { it.id.isNotBlank() && it.enabled && it.url.isNotBlank() }
}

@Composable
fun RadioScreen(isTv: Boolean = false) {
    val app = AtlasApp.instance
    val context = LocalContext.current
    val player = remember(context) { ExoPlayer.Builder(context).build() }
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { context.getSharedPreferences("radio_preferences", android.content.Context.MODE_PRIVATE) }
    var stations by remember { mutableStateOf<List<RadioStationItem>>(emptyList()) }
    var favorites by remember { mutableStateOf(preferences.getStringSet("favorites", emptySet()).orEmpty().toSet()) }
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedStation by remember { mutableStateOf<RadioStationItem?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadStations() {
        scope.launch {
            isLoading = true
            error = null
            runCatching { withContext(Dispatchers.IO) { parseRadioStations(app.repository.serverApiRequest("api/radio")) } }
                .onSuccess { loaded ->
                    stations = loaded
                    selectedStation = selectedStation?.let { current -> loaded.find { it.id == current.id } }
                }
                .onFailure { error = "İstasyonlar yüklenemedi: ${it.message ?: "bağlantı hatası"}" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadStations() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(playbackException: PlaybackException) {
                error = "Radyo yayını açılamadı: ${playbackException.message ?: "akış hatası"}"
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    val filteredStations = remember(stations, favorites, favoritesOnly, query) {
        val term = query.trim().lowercase(Locale.forLanguageTag("tr"))
        stations.filter { station ->
            (!favoritesOnly || station.id in favorites) &&
                (term.isBlank() || listOf(station.name, station.genre, station.country).any { it.lowercase(Locale.forLanguageTag("tr")).contains(term) })
        }
    }

    Column(
        Modifier.fillMaxSize().background(AtlasColors.Background)
            .padding(horizontal = if (isTv) 26.dp else 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Radio, contentDescription = null, tint = AtlasColors.Accent)
            Column(Modifier.weight(1f)) {
                Text("Radyo", color = AtlasColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("İstasyonları arayın, favorilerinize ekleyin ve dinleyin", color = AtlasColors.TextSecondary, fontSize = 13.sp)
            }
            if (isLoading) CircularProgressIndicator(color = AtlasColors.Accent)
            TvPillButton(text = "Yenile", icon = Icons.Default.Refresh, onClick = { loadStations() })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f),
                singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Ara") },
                placeholder = { Text("İstasyon, tür veya ülke ara") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AtlasColors.TextPrimary, unfocusedTextColor = AtlasColors.TextPrimary,
                    focusedBorderColor = AtlasColors.Accent, unfocusedBorderColor = AtlasColors.CardBorder,
                    focusedLeadingIconColor = AtlasColors.Accent, unfocusedLeadingIconColor = AtlasColors.TextSecondary,
                    focusedPlaceholderColor = AtlasColors.TextSecondary, unfocusedPlaceholderColor = AtlasColors.TextSecondary,
                    cursorColor = AtlasColors.Accent
                ), shape = AtlasShapes.Card
            )
            TvPillButton(
                text = if (favoritesOnly) "Tüm istasyonlar" else "Favoriler (${favorites.size})",
                icon = Icons.Default.Favorite,
                primary = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly }
            )
        }
        error?.let { Text(it, color = AtlasColors.Error, fontSize = 13.sp) }
        selectedStation?.let { station ->
            Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvPillButton(text = if (isPlaying) "Duraklat" else "Oynat", icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, primary = true,
                        onClick = { if (player.isPlaying) player.pause() else { player.playWhenReady = true; player.play() } })
                    Column(Modifier.weight(1f)) {
                        Text("Şimdi çalıyor", color = AtlasColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • ").ifBlank { "Canlı yayın" }, color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = {
                        val next = favorites.toMutableSet().apply { if (!add(station.id)) remove(station.id) }.toSet()
                        favorites = next
                        preferences.edit().putStringSet("favorites", next).apply()
                    }) { Icon(if (station.id in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favoriyi değiştir", tint = AtlasColors.Accent) }
                }
            }
        }
        if (filteredStations.isEmpty() && !isLoading && error == null) {
            Text(
                when { stations.isEmpty() -> "Etkin radyo istasyonu bulunamadı. Sunucu ayarlarından istasyon ekleyebilirsiniz."; favoritesOnly && query.isBlank() -> "Henüz favori istasyonunuz yok."; else -> "Aramanızla eşleşen istasyon bulunamadı." },
                color = AtlasColors.TextSecondary
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(filteredStations, key = { it.id }) { station ->
                val selected = selectedStation?.id == station.id
                val favorite = station.id in favorites
                Surface(
                    shape = AtlasShapes.Card,
                    color = if (selected) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AtlasColors.Accent else AtlasColors.CardBorder),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (selected && player.isPlaying) player.pause() else {
                            selectedStation = station
                            error = null
                            player.setMediaItem(MediaItem.fromUri(Uri.parse(station.url)))
                            player.prepare()
                            player.playWhenReady = true
                        }
                    }
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (selected && isPlaying) Icons.Default.Pause else Icons.Default.Radio, contentDescription = null, tint = AtlasColors.Accent)
                        Column(Modifier.weight(1f)) {
                            Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • ").ifBlank { "Canlı yayın" }, color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                        if (selected) Text("ÇALIYOR", color = AtlasColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            val next = favorites.toMutableSet().apply { if (!add(station.id)) remove(station.id) }.toSet()
                            favorites = next
                            preferences.edit().putStringSet("favorites", next).apply()
                        }) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = if (favorite) "Favorilerden çıkar" else "Favorilere ekle", tint = if (favorite) AtlasColors.Accent else AtlasColors.TextSecondary) }
                    }
                }
            }
        }
    }
}
