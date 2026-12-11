package app.atlas.tv.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.SpotifyClient
import app.atlas.tv.data.SpotifyPlaylist
import app.atlas.tv.data.SpotifyPlaylistTrack
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val streamUrl: String,
    val thumbnail: String = ""
)

private data class MusicRadioStation(val id: String, val name: String, val genre: String, val country: String, val url: String)
private data class RecommendationShelf(val title: String, val tracks: List<MusicTrack>)
private enum class MusicSection(val label: String) { YOUTUBE("YouTube"), SPOTIFY("Spotify"), RADIO("Radyo"), FAVORITES("Favoriler") }

private fun parseTracks(raw: String): List<MusicTrack> {
    val array = JSONObject(raw).optJSONArray("results") ?: return emptyList()
    return buildList {
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("video_id")
            if (id.isBlank()) continue
            add(MusicTrack(id, item.optString("title", "İsimsiz parça"), item.optString("author"), item.optInt("duration_seconds"), item.optString("stream_url"), item.optString("thumbnail")))
        }
    }
}

private fun parseStoredTracks(raw: String): List<MusicTrack> = runCatching {
    val array = JSONArray(raw)
    buildList {
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isNotBlank()) add(MusicTrack(id, item.optString("title"), item.optString("artist"), item.optInt("duration"), item.optString("stream"), item.optString("thumbnail")))
        }
    }
}.getOrDefault(emptyList())

private fun encodeTracks(tracks: Collection<MusicTrack>): String = JSONArray().apply {
    tracks.forEach { track ->
        put(JSONObject().put("id", track.id).put("title", track.title).put("artist", track.artist)
            .put("duration", track.durationSeconds).put("stream", track.streamUrl).put("thumbnail", track.thumbnail))
    }
}.toString()

private fun parseMusicStations(raw: String): List<MusicRadioStation> {
    val array = JSONObject(raw).optJSONArray("stations") ?: return emptyList()
    return buildList {
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isNotBlank() && item.optBoolean("enabled", true) && item.optString("url").isNotBlank()) {
                add(MusicRadioStation(id, item.optString("name", "İsimsiz istasyon"), item.optString("genre"), item.optString("country"), item.optString("url")))
            }
        }
    }
}

@Composable
private fun RecommendationTrackCard(
    track: MusicTrack,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit
) {
    Surface(
        modifier = Modifier.width(158.dp).clickable(onClick = onPlay),
        shape = AtlasShapes.Card,
        color = AtlasColors.Surface,
        border = BorderStroke(1.dp, AtlasColors.CardBorder)
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(102.dp)) {
                if (track.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = track.thumbnail,
                        contentDescription = "${track.title} albüm kapağı",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(AtlasColors.SurfaceVariant, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = AtlasColors.Accent)
                    }
                }
                IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                        tint = if (isFavorite) AtlasColors.Accent else AtlasColors.TextPrimary)
                }
            }
            Text(track.title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 2, fontSize = 13.sp)
            Text(track.artist.ifBlank { "YouTube" }, color = AtlasColors.TextSecondary, maxLines = 1, fontSize = 11.sp)
        }
    }
}

