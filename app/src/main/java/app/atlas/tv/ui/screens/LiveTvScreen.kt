package app.atlas.tv.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.ChannelNowNext
import app.atlas.tv.data.LiveChannel
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiveTvScreen(
    isTv: Boolean,
    onPlayChannel: (PlaybackArgs, List<PlaybackArgs>) -> Unit
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()

    var channels by remember { mutableStateOf<List<LiveChannel>>(emptyList()) }
    var epgMap by remember { mutableStateOf<Map<String, ChannelNowNext>>(emptyMap()) }
    var selectedGroup by remember { mutableStateOf("Tümü") }
    var query by remember { mutableStateOf("") }
    var showTvSearch by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    suspend fun loadLive() {
        loading = true
        errorMsg = null
        try {
            val chDeferred = scope.async { app.repository.getLiveChannels() }
            val epgDeferred = scope.async { runCatching { app.repository.getLiveEPG() }.getOrDefault(emptyMap()) }
            channels = chDeferred.await()
            epgMap = epgDeferred.await()
        } catch (e: Exception) {
            errorMsg = e.message ?: "Canlı TV kanalları yüklenemedi"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadLive() }

    val groups = remember(channels) {
        val g = channels.map { it.cleanGroup }.filter { it.isNotBlank() }.distinct()
        listOf("Tümü") + g
    }

    val filtered = remember(channels, selectedGroup, query) {
        channels.filter { ch ->
            val groupOk = selectedGroup == "Tümü" || ch.cleanGroup == selectedGroup
            val queryOk = query.isBlank() || ch.name.contains(query, ignoreCase = true) || ch.cleanGroup.contains(query, ignoreCase = true)
            groupOk && queryOk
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LiveTv, contentDescription = null, tint = AtlasColors.Accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Canlı TV", color = Color.White, fontSize = if (isTv) 24.sp else 22.sp, fontWeight = FontWeight.Bold)
                if (channels.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("(${filtered.size})", color = AtlasColors.TextSecondary, fontSize = 14.sp)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTv) {
                    TvPillButton(
                        text = if (query.isNotBlank()) "Ara: $query" else "Kanal Ara",
                        icon = if (showTvSearch) Icons.Default.Close else Icons.Default.Search,
                        primary = showTvSearch || query.isNotBlank(),
                        onClick = {
                            if (showTvSearch) {
                                showTvSearch = false
                            } else {
                                showTvSearch = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                TvIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Yenile",
                    onClick = { scope.launch { loadLive() } },
                    size = 38.dp,
                    iconSize = 18.dp
                )
            }
        }

        if (!isTv || showTvSearch) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Kanal ara...", color = AtlasColors.TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AtlasColors.TextSecondary) },
                trailingIcon = if (query.isNotBlank()) {
                    {
                        TvIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Temizle",
                            onClick = { query = "" },
                            size = 30.dp,
                            iconSize = 16.dp
                        )
                    }
                } else null,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AtlasColors.Accent,
                    unfocusedBorderColor = AtlasColors.CardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = AtlasColors.Surface,
                    unfocusedContainerColor = AtlasColors.Surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { g ->
                TvChip(
                    label = g,
                    selected = selectedGroup == g,
                    onClick = { selectedGroup = g }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (loading && channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (errorMsg != null && channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg.orEmpty(), color = AtlasColors.Error)
            }
        } else {
            val playbackQueue = remember(filtered, epgMap) {
                filtered.map { ch ->
                    val e = epgMap[ch.id] ?: epgMap[ch.key]
                    PlaybackArgs(
                        title = ch.name,
                        subtitle = e?.now?.title ?: ch.cleanGroup,
                        isLive = true,
                        liveChannelId = ch.id
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isTv) 310.dp else 280.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 10.dp)
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "live_channel" }
                ) { ch ->
                    val epg = epgMap[ch.id] ?: epgMap[ch.key]
                    LiveChannelCard(
                        channel = ch,
                        epg = epg,
                        nowSec = nowSec,
                        isTv = isTv,
                        onClick = {
                            onPlayChannel(
                                PlaybackArgs(
                                    title = ch.name,
                                    subtitle = epg?.now?.title ?: ch.cleanGroup,
                                    isLive = true,
                                    liveChannelId = ch.id
                                ),
                                playbackQueue
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    channel: LiveChannel,
    epg: ChannelNowNext?,
    nowSec: Long,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "liveScale"
    )
    val cardBg by animateColorAsState(
        targetValue = if (focused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
        animationSpec = tween(140),
        label = "liveBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) AtlasColors.Accent else AtlasColors.CardBorder,
        animationSpec = tween(140),
        label = "liveBorder"
    )
    val logoReq = remember(channel.logo) {
        ImageRequest.Builder(context)
            .data(channel.logo)
            .size(144, 144)
            .build()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = if (focused) BorderStroke(2.5.dp, borderColor) else BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Column(modifier = Modifier.padding(if (isTv) 14.dp else 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTv) 54.dp else 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = logoReq,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(if (isTv) 44.dp else 40.dp)
                            .padding(2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = if (isTv) 16.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel.cleanGroup,
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "İzle",
                    tint = if (focused) AtlasColors.Accent else AtlasColors.TextSecondary
                )
            }

            if (epg?.now != null || epg?.next != null) {
                Spacer(modifier = Modifier.height(10.dp))
                epg.now?.let { now ->
                    Text(
                        text = "Şimdi: ${now.title}",
                        color = AtlasColors.Sky,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val span = (now.stopUnix - now.startUnix).coerceAtLeast(1L)
                    val prog = ((nowSec - now.startUnix).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { prog },
                        color = AtlasColors.Accent,
                        trackColor = AtlasColors.SurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
                epg.next?.let { nxt ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sonra: ${nxt.title}",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
