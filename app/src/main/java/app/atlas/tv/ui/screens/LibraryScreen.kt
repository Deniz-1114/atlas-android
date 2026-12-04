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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import app.atlas.tv.data.LibraryItem
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.ui.components.MediaCard
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    isTv: Boolean,
    onOpenDetails: (MediaItemSummary) -> Unit
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    var loading by remember { mutableStateOf(true) }

    suspend fun reload() {
        loading = true
        items = runCatching { app.repository.getLibrary() }.getOrDefault(emptyList())
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    val filtered = remember(items, filter) {
        if (filter == "all") items else items.filter { it.type.equals(filter, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Kitaplığım", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { scope.launch { reload() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = Color.White)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "Tümü", "movie" to "Filmler", "series" to "Diziler", "anime" to "Animeler").forEach { (k, l) ->
                FilterChip(
                    selected = filter == k,
                    onClick = { filter = k },
                    label = { Text(l) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AtlasColors.Accent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Kitaplığınız henüz boş. Film, dizi veya anime detayından ekleyebilirsiniz.", color = AtlasColors.TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isTv) 150.dp else 124.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { lib ->
                    MediaCard(
                        item = lib.toSummary(),
                        width = if (isTv) 150.dp else 128.dp,
                        onClick = { onOpenDetails(lib.toSummary()) }
                    )
                }
            }
        }
    }
}