@Composable
fun MusicScreen(isTv: Boolean = false) {
    val app = AtlasApp.instance
    val context = LocalContext.current
    val player = remember(context) {
        val dataSourceFactory = OkHttpDataSource.Factory(app.repository.httpClient)
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory)).build()
    }
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("music_preferences", android.content.Context.MODE_PRIVATE) }
    var section by remember { mutableStateOf(MusicSection.YOUTUBE) }
    var query by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var recommendationShelves by remember { mutableStateOf<List<RecommendationShelf>>(emptyList()) }
    var stations by remember { mutableStateOf<List<MusicRadioStation>>(emptyList()) }
    var spotifyConnected by remember { mutableStateOf(false) }
    var spotifyPlaylists by remember { mutableStateOf<List<SpotifyPlaylist>>(emptyList()) }
    var spotifyTracks by remember { mutableStateOf<List<SpotifyPlaylistTrack>>(emptyList()) }
    var selectedPlaylist by remember { mutableStateOf<SpotifyPlaylist?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var lyricText by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var lyricLoading by remember { mutableStateOf(false) }
    var playbackPosition by remember { mutableLongStateOf(0L) }
    val spotifyMessage by SpotifyClient.authMessage.collectAsState()
    var savedTracks by remember { mutableStateOf(parseStoredTracks(prefs.getString("saved_tracks", "[]").orEmpty()).associateBy { it.id }) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("track_favorites", emptySet()).orEmpty().toSet()) }
    var recent by remember { mutableStateOf(prefs.getString("recent_tracks", "").orEmpty().split('\n').filter(String::isNotBlank).distinct().take(20)) }
    var selected by remember { mutableStateOf<MusicTrack?>(null) }
    var selectedStation by remember { mutableStateOf<MusicRadioStation?>(null) }
    var playing by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun searchMusic(term: String = query) {
        val clean = term.trim()
        if (clean.isBlank()) return
        scope.launch {
            loading = true
            error = null
            runCatching {
                withContext(Dispatchers.IO) {
                    parseTracks(app.repository.serverApiRequest("api/music/search?q=${Uri.encode(clean)}&limit=20"))
                }
            }.onSuccess { result ->
                tracks = result
                query = clean
            }.onFailure { error = "Müzik aranamadı: ${it.message ?: "bağlantı hatası"}" }
            loading = false
        }
    }

    fun loadRadio() {
        scope.launch {
            loading = true
            error = null
            runCatching { withContext(Dispatchers.IO) { parseMusicStations(app.repository.serverApiRequest("api/radio")) } }
                .onSuccess { stations = it }
                .onFailure { error = "Radyo istasyonları yüklenemedi: ${it.message ?: "bağlantı hatası"}" }
            loading = false
        }
    }

    fun loadSpotifyPlaylists() {
        scope.launch {
            loading = true
            error = null
            runCatching { SpotifyClient.loadPlaylists(context) }
                .onSuccess { spotifyConnected = true; spotifyPlaylists = it }
                .onFailure { error = "Spotify listeleri yüklenemedi: ${it.message ?: "bağlantı hatası"}" }
            loading = false
        }
    }

    fun loadSpotifyPlaylist(playlist: SpotifyPlaylist) {
        selectedPlaylist = playlist
        spotifyTracks = emptyList()
        scope.launch {
            loading = true
            error = null
            runCatching { SpotifyClient.loadPlaylistTracks(context, playlist.id) }
                .onSuccess { spotifyTracks = it }
                .onFailure { error = "Çalma listesi açılamadı: ${it.message ?: "bağlantı hatası"}" }
            loading = false
        }
    }

    fun loadLyrics(track: MusicTrack) {
        scope.launch {
            lyricLoading = true
            lyricText = emptyList()
            runCatching {
                withContext(Dispatchers.IO) {
                    val url = "https://lrclib.net/api/get?artist_name=${Uri.encode(track.artist)}&track_name=${Uri.encode(track.title)}&duration=${track.durationSeconds}"
                    val request = okhttp3.Request.Builder().url(url).header("User-Agent", "AtlasAndroid/1.0").get().build()
                    app.repository.httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use emptyList()
                        val synchronized = JSONObject(response.body?.string().orEmpty()).optString("syncedLyrics")
                        val regex = Regex("""\[(\d{2}):(\d{2})(?:\.(\d{2,3}))?\](.*)""")
                        synchronized.lineSequence().mapNotNull { line ->
                            val match = regex.matchEntire(line.trim()) ?: return@mapNotNull null
                            val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                            val ms = match.groupValues[1].toLong() * 60_000 + match.groupValues[2].toLong() * 1_000 + fraction
                            ms to match.groupValues[4].trim()
                        }.filter { it.second.isNotBlank() }.toList()
                    }
                }
            }.onSuccess { lyricText = it }
                .onFailure { lyricText = emptyList() }
            lyricLoading = false
        }
    }

    fun loadRecommendations() {
        scope.launch {
            loading = true
            error = null
            val lastTrack = recent.firstOrNull()?.let(savedTracks::get)
            val seeds = buildList {
                lastTrack?.let { track ->
                    val artist = track.artist.ifBlank { track.title }
                    if (artist.isNotBlank()) add("Son dinlediklerine benzer" to "$artist similar songs mix")
                }
                add("Türkçe pop" to "Türkçe pop yeni şarkılar")
                add("Odak ve sakin" to "lofi chill instrumental")
                add("Akustik keşif" to "acoustic indie music")
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    seeds.map { (title, term) ->
                        async {
                            val result = parseTracks(app.repository.serverApiRequest("api/music/search?q=${Uri.encode(term)}&limit=12"))
                            RecommendationShelf(title, result)
                        }
                    }.awaitAll().filter { it.tracks.isNotEmpty() }
                }
            }.onSuccess { recommendationShelves = it }
                .onFailure { error = "Öneriler yüklenemedi: ${it.message ?: "bağlantı hatası"}" }
            loading = false
        }
    }

    fun toggleFavorite(track: MusicTrack) {
        val next = favorites.toMutableSet().apply { if (!add(track.id)) remove(track.id) }.toSet()
        favorites = next
        savedTracks = (savedTracks + (track.id to track))
        prefs.edit().putStringSet("track_favorites", next).putString("saved_tracks", encodeTracks(savedTracks.values)).apply()
    }

    fun playTrack(track: MusicTrack) {
        if (track.streamUrl.isBlank()) { error = "Bu parça için yayın adresi bulunamadı."; return }
        error = null
        selected = track
        selectedStation = null
        val next = (listOf(track.id) + recent.filterNot { it == track.id }).take(20)
        recent = next
        savedTracks = savedTracks + (track.id to track)
        prefs.edit().putString("recent_tracks", next.joinToString("\n")).putString("saved_tracks", encodeTracks(savedTracks.values)).apply()
        player.setMediaItem(MediaItem.fromUri(Uri.parse(track.streamUrl)))
        player.prepare()
        player.playWhenReady = true
    }

    fun playStation(station: MusicRadioStation) {
        selectedStation = station
        selected = null
        error = null
        player.setMediaItem(MediaItem.fromUri(Uri.parse(station.url)))
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(Unit) {
        loadRadio()
        loadRecommendations()
        spotifyConnected = SpotifyClient.isSignedIn(context)
        if (spotifyConnected) loadSpotifyPlaylists()
    }
    LaunchedEffect(spotifyMessage) {
        if (spotifyMessage == "Spotify hesabı bağlandı.") {
            spotifyConnected = true
            loadSpotifyPlaylists()
        }
    }
    LaunchedEffect(fullscreen, selected?.id) {
        if (fullscreen) selected?.let(::loadLyrics)
    }
    LaunchedEffect(fullscreen, playing) {
        if (fullscreen) while (true) {
            playbackPosition = player.currentPosition.coerceAtLeast(0L)
            delay(250)
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(playbackException: PlaybackException) { error = "Yayın başlatılamadı: ${playbackException.message ?: "akış hatası"}" }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    val visibleTracks = when (section) {
        MusicSection.FAVORITES -> favorites.mapNotNull { savedTracks[it] }.filter {
            query.isBlank() || it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
        }
        else -> tracks
    }
    val personalized = section == MusicSection.YOUTUBE && query.isBlank()

    Column(
        Modifier.fillMaxSize().background(AtlasColors.Background).padding(horizontal = if (isTv) 26.dp else 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = AtlasColors.Accent)
            Column(Modifier.weight(1f)) {
                Text("Müzik", color = AtlasColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("YouTube müzikleri ve internet radyosu tek yerde", color = AtlasColors.TextSecondary, fontSize = 13.sp)
            }
            if (loading) CircularProgressIndicator(color = AtlasColors.Accent)
            TvPillButton(text = "Yenile", icon = Icons.Default.Refresh, onClick = {
                if (section == MusicSection.RADIO) loadRadio()
                else if (section == MusicSection.SPOTIFY) loadSpotifyPlaylists()
                else if (query.isNotBlank()) searchMusic()
                else loadRecommendations()
            })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MusicSection.entries.forEach { item ->
                TvPillButton(
                    text = when (item) { MusicSection.FAVORITES -> "Favoriler (${favorites.size})"; else -> item.label },
                    icon = when (item) { MusicSection.YOUTUBE -> Icons.Default.MusicNote; MusicSection.SPOTIFY -> Icons.Default.OpenInNew; MusicSection.RADIO -> Icons.Default.Radio; MusicSection.FAVORITES -> Icons.Default.Favorite },
                    primary = section == item,
                    onClick = {
                        section = item; error = null
                        if (item == MusicSection.RADIO && stations.isEmpty()) loadRadio()
                        if (item == MusicSection.SPOTIFY && spotifyConnected && spotifyPlaylists.isEmpty()) loadSpotifyPlaylists()
                    }
                )
            }
        }
        if (section == MusicSection.YOUTUBE || section == MusicSection.FAVORITES) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { searchMusic() }),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Ara") },
                    placeholder = { Text("Şarkı, sanatçı veya albüm ara") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AtlasColors.TextPrimary, unfocusedTextColor = AtlasColors.TextPrimary,
                        focusedBorderColor = AtlasColors.Accent, unfocusedBorderColor = AtlasColors.CardBorder,
                        focusedLeadingIconColor = AtlasColors.Accent, unfocusedLeadingIconColor = AtlasColors.TextSecondary,
                        focusedPlaceholderColor = AtlasColors.TextSecondary, unfocusedPlaceholderColor = AtlasColors.TextSecondary,
                        cursorColor = AtlasColors.Accent
                    ), shape = AtlasShapes.Card
                )
                TvPillButton(text = "Ara", icon = Icons.Default.Search, primary = true, onClick = { searchMusic() })
            }
        }
        error?.let { Text(it, color = AtlasColors.Error, fontSize = 13.sp) }
        spotifyMessage?.let { Text(it, color = AtlasColors.TextSecondary, fontSize = 12.sp) }
        if (section == MusicSection.SPOTIFY) {
            Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (spotifyConnected && selectedPlaylist != null) {
                        TvPillButton(text = "Listeler", onClick = { selectedPlaylist = null; spotifyTracks = emptyList() })
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (spotifyConnected) selectedPlaylist?.name ?: "Spotify kitaplığın" else "Spotify’a bağlan", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            if (spotifyConnected) "Çalma listelerini görüntüleyin. Spotify parçaları Atlas’ta doğrudan oynatılmaz."
                            else "Spotify hesabınızla giriş yaparak özel ve herkese açık çalma listelerinizi görüntüleyin.",
                            color = AtlasColors.TextSecondary, fontSize = 12.sp
                        )
                    }
                    if (spotifyConnected) {
                        TvPillButton(text = "Bağlantıyı kes", onClick = {
                            scope.launch { SpotifyClient.signOut(context); spotifyConnected = false; spotifyPlaylists = emptyList(); selectedPlaylist = null; SpotifyClient.authMessage.value = null }
                        })
                    } else {
                        TvPillButton(text = "Spotify ile giriş", primary = true, onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, SpotifyClient.authorizationUrl(context))) }
                                .onFailure { error = "Spotify giriş sayfası açılamadı: ${it.message}" }
                        })
                    }
                }
            }
        }
        selected?.let { track ->
            Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (track.thumbnail.isNotBlank()) AsyncImage(
                        model = track.thumbnail, contentDescription = "${track.title} albüm kapağı", contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                    )
                    TvPillButton(text = if (playing) "Duraklat" else "Oynat", icon = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, primary = true,
                        onClick = { if (player.isPlaying) player.pause() else { player.playWhenReady = true; player.play() } })
                    Column(Modifier.weight(1f)) {
                        Text("Şimdi çalıyor", color = AtlasColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(track.title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(track.artist, color = AtlasColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = { toggleFavorite(track) }) {
                        Icon(if (track.id in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favori", tint = AtlasColors.Accent)
                    }
                    IconButton(onClick = { fullscreen = true }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Tam ekran oynatıcı", tint = AtlasColors.Accent)
                    }
                }
            }
        }
        selectedStation?.let { station ->
            Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvPillButton(text = if (playing) "Duraklat" else "Oynat", icon = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, primary = true,
                        onClick = { if (player.isPlaying) player.pause() else { player.playWhenReady = true; player.play() } })
                    Column(Modifier.weight(1f)) {
                        Text("Canlı radyo", color = AtlasColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • "), color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
        if (personalized) {
            val latest = recent.firstOrNull()
            Surface(shape = AtlasShapes.Card, color = AtlasColors.SurfaceVariant, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (latest == null) "Keşfet" else "Dinleme geçmişine göre", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        if (latest == null) "Bir şarkı veya sanatçı arayın; dinledikçe önerileriniz kişiselleşir."
                        else "Son dinlediğiniz parçalarınıza benzer müzikleri bulmak için sanatçı veya şarkı adını arayın.",
                        color = AtlasColors.TextSecondary, fontSize = 12.sp
                    )
                    if (latest != null) {
                        val previousTrack = savedTracks[latest]
                        if (previousTrack != null) TvPillButton(text = "${previousTrack.artist.ifBlank { previousTrack.title }} benzerleri", icon = Icons.Default.Search, onClick = { query = previousTrack.artist.ifBlank { previousTrack.title }; searchMusic() })
                        else Text("Önerileri yenilemek için arama yapın.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Türkçe pop", "Lo-fi", "Jazz classics").forEach { suggestion ->
                                TvPillButton(text = suggestion, onClick = { query = suggestion; searchMusic() })
                            }
                        }
                    }
                }
            }
        }
        val showStations = section == MusicSection.RADIO
        val hasNoResults = when (section) {
            MusicSection.RADIO -> stations.isEmpty()
            MusicSection.SPOTIFY -> spotifyConnected && if (selectedPlaylist == null) spotifyPlaylists.isEmpty() else spotifyTracks.isEmpty()
            else -> visibleTracks.isEmpty()
        }
        if (hasNoResults && !loading && error == null) {
            Text(when {
                showStations -> "Etkin radyo istasyonu bulunamadı. Sunucu ayarlarından istasyon ekleyebilirsiniz."
                section == MusicSection.SPOTIFY && !spotifyConnected -> "Spotify hesabınızı bağlayarak çalma listelerinizi burada görebilirsiniz."
                section == MusicSection.SPOTIFY && selectedPlaylist == null -> "Spotify hesabında görüntülenecek çalma listesi bulunamadı."
                section == MusicSection.SPOTIFY -> "Bu çalma listesinde gösterilecek parça yok."
                section == MusicSection.FAVORITES -> "Favori parçalarınız burada görünecek. YouTube sekmesinde bir parçanın yanındaki kalbe dokunun."
                query.isNotBlank() -> "Sonuç bulunamadı. Başka sözcüklerle aramayı deneyin."
                else -> "Arama yaparak müzik keşfetmeye başlayın."
            }, color = AtlasColors.TextSecondary)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (section == MusicSection.YOUTUBE && query.isBlank()) {
                if (recommendationShelves.isNotEmpty()) {
                    item(key = "recommendation-header") {
                        Text("Senin için öneriler", color = AtlasColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(recommendationShelves, key = { "shelf-${it.title}" }) { shelf ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(shelf.title, color = AtlasColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
                                items(shelf.tracks, key = { "${shelf.title}-${it.id}" }) { track ->
                                    RecommendationTrackCard(
                                        track = track,
                                        isFavorite = track.id in favorites,
                                        onPlay = { playTrack(track) },
                                        onFavorite = { toggleFavorite(track) }
                                    )
                                }
                            }
                        }
                    }
                } else if (loading) {
                    item { Text("Sana uygun müzikler hazırlanıyor…", color = AtlasColors.TextSecondary) }
                }
            }
            if (section == MusicSection.SPOTIFY) {
                if (selectedPlaylist == null) {
                    items(spotifyPlaylists, key = { "spotify-playlist-${it.id}" }) { playlist ->
                        Surface(
                            shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder),
                            modifier = Modifier.fillMaxWidth().clickable { loadSpotifyPlaylist(playlist) }
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (playlist.imageUrl.isNotBlank()) AsyncImage(
                                    model = playlist.imageUrl, contentDescription = "${playlist.name} kapağı", contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp))
                                ) else Icon(Icons.Default.MusicNote, contentDescription = null, tint = AtlasColors.Accent, modifier = Modifier.size(54.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(playlist.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text("${playlist.trackCount} parça", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                                    if (playlist.description.isNotBlank()) Text(playlist.description, color = AtlasColors.TextSecondary, fontSize = 11.sp, maxLines = 2)
                                }
                                Icon(Icons.Default.OpenInNew, contentDescription = "Çalma listesini aç", tint = AtlasColors.Accent)
                            }
                        }
                    }
                } else {
                    items(spotifyTracks, key = { "spotify-track-${it.id}" }) { spotifyTrack ->
                        Surface(shape = AtlasShapes.Card, color = AtlasColors.Surface, border = BorderStroke(1.dp, AtlasColors.CardBorder)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (spotifyTrack.imageUrl.isNotBlank()) AsyncImage(
                                    model = spotifyTrack.imageUrl, contentDescription = "${spotifyTrack.title} albüm kapağı", contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                                ) else Icon(Icons.Default.MusicNote, contentDescription = null, tint = AtlasColors.Accent, modifier = Modifier.size(44.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(spotifyTrack.title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(spotifyTrack.artist, color = AtlasColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
                                }
                                TvPillButton(text = "YouTube’da bul", icon = Icons.Default.Search, onClick = {
                                    section = MusicSection.YOUTUBE
                                    query = "${spotifyTrack.title} ${spotifyTrack.artist}".trim()
                                    searchMusic()
                                })
                            }
                        }
                    }
                }
            } else if (showStations) {
                items(stations, key = { "radio-${it.id}" }) { station ->
                    Surface(shape = AtlasShapes.Card, color = if (selectedStation?.id == station.id) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                        border = BorderStroke(1.dp, if (selectedStation?.id == station.id) AtlasColors.Accent else AtlasColors.CardBorder),
                        modifier = Modifier.fillMaxWidth().clickable { playStation(station) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.Radio, contentDescription = null, tint = AtlasColors.Accent)
                            Column(Modifier.weight(1f)) {
                                Text(station.name, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(listOf(station.genre, station.country).filter(String::isNotBlank).joinToString(" • ").ifBlank { "Canlı yayın" }, color = AtlasColors.TextSecondary, fontSize = 12.sp)
                            }
                            if (selectedStation?.id == station.id && playing) Text("ÇALIYOR", color = AtlasColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                items(visibleTracks, key = { "track-${it.id}" }) { track ->
                    val isCurrent = selected?.id == track.id
                    Surface(shape = AtlasShapes.Card, color = if (isCurrent) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                        border = BorderStroke(1.dp, if (isCurrent) AtlasColors.Accent else AtlasColors.CardBorder),
                        modifier = Modifier.fillMaxWidth().clickable { playTrack(track) }) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (track.thumbnail.isNotBlank()) {
                                AsyncImage(
                                    model = track.thumbnail,
                                    contentDescription = "${track.title} albüm kapağı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Icon(if (isCurrent && playing) Icons.Default.Pause else Icons.Default.MusicNote, contentDescription = null, tint = AtlasColors.Accent, modifier = Modifier.size(48.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(track.title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(buildString { append(track.artist.ifBlank { "YouTube" }); if (track.durationSeconds > 0) append(" • ${track.durationSeconds / 60}:${(track.durationSeconds % 60).toString().padStart(2, '0')}") }, color = AtlasColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
                            }
                            IconButton(onClick = { toggleFavorite(track) }) {
                                Icon(if (track.id in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = if (track.id in favorites) "Favorilerden çıkar" else "Favorilere ekle", tint = if (track.id in favorites) AtlasColors.Accent else AtlasColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
    if (fullscreen) selected?.let { track ->
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(Modifier.fillMaxSize(), color = AtlasColors.Background, shape = RoundedCornerShape(0.dp)) {
                Column(Modifier.fillMaxSize().padding(horizontal = if (isTv) 48.dp else 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { fullscreen = false }) { Icon(Icons.Default.Close, contentDescription = "Kapat", tint = AtlasColors.TextPrimary) }
                        Text("Şimdi çalıyor", color = AtlasColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    AsyncImage(
                        model = track.thumbnail.takeIf(String::isNotBlank),
                        contentDescription = "${track.title} albüm kapağı",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(if (isTv) 280.dp else 210.dp).clip(RoundedCornerShape(18.dp))
                    )
                    Text(track.title, color = AtlasColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(track.artist, color = AtlasColors.TextSecondary, fontSize = 15.sp, maxLines = 1)
                    val durationMs = (player.duration.takeIf { it > 0 } ?: track.durationSeconds * 1000L).coerceAtLeast(1L)
                    Slider(
                        value = (playbackPosition.toFloat() / durationMs).coerceIn(0f, 1f),
                        onValueChange = { fraction ->
                            playbackPosition = (fraction * durationMs).toLong()
                            player.seekTo(playbackPosition)
                        },
                        colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = AtlasColors.Accent, activeTrackColor = AtlasColors.Accent)
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text("${playbackPosition / 60_000}:${((playbackPosition / 1_000) % 60).toString().padStart(2, '0')}", color = AtlasColors.TextSecondary)
                        Spacer(Modifier.width(20.dp))
                        TvPillButton(text = if (playing) "Duraklat" else "Oynat", icon = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, primary = true,
                            onClick = { if (player.isPlaying) player.pause() else { player.playWhenReady = true; player.play() } })
                        Spacer(Modifier.width(20.dp))
                        Text("${durationMs / 60_000}:${((durationMs / 1_000) % 60).toString().padStart(2, '0')}", color = AtlasColors.TextSecondary)
                    }
                    Text("Şarkı sözleri", color = AtlasColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    when {
                        lyricLoading -> CircularProgressIndicator(color = AtlasColors.Accent)
                        lyricText.isEmpty() -> Text("Bu parça için senkronize şarkı sözü bulunamadı.", color = AtlasColors.TextSecondary)
                        else -> {
                            val activeLine = lyricText.indexOfLast { it.first <= playbackPosition }
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                items(lyricText.size) { index ->
                                    val (at, line) = lyricText[index]
                                    Text(line, color = if (index == activeLine) AtlasColors.Accent else AtlasColors.TextSecondary,
                                        fontSize = if (index == activeLine) 17.sp else 15.sp,
                                        fontWeight = if (index == activeLine) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.fillMaxWidth().clickable { player.seekTo(at); playbackPosition = at }.padding(vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

}
