package app.atlas.tv.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import app.atlas.tv.data.ProfileProtection
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.TMDBHomeResponse
import app.atlas.tv.data.UserProfile
import app.atlas.tv.ui.components.AtlasStateMessage
import app.atlas.tv.ui.components.ContinueWatchingCarousel
import app.atlas.tv.ui.components.HeroBanner
import app.atlas.tv.ui.components.MediaCarousel
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvDialogOptionRow
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.rememberTvTextFieldActivation
import app.atlas.tv.ui.components.tvTextFieldFocusExit
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TMDB_GENRE_IDS = mapOf(
    "Aksiyon" to 28,
    "Macera" to 12,
    "Aksiyon ve Macera" to 28,
    "Animasyon" to 16,
    "Komedi" to 35,
    "Suç" to 80,
    "Belgesel" to 99,
    "Dram" to 18,
    "Aile" to 10751,
    "Fantastik" to 14,
    "Bilim Kurgu & Fantazi" to 878,
    "Tarih" to 36,
    "Korku" to 27,
    "Müzik" to 10402,
    "Gizem" to 9648,
    "Romantik" to 10749,
    "Bilim Kurgu" to 878,
    "Bilim-Kurgu" to 878,
    "Gerilim" to 53,
    "Savaş" to 10752,
    "Vahşi Batı" to 37
)

