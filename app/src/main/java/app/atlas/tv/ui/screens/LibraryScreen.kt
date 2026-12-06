package app.atlas.tv.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.LibraryItem
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.OfflineDownloadItem
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.components.AtlasStateMessage
import app.atlas.tv.ui.components.MediaCard
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.rememberTvTextFieldActivation
import app.atlas.tv.ui.components.tvTextFieldFocusExit
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun LibraryScreen(
    isTv: Boolean,
    onOpenDetails: (MediaItemSummary) -> Unit,
    onPlayOffline: (PlaybackArgs) -> Unit
) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val offlineDownloads by app.settings.offlineDownloadsFlow.collectAsState(initial = emptyList())
    val watchlist by app.settings.watchlistFlow.collectAsState(initial = emptyList())
    val watchHistory by app.settings.watchHistoryFlow.collectAsState(initial = emptyList())
    val collections by app.settings.collectionsFlow.collectAsState(initial = emptyList())

    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    var sortBy by remember { mutableStateOf("added") }
    var editMode by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var showCreateCollection by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    val collectionNameActivation = rememberTvTextFieldActivation(isTv)

    suspend fun reload() {
        loading = true
        items = runCatching { app.repository.getLibrary() }.getOrDefault(emptyList())
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    val selectedCollection = collections.firstOrNull { filter == "collection:${it.id}" }
    val filtered = remember(items, watchlist, watchHistory, collections, filter, sortBy) {
        val source = when {
            filter == "watchlist" -> watchlist.map { it.toLibraryItem() }
            filter == "history" -> watchHistory.map { it.toLibraryItem() }
            filter.startsWith("collection:") -> collections.firstOrNull { filter == "collection:${it.id}" }
                ?.items?.map { it.toLibraryItem() }.orEmpty()
            else -> items
        }
        val base = if (filter in setOf("all", "watchlist", "history") || filter.startsWith("collection:")) source
        else source.filter { it.type.equals(filter, ignoreCase = true) }
        when (sortBy) {
            "title" -> base.sortedBy { it.title.lowercase() }
            "year" -> base.sortedByDescending { it.year.toIntOrNull() ?: 0 }
            "year_asc" -> base.sortedBy { it.year.toIntOrNull() ?: 9999 }
            else -> base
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
            Text("Kitaplığım", color = AtlasColors.TextPrimary, fontSize = if (isTv) 24.sp else 22.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvIconButton(
                    icon = Icons.Default.Add,
                    contentDescription = "Koleksiyon oluştur",
                    onClick = { showCreateCollection = true },
                    size = 38.dp,
                    iconSize = 18.dp
                )
                if (editMode && selectedCollection != null) {
                    TvPillButton(
                        text = "Koleksiyonu Sil",
                        icon = Icons.Default.DeleteOutline,
                        primary = false,
                        onClick = {
                            scope.launch {
                                app.settings.deleteCollection(selectedCollection.id)
                                filter = "all"
                                editMode = false
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (filter != "downloads" && (filtered.isNotEmpty() || selectedCollection != null)) {
                    TvPillButton(
                        text = if (editMode) "Bitti" else "Düzenle",
                        icon = Icons.Default.Edit,
                        primary = editMode,
                        onClick = { editMode = !editMode },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                TvIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Yenile",
                    onClick = { scope.launch { reload() } },
                    size = 38.dp,
                    iconSize = 18.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val tabs = buildList {
            add("all" to "Tümü")
            add("movie" to "Filmler")
            add("series" to "Diziler")
            add("anime" to "Animeler")
            add("watchlist" to "İzleme Listem (${watchlist.size})")
            add("history" to "Geçmiş (${watchHistory.size})")
            collections.forEach { collection ->
                add("collection:${collection.id}" to "${collection.name} (${collection.items.size})")
            }
            if (!isTv || offlineDownloads.isNotEmpty()) {
                add("downloads" to "İndirilenler (${offlineDownloads.size})")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 12.dp)) {
            items(tabs, key = { it.first }) { (key, label) ->
                TvChip(label = label, selected = filter == key, onClick = { filter = key })
            }
        }

        if (filter != "downloads") {
            Spacer(modifier = Modifier.height(6.dp))
            val sortOptions = listOf(
                "added" to "Eklenme sırası",
                "title" to "Başlık: A–Z",
                "year" to "Yıl: en yeni",
                "year_asc" to "Yıl: en eski"
            )
            Box {
                TvChip(
                    label = "Sırala: ${sortOptions.firstOrNull { it.first == sortBy }?.second ?: "Eklenme sırası"}",
                    selected = showSortMenu,
                    onClick = { showSortMenu = true }
                )
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    sortOptions.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = { sortBy = key; showSortMenu = false }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filter == "downloads") {
            if (offlineDownloads.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Henüz çevrimdışı indirilen içerik yok. Film veya bölüm detayından İndir'e dokunabilirsiniz.",
                        color = AtlasColors.TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(offlineDownloads, key = { it.id }) { dl ->
                        OfflineDownloadRow(
                            item = dl,
                            onPlay = {
                                val f = File(dl.filePath)
                                if (f.exists() && f.length() > 1024L) {
                                    onPlayOffline(dl.toPlaybackArgs())
                                } else {
                                    Toast.makeText(context, "İndirme henüz tamamlanmadı veya dosya bulunamadı", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    runCatching {
                                        if (dl.downloadId > 0L) {
                                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                            dm.remove(dl.downloadId)
                                        }
                                        val f = File(dl.filePath)
                                        if (f.exists()) f.delete()
                                    }
                                    app.settings.removeOfflineDownload(dl.id)
                                }
                            }
                        )
                    }
                }
            }
        } else if (loading && filter !in setOf("watchlist", "history") && !filter.startsWith("collection:")) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (filtered.isEmpty()) {
            val emptyTitle = when (filter) {
                "watchlist" -> "İzleme listeniz boş"
                "history" -> "Henüz izleme geçmişi yok"
                else -> selectedCollection?.name ?: "Kitaplığınız boş"
            }
            val emptyMessage = when (filter) {
                "watchlist" -> "Detay sayfalarından başlık ekleyebilirsiniz."
                "history" -> "İzlendi olarak işaretlenen başlıklar burada görünür."
                else -> if (selectedCollection != null) "İçerik detaylarından bu koleksiyona başlık ekleyin." else "Film, dizi veya anime detayından içerik ekleyebilirsiniz."
            }
            AtlasStateMessage(title = emptyTitle, message = emptyMessage)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isTv) 160.dp else 124.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { lib ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MediaCard(
                            item = lib.toSummary(),
                            width = if (isTv) 158.dp else 128.dp,
                            onClick = { onOpenDetails(lib.toSummary()) }
                        )
                        if (editMode) {
                            Spacer(modifier = Modifier.height(4.dp))
                            TvPillButton(
                                text = "Kaldır",
                                icon = Icons.Default.DeleteOutline,
                                primary = false,
                                onClick = {
                                    scope.launch {
                                        when {
                                            filter == "watchlist" -> app.settings.removeFromWatchlist(lib.toSummary())
                                            filter == "history" -> app.settings.removeFromWatchHistory(lib.toSummary())
                                            filter.startsWith("collection:") -> selectedCollection?.let {
                                                app.settings.removeItemFromCollection(it.id, lib.toSummary())
                                            }
                                            else -> if (app.repository.removeFromLibrary(lib.id)) {
                                                items = items.filterNot { it.id == lib.id }
                                            }
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateCollection) {
        AlertDialog(
            onDismissRequest = { showCreateCollection = false },
            title = { Text("Uus koleksiyon") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newCollectionName,
                        readOnly = collectionNameActivation.readOnly,
                        onValueChange = { newCollectionName = it.take(32) },
                        label = { Text("Koleksiyon adı") },
                        singleLine = true,
                        modifier = Modifier.then(collectionNameActivation.modifier).tvTextFieldFocusExit(isTv)
                    )
                    Text("Koleksiyonlar bu profile özel olarak kaydedilir.", color = AtlasColors.TextSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { app.settings.createCollection(newCollectionName) }
                            .onSuccess { created ->
                                filter = "collection:${created.id}"
                                newCollectionName = ""
                                showCreateCollection = false
                            }
                            .onFailure {
                                Toast.makeText(context, it.message ?: "Koleksiyon oluşturulamadı", Toast.LENGTH_LONG).show()
                            }
                    }
                }) { Text("Oluştur") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCollection = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun OfflineDownloadRow(
    item: OfflineDownloadItem,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val file = remember(item.filePath) { File(item.filePath) }
    val sizeMb = if (file.exists()) file.length() / (1024L * 1024L) else 0L
    Surface(
        shape = AtlasShapes.Control,
        color = AtlasColors.Surface,
        border = BorderStroke(1.dp, AtlasColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            AsyncImage(
                model = item.posterUrl.ifBlank { item.backdropUrl },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(58.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = AtlasColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        color = AtlasColors.Sky,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(
                        Icons.Default.DownloadDone,
                        contentDescription = null,
                        tint = AtlasColors.Success,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (sizeMb > 0L) "$sizeMb MB • Çevrimdışı Hazır" else "İndiriliyor...",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            TvIconButton(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Oynat",
                onClick = onPlay,
                size = 40.dp,
                iconSize = 22.dp,
                containerColor = AtlasColors.Accent
            )
            Spacer(modifier = Modifier.width(8.dp))
            TvIconButton(
                icon = Icons.Default.DeleteOutline,
                contentDescription = "Sil",
                onClick = onDelete,
                size = 38.dp,
                iconSize = 18.dp
            )
        }
    }
}
