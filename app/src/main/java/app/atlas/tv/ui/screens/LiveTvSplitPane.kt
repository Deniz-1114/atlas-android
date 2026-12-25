package app.atlas.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.data.ChannelNowNext
import app.atlas.tv.data.LiveChannel
import app.atlas.tv.ui.i18n.Text
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

/** One entry in the left category pane: "All", "Favorites", or a channel group, with its channel count. */
internal data class LiveCategory(val key: String, val label: String, val count: Int)

private val CategoryPaneWidth: Dp = 300.dp

/**
 * Android TV Live TV split page, modelled on the Atlas Tizen hub's Live TV tab:
 *   left  — categories (All channels first, then favourites and groups), each with a count
 *   right — every channel in the selected category in one continuous scrolling list,
 *           with logo, name and the current programme from EPG.
 *
 * D-pad: Right from a category moves into the channel list; Left from the first column
 * returns to the selected category. Up/Down scroll within each pane. OK on a category
 * selects it and keeps focus there; OK on a channel plays it with the visible list as queue.
 */
@Composable
internal fun LiveTvSplitPane(
    categories: List<LiveCategory>,
    selectedKey: String,
    onSelectCategory: (String) -> Unit,
    channels: List<LiveChannel>,
    epgMap: Map<String, ChannelNowNext>,
    favoriteIds: Set<String>,
    emptyMessage: String,
    onPlay: (LiveChannel) -> Unit,
    onToggleFavorite: (LiveChannel) -> Unit,
    firstChannelFocus: FocusRequester,
    modifier: Modifier = Modifier
) {
    val categoryState = rememberLazyListState()
    val channelState = rememberLazyListState()
    val selectedCategoryFocus = remember { FocusRequester() }

    // A new category starts at the top of its channel list, like the Tizen re-render.
    LaunchedEffect(selectedKey) {
        channelState.scrollToItem(0)
        val index = categories.indexOfFirst { it.key == selectedKey }
        if (index >= 0 && categoryState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            categoryState.scrollToItem(index)
        }
    }

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left: categories
        Column(
            modifier = Modifier
                .width(CategoryPaneWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(AtlasColors.Surface)
                .padding(8.dp)
        ) {
            LazyColumn(
                state = categoryState,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = categories, key = { it.key }) { category ->
                    CategoryRow(
                        label = category.label,
                        count = category.count,
                        selected = category.key == selectedKey,
                        onClick = { onSelectCategory(category.key) },
                        onRight = {
                            if (channels.isNotEmpty()) runCatching { firstChannelFocus.requestFocus() }
                        },
                        focusRequester = if (category.key == selectedKey) selectedCategoryFocus else null
                    )
                }
            }
        }

        // Right: channels in the selected category
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (channels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = emptyMessage,
                        color = AtlasColors.TextSecondary,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    state = channelState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = channels,
                        key = { _, ch -> ch.id },
                        contentType = { _, _ -> "tv_live_row" }
                    ) { index, channel ->
                        ChannelRow(
                            number = index + 1,
                            channel = channel,
                            nowTitle = (epgMap[channel.id] ?: epgMap[channel.key])?.now?.title,
                            isFavorite = favoriteIds.contains(channel.id),
                            onClick = { onPlay(channel) },
                            onLongClick = { onToggleFavorite(channel) },
                            onLeft = { runCatching { selectedCategoryFocus.requestFocus() } },
                            modifier = if (index == 0) Modifier.focusRequester(firstChannelFocus) else Modifier
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onRight: () -> Unit,
    focusRequester: FocusRequester?,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val rowModifier = modifier
        .fillMaxWidth()
        .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
        .onFocusChanged { focused = it.isFocused }
        .onPreviewKeyEvent { ev ->
            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionRight) {
                onRight()
                true
            } else {
                false
            }
        }

    Surface(
        onClick = onClick,
        shape = AtlasShapes.Control,
        color = when {
            focused -> AtlasColors.TextPrimary.copy(alpha = 0.14f)
            selected -> AtlasColors.Accent.copy(alpha = 0.18f)
            else -> Color.Transparent
        },
        border = if (focused) BorderStroke(3.dp, AtlasColors.TextPrimary) else null,
        modifier = rowModifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                color = if (selected || focused) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                fontSize = 16.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = count.toString(),
                color = AtlasColors.Accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    number: Int,
    channel: LiveChannel,
    nowTitle: String?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val logoRequest = remember(channel.logo) {
        ImageRequest.Builder(context)
            .data(channel.logo)
            .size(144, 144)
            .build()
    }

    Surface(
        shape = AtlasShapes.Control,
        color = if (focused) AtlasColors.TextPrimary.copy(alpha = 0.14f) else AtlasColors.Surface,
        border = if (focused) BorderStroke(3.dp, AtlasColors.TextPrimary) else null,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft) {
                    onLeft()
                    true
                } else {
                    false
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .focusable()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = number.toString(),
                color = if (focused) AtlasColors.Accent else AtlasColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.width(40.dp)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 60.dp, height = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AtlasColors.TextPrimary.copy(alpha = 0.08f))
            ) {
                if (channel.logo.isNotBlank()) {
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 52.dp, height = 36.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = AtlasColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!nowTitle.isNullOrBlank()) {
                    Text(
                        text = nowTitle,
                        color = AtlasColors.Sky,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isFavorite) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favori",
                    tint = AtlasColors.AccentGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