@Composable
fun HomeScreen(
    isTv: Boolean,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onPlayNow: (PlaybackArgs) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCatalog: (title: String, category: String, mediaType: String, genreId: Int) -> Unit
) {
    val app = AtlasApp.instance
    val settings by app.settings.settingsFlow.collectAsState(initial = AtlasSettings())
    val continueWatching by app.settings.continueWatchingFlow.collectAsState(initial = emptyList())
    val watchlist by app.settings.watchlistFlow.collectAsState(initial = emptyList())
    val profiles by app.settings.profilesFlow.collectAsState(initial = listOf(UserProfile()))
    val activeProfileId by app.settings.activeProfileIdFlow.collectAsState(initial = "default")
    val profileProtection by app.settings.activeProfileProtectionFlow.collectAsState(initial = ProfileProtection())
    val homeSectionOrder by app.settings.homeSectionOrderFlow.collectAsState(initial = listOf("library", "trending", "popular_movies", "popular_series", "popular_anime", "top_movies", "top_series"))
    val activeProfile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
    val scope = rememberCoroutineScope()

    var homeData by remember { mutableStateOf<TMDBHomeResponse?>(null) }
    var libraryItems by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var selectedGenre by remember { mutableStateOf("Tümü") }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var profileSwitchTarget by remember { mutableStateOf<UserProfile?>(null) }
    var profileSwitchPin by remember { mutableStateOf("") }
    var profileSwitchError by remember { mutableStateOf<String?>(null) }
    var newProfileName by remember { mutableStateOf("") }
    val heroPlayFocus = remember { FocusRequester() }
    val profileNameActivation = rememberTvTextFieldActivation(isTv)
    val profilePinActivation = rememberTvTextFieldActivation(isTv)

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isTv) {
                    Image(
                        painter = painterResource(id = R.drawable.atlas_logo),
                        contentDescription = "Atlas",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "ATLAS",
                        color = AtlasColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                }
                val modeLabel = if (settings.serverMode == ServerMode.ON_DEVICE) "Yerel" else "Harici"
                TvPillButton(
                    text = modeLabel,
                    icon = if (settings.serverMode == ServerMode.ON_DEVICE) Icons.Default.PhoneAndroid else Icons.Default.Cloud,
                    primary = false,
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvPillButton(
                    text = activeProfile.name.take(14) + (if (activeProfile.name.length > 14) "…" else ""),
                    icon = Icons.Default.Person,
                    primary = false,
                    onClick = { showProfileDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                )
                TvIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Yenile",
                    onClick = { scope.launch { loadData(withStartupRetry = false) } },
                    size = 38.dp,
                    iconSize = 18.dp
                )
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
            AtlasStateMessage(
                title = "Sunucu bağlantı hatası",
                message = errorMsg.orEmpty(),
                isError = true,
                actionLabel = "Tekrar Dene",
                onAction = { scope.launch { loadData(withStartupRetry = false) } },
                secondaryActionLabel = "Sunucu Ayarları",
                onSecondaryAction = onOpenSettings
            )
        } else {
            val sourceData = homeData ?: return
            val data = remember(sourceData, profileProtection.adultContentAllowed) {
                if (profileProtection.adultContentAllowed) sourceData else sourceData.copy(
                    hero = sourceData.hero?.takeUnless { it.isAdult == true },
                    trending = sourceData.trending.filterNot { it.isAdult == true },
                    popularMovies = sourceData.popularMovies.filterNot { it.isAdult == true },
                    popularSeries = sourceData.popularSeries.filterNot { it.isAdult == true },
                    popularAnime = sourceData.popularAnime.filterNot { it.isAdult == true },
                    topRatedMovies = sourceData.topRatedMovies.filterNot { it.isAdult == true },
                    topRatedSeries = sourceData.topRatedSeries.filterNot { it.isAdult == true }
                )
            }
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
                if (continueWatching.isNotEmpty()) {
                    item(key = "continue_watching", contentType = "carousel") {
                        ContinueWatchingCarousel(
                            items = continueWatching,
                            onResumeClick = { entry -> onPlayNow(entry.toPlaybackArgs()) },
                            onRemoveClick = { entry -> scope.launch { app.settings.removeContinueWatching(entry.key) } },
                            isTv = isTv
                        )
                    }
                }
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

                if (watchlist.isNotEmpty()) {
                    item(key = "watchlist", contentType = "carousel") {
                        MediaCarousel("İzleme Listem", watchlist, onOpenDetails, isTv)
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
                        val mappedGenreId = TMDB_GENRE_IDS.entries
                            .firstOrNull { it.key.equals(selectedGenre, ignoreCase = true) }?.value ?: 28
                        Column {
                            if (movies.isNotEmpty()) {
                                MediaCarousel(
                                    title = "$selectedGenre Filmleri",
                                    items = movies,
                                    onItemClick = onOpenDetails,
                                    isTv = isTv,
                                    onSeeAllClick = {
                                        onOpenCatalog("$selectedGenre Filmleri", "", "movie", mappedGenreId)
                                    }
                                )
                            }
                            if (series.isNotEmpty()) {
                                MediaCarousel(
                                    title = "$selectedGenre Dizileri & Animeler",
                                    items = series,
                                    onItemClick = onOpenDetails,
                                    isTv = isTv,
                                    onSeeAllClick = {
                                        onOpenCatalog("$selectedGenre Dizileri", "", "series", mappedGenreId)
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier.padding(
                                    horizontal = if (isTv) 22.dp else 16.dp,
                                    vertical = 8.dp
                                )
                            ) {
                                TvPillButton(
                                    text = "Tüm $selectedGenre İçeriklerini Keşfet",
                                    icon = Icons.Default.Explore,
                                    primary = true,
                                    onClick = {
                                        onOpenCatalog("$selectedGenre Keşfet", "", "", mappedGenreId)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    homeSectionOrder.forEach { sectionId ->
                        when (sectionId) {
                            "library" -> if (libraryItems.isNotEmpty()) item(key = "library", contentType = "carousel") {
                                MediaCarousel("Kitaplığım", libraryItems, onOpenDetails, isTv)
                            }
                            "trending" -> item(key = "trending", contentType = "carousel") {
                                MediaCarousel(
                                    title = "Haftanın Trendleri", items = data.trending,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("Haftanın Trendleri", "trending", "", 0) }
                                )
                            }
                            "popular_movies" -> item(key = "pop_movies", contentType = "carousel") {
                                MediaCarousel(
                                    title = "Popüler Filmler", items = data.popularMovies,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("Popüler Filmler", "popular_movies", "movie", 0) }
                                )
                            }
                            "popular_series" -> item(key = "pop_series", contentType = "carousel") {
                                MediaCarousel(
                                    title = "Popüler Diziler", items = data.popularSeries,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("Popüler Diziler", "popular_series", "series", 0) }
                                )
                            }
                            "popular_anime" -> item(key = "pop_anime", contentType = "carousel") {
                                MediaCarousel(
                                    title = "Popüler Animeler", items = data.popularAnime,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("Popüler Animeler", "popular_anime", "anime", 0) }
                                )
                            }
                            "top_movies" -> item(key = "top_movies", contentType = "carousel") {
                                MediaCarousel(
                                    title = "En Yüksek Puanlı Filmler", items = data.topRatedMovies,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("En Yüksek Puanlı Filmler", "top_rated_movies", "movie", 0) }
                                )
                            }
                            "top_series" -> item(key = "top_series", contentType = "carousel") {
                                MediaCarousel(
                                    title = "En Yüksek Puanlı Diziler", items = data.topRatedSeries,
                                    onItemClick = onOpenDetails, isTv = isTv,
                                    onSeeAllClick = { onOpenCatalog("En Yüksek Puanlı Diziler", "top_rated_series", "series", 0) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = AtlasColors.Surface,
            title = { Text("Profil Seç", color = AtlasColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEach { prof ->
                        TvDialogOptionRow(
                            text = prof.name,
                            selected = prof.id == activeProfile.id,
                            onClick = {
                                scope.launch {
                                    if (app.settings.profileSwitchRequiresPin(prof.id)) {
                                        profileSwitchTarget = prof
                                        profileSwitchPin = ""
                                        profileSwitchError = null
                                    } else {
                                        app.settings.selectProfile(prof.id)
                                        showProfileDialog = false
                                    }
                                }
                            }
                        )
                    }
                    if (profiles.size < 6) {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = newProfileName,
                            readOnly = profileNameActivation.readOnly,
                            onValueChange = { newProfileName = it },
                            label = { Text("Yeni Profil Adı") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AtlasColors.Accent,
                                unfocusedBorderColor = AtlasColors.CardBorder,
                                focusedTextColor = AtlasColors.TextPrimary,
                                unfocusedTextColor = AtlasColors.TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().then(profileNameActivation.modifier).tvTextFieldFocusExit(isTv)
                        )
                        TvPillButton(
                            text = "Profil Oluştur",
                            primary = true,
                            enabled = newProfileName.trim().isNotEmpty(),
                            onClick = {
                                val name = newProfileName.trim()
                                if (name.isNotEmpty()) {
                                    scope.launch {
                                        app.settings.addProfile(name)
                                        newProfileName = ""
                                        showProfileDialog = false
                                    }
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TvPillButton(text = "Kapat", onClick = { showProfileDialog = false })
            }
        )
    }

    profileSwitchTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { profileSwitchTarget = null },
            containerColor = AtlasColors.Surface,
            title = { Text("PIN ile profil değiştir", color = AtlasColors.TextPrimary) },
            text = {
                Column {
                    Text("${target.name} profiline geçmek için geçerli profil PIN'ini girin.", color = AtlasColors.TextSecondary)
                    if (profileSwitchError != null) Text(profileSwitchError.orEmpty(), color = AtlasColors.Error)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = profileSwitchPin,
                        readOnly = profilePinActivation.readOnly,
                        onValueChange = { profileSwitchPin = it.filter(Char::isDigit).take(12) },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.then(profilePinActivation.modifier).tvTextFieldFocusExit(isTv)
                    )
                }
            },
            confirmButton = {
                TvPillButton(
                    text = "Değiştir",
                    enabled = profileSwitchPin.length >= 4,
                    primary = true,
                    onClick = {
                        scope.launch {
                            runCatching { app.settings.selectProfile(target.id, profileSwitchPin) }
                                .onSuccess {
                                    profileSwitchTarget = null
                                    showProfileDialog = false
                                    profileSwitchPin = ""
                                }
                                .onFailure { profileSwitchError = "PIN yanlış. Tekrar deneyin." }
                        }
                    }
                )
            },
            dismissButton = { TvPillButton(text = "İptal", onClick = { profileSwitchTarget = null }) }
        )
    }
}
