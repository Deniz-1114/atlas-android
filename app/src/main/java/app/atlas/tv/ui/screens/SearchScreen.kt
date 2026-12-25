package app.atlas.tv.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import app.atlas.tv.ui.i18n.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.ui.components.AtlasStateMessage
import app.atlas.tv.ui.components.MediaCard
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.rememberTvTextFieldActivation
import app.atlas.tv.ui.theme.AtlasColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Composable
fun SearchScreen(
    isTv: Boolean,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onOpenStreamingServices: () -> Unit = {}
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val recentSearches by app.settings.recentSearchesFlow.collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var results by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var trendingPreview by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var checkingSources by remember { mutableStateOf(false) }
    var sourceAvailability by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var onlyPlayable by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var textFocused by remember { mutableStateOf(false) }

    val filterFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    val searchFieldActivation = rememberTvTextFieldActivation(isTv)

    LaunchedEffect(Unit) {
        trendingPreview = runCatching { app.repository.getHome().trending }.getOrDefault(emptyList())
    }

    val displayedItems = remember(query, results, trendingPreview, typeFilter, onlyPlayable, sourceAvailability) {
        val source = if (query.trim().length >= 2) results else trendingPreview
        val typed = if (typeFilter == "all") source
        else source.filter { it.type.equals(typeFilter, ignoreCase = true) }
        if (onlyPlayable && query.trim().length >= 2) typed.filter { sourceAvailability["${it.type}:${it.id}"] == true } else typed
    }

    LaunchedEffect(onlyPlayable, results) {
        if (!onlyPlayable || query.trim().length < 2) {
            checkingSources = false
            return@LaunchedEffect
        }
        val pending = results.take(20).filter { "${it.type}:${it.id}" !in sourceAvailability }
        if (pending.isEmpty()) return@LaunchedEffect
        checkingSources = true
        try {
            val semaphore = Semaphore(4)
            val checked = coroutineScope {
                pending.map { item ->
                    async {
                        semaphore.withPermit {
                            val key = "${item.type}:${item.id}"
                            val playable = runCatching {
                                app.repository.discoverSources(
                                    item.type, item.id, item.title, item.originalTitle, item.year, 1, 1
                                ).isNotEmpty()
                            }.getOrDefault(false)
                            key to playable
                        }
                    }
                }.awaitAll().toMap()
            }
            sourceAvailability = sourceAvailability + checked
        } finally {
            checkingSources = false
        }
    }

    fun exitSearchFieldToResults() {
        keyboardController?.hide()
        if (displayedItems.isNotEmpty()) {
            runCatching { firstResultFocus.requestFocus() }
                .onFailure { runCatching { filterFocus.requestFocus() } }
        } else {
            runCatching { filterFocus.requestFocus() }
        }
    }

    BackHandler(enabled = isTv && textFocused) {
        exitSearchFieldToResults()
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                if (isTv) {
                    runCatching { filterFocus.requestFocus() }
                }
            }
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            errorMsg = null
            return@LaunchedEffect
        }
        delay(350)
        searching = true
        errorMsg = null
        try {
            val found = app.repository.search(trimmed)
            results = found
            if (found.isNotEmpty()) {
                app.settings.addRecentSearch(trimmed)
            }
        } catch (e: Exception) {
            errorMsg = e.message ?: "Arama hatası"
        } finally {
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ara",
                color = AtlasColors.TextPrimary,
                fontSize = if (isTv) 24.sp else 22.sp,
                fontWeight = FontWeight.Bold
            )
            if (isTv) {
                TvPillButton(
                    text = "Sesli Ara",
                    icon = Icons.Default.Mic,
                    primary = true,
                    onClick = {
                        keyboardController?.hide()
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Film, dizi veya anime söyleyin")
                            }
                            voiceLauncher.launch(intent)
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (query.isBlank()) {
            StreamingServicesCta(onOpen = onOpenStreamingServices)
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                readOnly = searchFieldActivation.readOnly,
                onValueChange = { query = it },
                placeholder = { Text("Film, dizi veya anime ara...", color = AtlasColors.TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AtlasColors.TextSecondary) },
                trailingIcon = if (isTv) null else {
                    {
                        Row {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Temizle", tint = AtlasColors.TextSecondary)
                                }
                            }
                            IconButton(onClick = {
                                runCatching {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Film, dizi veya anime söyleyin")
                                    }
                                    voiceLauncher.launch(intent)
                                }
                            }) {
                                Icon(Icons.Default.Mic, contentDescription = "Sesli Ara", tint = AtlasColors.Accent)
                            }
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    scope.launch {
                        val trimmed = query.trim()
                        if (trimmed.length >= 2) {
                            searching = true
                            val found = runCatching { app.repository.search(trimmed) }.getOrDefault(emptyList())
                            results = found
                            app.settings.addRecentSearch(trimmed)
                            searching = false
                        }
                        exitSearchFieldToResults()
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AtlasColors.Accent,
                    unfocusedBorderColor = AtlasColors.CardBorder,
                    focusedTextColor = AtlasColors.TextPrimary,
                    unfocusedTextColor = AtlasColors.TextPrimary,
                    focusedContainerColor = AtlasColors.Surface,
                    unfocusedContainerColor = AtlasColors.Surface
                ),
                modifier = Modifier
                    .weight(1f)
                    .then(searchFieldActivation.modifier)
                    .onFocusChanged { textFocused = it.isFocused }
                    .onPreviewKeyEvent { ev ->
                        if (isTv && ev.type == KeyEventType.KeyDown) {
                            when (ev.key) {
                                Key.DirectionDown, Key.Escape, Key.Back -> {
                                    exitSearchFieldToResults()
                                    true
                                }
                                Key.DirectionUp -> {
                                    keyboardController?.hide()
                                    focusManager.moveFocus(FocusDirection.Up)
                                    true
                                }
                                Key.DirectionLeft -> {
                                    if (query.isEmpty()) {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Left)
                                        true
                                    } else false
                                }
                                else -> false
                            }
                        } else false
                    }
            )

            if (isTv && query.isNotEmpty()) {
                TvPillButton(
                    text = "Sonuçlar",
                    icon = Icons.Default.ArrowDownward,
                    primary = false,
                    onClick = { exitSearchFieldToResults() },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                )
                TvPillButton(
                    text = "Temizle",
                    icon = Icons.Default.Clear,
                    primary = false,
                    onClick = { query = "" },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 12.dp)) {
            items(listOf("all" to "Tümü", "movie" to "Filmler", "series" to "Diziler", "anime" to "Animeler"), key = { it.first }) { (key, label) ->
                TvChip(
                    label = label,
                    selected = typeFilter == key,
                    onClick = { typeFilter = key },
                    modifier = if (key == "all") Modifier.focusRequester(filterFocus) else Modifier
                )
            }
            item {
                TvChip(
                    label = if (onlyPlayable) "Kaynağı var" else "Oynatılabilir",
                    selected = onlyPlayable,
                    onClick = { onlyPlayable = !onlyPlayable }
                )
            }
            if (checkingSources) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = AtlasColors.Accent, strokeWidth = 2.dp)
                        Text("Kontrol ediliyor", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (query.trim().length < 2 && recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Son Aramalar", color = AtlasColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                TvPillButton(
                    text = "Geçmişi Sil",
                    icon = Icons.Default.Clear,
                    primary = false,
                    onClick = { scope.launch { app.settings.clearRecentSearches() } },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentSearches, key = { it }) { item ->
                    TvChip(
                        label = item,
                        selected = false,
                        icon = Icons.Default.History,
                        onClick = { query = item }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (searching || checkingSources) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (errorMsg != null) {
            AtlasStateMessage(
                title = "Arama tamamlanamadı",
                message = errorMsg.orEmpty(),
                isError = true,
                actionLabel = "Aramayı Temizle",
                onAction = { query = "" }
            )
        } else if (displayedItems.isEmpty()) {
            AtlasStateMessage(
                title = if (query.trim().length < 2) "Aramaya başlayın" else "Sonuç bulunamadı",
                message = if (query.trim().length < 2) "Film, dizi veya anime aramak için en az iki harf yazın." else "“${query.trim()}” için eşleşme bulunamadı.",
                actionLabel = if (query.isNotBlank()) "Aramayı Temizle" else null,
                onAction = if (query.isNotBlank()) ({ query = "" }) else null
            )
        } else {
            if (query.trim().length < 2) {
                Text(
                    text = "Trend Olanlar",
                    color = AtlasColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isTv) 160.dp else 124.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    items = displayedItems,
                    key = { _, item -> "${item.type}:${item.id}" },
                    contentType = { _, _ -> "media_card" }
                ) { idx, item ->
                    MediaCard(
                        item = item,
                        width = if (isTv) 158.dp else 128.dp,
                        modifier = if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier,
                        onClick = { onOpenDetails(item) }
                    )
                }
            }
        }
    }
}

/** Website "Yayın Servisleri" banner: opens the Movie of the Night services browser. */
@Composable
private fun StreamingServicesCta(onOpen: () -> Unit) {
    Surface(
        shape = AtlasShapes.Card,
        color = AtlasColors.SurfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, AtlasColors.TextPrimary.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(AtlasShapes.Control)
                    .background(AtlasColors.Accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = AtlasColors.Accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Yayın Servisleri",
                    color = AtlasColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Movie of the Night kataloğundaki servis ve filmleri keşfedin.",
                    color = AtlasColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            TvPillButton(
                text = "Servisleri Keşfet",
                onClick = onOpen,
                primary = true
            )
        }
    }
}
