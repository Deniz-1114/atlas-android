package app.atlas.tv.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.ProfileProtection
import app.atlas.tv.ui.components.MediaCard
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.launch

@Composable
fun CatalogScreen(
    mode: String, // "discover" or "person"
    title: String,
    category: String = "",
    initialMediaType: String = "",
    genreId: Int = 0,
    personId: Int = 0,
    isTv: Boolean = false,
    onBack: () -> Unit,
    onOpenDetails: (MediaItemSummary) -> Unit
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val profileProtection by app.settings.activeProfileProtectionFlow.collectAsState(initial = ProfileProtection())

    var selectedType by remember { mutableStateOf(initialMediaType) }
    var items by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(mode != "person") }
    var loadingInitial by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    val visibleItems = remember(items, profileProtection.adultContentAllowed) {
        if (profileProtection.adultContentAllowed) items else items.filterNot { it.isAdult == true }
    }

    suspend fun loadPage(targetPage: Int, reset: Boolean) {
        if (reset) {
            loadingInitial = true
            page = 1
        } else {
            if (loadingMore || !hasMore) return
            loadingMore = true
        }
        val fetched = runCatching {
            if (mode == "person") {
                app.repository.getPersonCredits(personId)
            } else {
                app.repository.discoverCatalog(
                    category = category,
                    mediaType = selectedType,
                    genreId = genreId,
                    page = targetPage
                )
            }
        }.getOrDefault(emptyList())

        if (reset) {
            items = fetched.distinctBy { "${it.type}:${it.id}" }
            hasMore = mode != "person" && fetched.isNotEmpty()
            loadingInitial = false
        } else {
            val merged = (items + fetched).distinctBy { "${it.type}:${it.id}" }
            hasMore = fetched.isNotEmpty() && merged.size > items.size
            items = merged
            page = targetPage
            loadingMore = false
        }
    }

    LaunchedEffect(mode, category, selectedType, genreId, personId) {
        loadPage(targetPage = 1, reset = true)
    }

    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 6
        }
    }

    LaunchedEffect(nearEnd, hasMore, loadingInitial, loadingMore) {
        if (nearEnd && hasMore && !loadingInitial && !loadingMore && mode != "person") {
            loadPage(targetPage = page + 1, reset = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TvIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Geri",
                onClick = onBack,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = AtlasColors.TextPrimary,
                    fontSize = if (isTv) 24.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (mode == "person") "Filmografi & Yapımlar" else "Sayfa $page • ${items.size} içerik",
                    color = AtlasColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (mode == "discover" && genreId > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "Tümü", "movie" to "Filmler", "series" to "Diziler").forEach { (typeVal, label) ->
                    TvChip(
                        label = label,
                        selected = selectedType == typeVal,
                        onClick = { selectedType = typeVal }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (loadingInitial) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Bu kategoride içerik bulunamadı.", color = AtlasColors.TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = if (isTv) 160.dp else 124.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = visibleItems,
                    key = { "${it.type}:${it.id}" },
                    contentType = { "catalog_card" }
                ) { item ->
                    MediaCard(
                        item = item,
                        width = if (isTv) 158.dp else 128.dp,
                        onClick = { onOpenDetails(item) }
                    )
                }

                if (hasMore && mode != "person") {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (loadingMore) {
                                CircularProgressIndicator(color = AtlasColors.Accent)
                            } else {
                                TvPillButton(
                                    text = "Daha Fazla Yükle",
                                    icon = Icons.Default.ExpandMore,
                                    primary = false,
                                    onClick = {
                                        scope.launch { loadPage(targetPage = page + 1, reset = false) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
