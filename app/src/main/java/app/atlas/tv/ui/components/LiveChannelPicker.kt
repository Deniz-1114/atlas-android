package app.atlas.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.data.ChannelNowNext
import app.atlas.tv.data.LiveChannel
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.i18n.Text
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import coil3.compose.SubcomposeAsyncImage

/*
 * Android TV channel picker, modelled on the Atlas Tizen player's sidebar:
 *   Groups (Search row, All Channels, then sorted groups with counts)
 *     -> Channels of one group (numbered, logo + name, current channel marked)
 *     -> Search across all visible groups (hidden groups excluded)
 *
 * Focus is tracked logically (index per mode), not with Compose focus traversal,
 * so D-pad movement is predictable inside long lazy lists. Directional keys are
 * consumed by the picker root so focus never leaves the panel while it is open.
 */

internal const val PICKER_ALL_KEY = "__all_channels__"
private const val PICKER_UNGROUPED = "Grupsuz"
internal const val PICKER_SEARCH_LIMIT = 60

enum class LivePickerMode { GROUPS, CHANNELS, SEARCH }

class LivePickerGroup(val key: String, val label: String, val channels: List<LiveChannel>) {
    val count: Int get() = channels.size
}

/** Visible (non-hidden) channels grouped the way the Tizen picker does it. */
class LivePickerIndex(allChannels: List<LiveChannel>, hiddenGroups: Set<String>) {
    val visible: List<LiveChannel> = allChannels.filterNot { it.cleanGroup in hiddenGroups }
    val groups: List<LivePickerGroup>

    init {
        val byName = visible.groupBy { groupName(it) }
        groups = buildList {
            add(LivePickerGroup(PICKER_ALL_KEY, "Tüm Kanallar", visible))
            byName.keys
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
                .forEach { name -> add(LivePickerGroup(name, name, byName.getValue(name))) }
        }
    }

    fun groupFor(key: String?): LivePickerGroup? = groups.firstOrNull { it.key == key }

    fun groupName(channel: LiveChannel): String = channel.cleanGroup.ifBlank { PICKER_UNGROUPED }

    /** Name-contains search across every visible group, like the Tizen search. */
    fun search(query: String): List<LiveChannel> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return visible.filter { it.name.lowercase().contains(q) }
    }
}

/** Playback arguments for a picked channel, including the now-playing title when known. */
fun LiveChannel.toPlaybackArgs(epg: Map<String, ChannelNowNext>): PlaybackArgs {
    val now = (epg[id] ?: epg[key])?.now?.title
    return PlaybackArgs(
        title = name,
        subtitle = now ?: cleanGroup,
        isLive = true,
        liveChannelId = id,
        posterUrl = logo
    )
}

/**
 * Logical focus and navigation state. Index 0 of the group list is the Search row,
 * index n (n >= 1) is `index.groups[n - 1]`.
 */
class LiveChannelPickerState {
    var mode by mutableStateOf(LivePickerMode.GROUPS)
    var groupFocus by mutableIntStateOf(1)
    var openGroupKey by mutableStateOf<String?>(null)
    var channelFocus by mutableIntStateOf(0)
    var query by mutableStateOf("")
    /** -1 = the search input, otherwise the index of a result row. */
    var searchFocus by mutableIntStateOf(-1)

    /** Re-opening returns to the last group with the current channel focused, like Tizen. */
    fun open(index: LivePickerIndex, currentChannelId: String) {
        val openGroup = index.groupFor(openGroupKey)
        if (openGroup != null && openGroup.channels.isNotEmpty()) {
            mode = LivePickerMode.CHANNELS
            channelFocus = openGroup.channels.indexOfFirst { it.id == currentChannelId }.coerceAtLeast(0)
            return
        }
        openGroupKey = null
        mode = LivePickerMode.GROUPS
        val current = index.visible.firstOrNull { it.id == currentChannelId }
        val groupIndex = current?.let { ch -> index.groups.indexOfFirst { it.key == index.groupName(ch) } } ?: -1
        groupFocus = if (groupIndex >= 0) groupIndex + 1 else 1
    }

    fun enterGroup(index: LivePickerIndex, groupItem: Int, currentChannelId: String) {
        val group = index.groups.getOrNull(groupItem - 1) ?: return
        openGroupKey = group.key
        mode = LivePickerMode.CHANNELS
        channelFocus = group.channels.indexOfFirst { it.id == currentChannelId }.coerceAtLeast(0)
    }

    fun backToGroups(index: LivePickerIndex) {
        val row = index.groups.indexOfFirst { it.key == openGroupKey }.coerceAtLeast(0)
        mode = LivePickerMode.GROUPS
        groupFocus = row + 1
    }

    fun enterSearch() {
        mode = LivePickerMode.SEARCH
        query = ""
        searchFocus = -1
    }

    fun leaveSearch() {
        mode = LivePickerMode.GROUPS
        query = ""
        searchFocus = -1
        groupFocus = 0
    }
}

/** Remote-driven channel picker overlay for Android TV live playback. */
@Composable
fun LiveChannelPicker(
    index: LivePickerIndex,
    state: LiveChannelPickerState,
    currentChannelId: String,
    loading: Boolean,
    loadFailed: Boolean,
    onPlay: (LiveChannel) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val groupsState = rememberLazyListState()
    val channelsState = rememberLazyListState()
    val resultsState = rememberLazyListState()
    val activation = rememberTvTextFieldActivation(isTv = true)
    val keyboard = LocalSoftwareKeyboardController.current

    val openGroup = index.groupFor(state.openGroupKey)
    val channelRows = openGroup?.channels.orEmpty()
    val playingGroupKey = index.visible.firstOrNull { it.id == currentChannelId }?.let { index.groupName(it) }
    val results = if (state.mode == LivePickerMode.SEARCH) index.search(state.query) else emptyList()
    val shownResults = results.take(PICKER_SEARCH_LIMIT)

    LaunchedEffect(state.mode) {
        if (state.mode == LivePickerMode.SEARCH) {
            runCatching { fieldFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    LaunchedEffect(state.groupFocus, state.mode) {
        if (state.mode == LivePickerMode.GROUPS) ensureVisible(groupsState, state.groupFocus)
    }
    LaunchedEffect(state.channelFocus, state.mode) {
        if (state.mode == LivePickerMode.CHANNELS) ensureVisible(channelsState, state.channelFocus)
    }
    LaunchedEffect(state.searchFocus, state.mode) {
        if (state.mode == LivePickerMode.SEARCH) {
            if (state.searchFocus < 0) resultsState.animateScrollToItem(0)
            else ensureVisible(resultsState, state.searchFocus)
        }
    }

    fun focusSearchInput() {
        runCatching { fieldFocus.requestFocus() }
    }

    fun focusResults() {
        keyboard?.hide()
        runCatching { rootFocus.requestFocus() }
    }

    fun handleKey(key: Key): Boolean {
        when (state.mode) {
            LivePickerMode.GROUPS -> when (key) {
                Key.DirectionUp -> {
                    state.groupFocus = (state.groupFocus - 1).coerceAtLeast(0)
                    return true
                }
                Key.DirectionDown -> {
                    state.groupFocus = (state.groupFocus + 1).coerceAtMost(index.groups.size)
                    return true
                }
                Key.DirectionLeft -> return true
                Key.DirectionRight, Key.Back, Key.Escape -> {
                    onClose()
                    return true
                }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (state.groupFocus == 0) state.enterSearch()
                    else state.enterGroup(index, state.groupFocus, currentChannelId)
                    return true
                }
                else -> return false
            }

            LivePickerMode.CHANNELS -> when (key) {
                Key.DirectionUp -> {
                    state.channelFocus = (state.channelFocus - 1).coerceAtLeast(0)
                    return true
                }
                Key.DirectionDown -> {
                    state.channelFocus = (state.channelFocus + 1).coerceAtMost((channelRows.size - 1).coerceAtLeast(0))
                    return true
                }
                Key.DirectionLeft, Key.Back, Key.Escape -> {
                    state.backToGroups(index)
                    return true
                }
                Key.DirectionRight -> {
                    onClose()
                    return true
                }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    channelRows.getOrNull(state.channelFocus)?.let(onPlay)
                    return true
                }
                else -> return false
            }

            LivePickerMode.SEARCH -> {
                if (state.searchFocus < 0) {
                    // Input row: Enter/OK is left to the text field so it opens the on-screen keyboard.
                    return when (key) {
                        Key.DirectionDown -> {
                            if (shownResults.isNotEmpty()) {
                                state.searchFocus = 0
                                focusResults()
                            }
                            true
                        }
                        Key.DirectionUp, Key.DirectionLeft -> true
                        Key.DirectionRight -> {
                            onClose()
                            true
                        }
                        Key.Back, Key.Escape -> {
                            keyboard?.hide()
                            state.leaveSearch()
                            true
                        }
                        else -> false
                    }
                }
                return when (key) {
                    Key.DirectionDown -> {
                        state.searchFocus = (state.searchFocus + 1).coerceAtMost(shownResults.size - 1)
                        true
                    }
                    Key.DirectionUp -> {
                        if (state.searchFocus == 0) {
                            state.searchFocus = -1
                            focusSearchInput()
                        } else {
                            state.searchFocus -= 1
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        shownResults.getOrNull(state.searchFocus)?.let(onPlay)
                        true
                    }
                    Key.DirectionLeft, Key.Back, Key.Escape -> {
                        state.leaveSearch()
                        true
                    }
                    Key.DirectionRight -> {
                        onClose()
                        true
                    }
                    else -> false
                }
            }
        }
        return false
    }

    val title = when (state.mode) {
        LivePickerMode.GROUPS -> "Gruplar"
        LivePickerMode.CHANNELS -> openGroup?.label ?: "Kanallar"
        LivePickerMode.SEARCH -> "Ara"
    }

    Column(
        modifier = modifier
            .width(PickerWidth)
            .fillMaxHeight()
            .background(AtlasColors.Surface.copy(alpha = 0.94f))
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.key == Key.Back || ev.key == Key.Escape) {
                    // Act on release so the Activity does not also treat it as system back.
                    if (ev.type == KeyEventType.KeyUp) handleKey(Key.Back)
                    true
                } else if (ev.type == KeyEventType.KeyDown) {
                    if (ev.key == Key.Menu) {
                        onClose()
                        true
                    } else {
                        handleKey(ev.key)
                    }
                } else {
                    false
                }
            }
    ) {
        Text(
            text = title,
            color = AtlasColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )

        when (state.mode) {
            LivePickerMode.GROUPS -> {
                if (index.visible.isEmpty()) {
                    PickerMessage(
                        text = when {
                            loading -> "Kanallar yükleniyor…"
                            loadFailed -> "Kanal listesi yüklenemedi"
                            else -> "Görünür kanal yok"
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        state = groupsState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item(key = "__search_row__") {
                            PickerRow(
                                focused = state.groupFocus == 0,
                                active = false,
                                onClick = { state.enterSearch() }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = if (state.groupFocus == 0) AtlasColors.Accent else AtlasColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Ara",
                                    color = if (state.groupFocus == 0) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                                    fontSize = 18.sp,
                                    fontWeight = if (state.groupFocus == 0) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        itemsIndexed(index.groups) { i, group ->
                            PickerRow(
                                focused = state.groupFocus == i + 1,
                                active = group.key == playingGroupKey,
                                onClick = { state.enterGroup(index, i + 1, currentChannelId) }
                            ) {
                                Text(
                                    text = group.label,
                                    color = if (state.groupFocus == i + 1) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                                    fontSize = 18.sp,
                                    fontWeight = if (state.groupFocus == i + 1) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = group.count.toString(),
                                    color = AtlasColors.Accent,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            LivePickerMode.CHANNELS -> {
                if (channelRows.isEmpty()) {
                    PickerMessage(text = "Bu grupta kanal yok", modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(
                        state = channelsState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(channelRows) { i, channel ->
                            PickerRow(
                                focused = state.channelFocus == i,
                                active = channel.id == currentChannelId,
                                onClick = { onPlay(channel) },
                                rowHeight = ChannelRowHeight
                            ) {
                                Text(
                                    text = (i + 1).toString(),
                                    color = if (state.channelFocus == i) AtlasColors.Accent else AtlasColors.TextSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.width(44.dp)
                                )
                                ChannelLogo(channel = channel, modifier = Modifier.width(40.dp).height(32.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = channel.name,
                                    color = if (state.channelFocus == i || channel.id == currentChannelId) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                                    fontSize = 17.sp,
                                    fontWeight = if (channel.id == currentChannelId) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            LivePickerMode.SEARCH -> {
                val inputFocused = state.searchFocus < 0
                Surface(
                    shape = AtlasShapes.Control,
                    color = AtlasColors.SurfaceVariant,
                    border = if (inputFocused) BorderStroke(2.dp, AtlasColors.TextPrimary) else null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = AtlasColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicTextField(
                            value = state.query,
                            onValueChange = {
                                state.query = it
                                state.searchFocus = -1
                            },
                            readOnly = activation.readOnly,
                            singleLine = true,
                            textStyle = TextStyle(color = AtlasColors.TextPrimary, fontSize = 17.sp),
                            cursorBrush = SolidColor(AtlasColors.Accent),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (state.query.isEmpty()) {
                                        Text(
                                            text = "Kanal ara...",
                                            color = AtlasColors.TextSecondary,
                                            fontSize = 17.sp,
                                            maxLines = 1
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(fieldFocus)
                                .then(activation.modifier)
                        )
                    }
                }

                when {
                    state.query.isBlank() -> PickerMessage(
                        text = "Tüm gruplarda aramak için yazın",
                        modifier = Modifier.weight(1f)
                    )
                    results.isEmpty() -> PickerMessage(
                        text = "Kanal bulunamadı",
                        modifier = Modifier.weight(1f)
                    )
                    else -> LazyColumn(
                        state = resultsState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(shownResults) { i, channel ->
                            PickerRow(
                                focused = state.searchFocus == i,
                                active = channel.id == currentChannelId,
                                onClick = { onPlay(channel) },
                                rowHeight = ChannelRowHeight
                            ) {
                                ChannelLogo(channel = channel, modifier = Modifier.width(40.dp).height(32.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = channel.name,
                                    color = if (state.searchFocus == i) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                                    fontSize = 17.sp,
                                    fontWeight = if (state.searchFocus == i) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = index.groupName(channel),
                                    color = AtlasColors.Accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp).width(96.dp)
                                )
                            }
                        }
                        if (results.size > PICKER_SEARCH_LIMIT) {
                            item(key = "__more__") {
                                PickerMessage(
                                    text = "Daha fazla sonuç için aramayı daraltın",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Gezin • Seç • Geri Dön",
            color = AtlasColors.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp)
        )
    }
}

private val PickerWidth: Dp = 400.dp
private val ChannelRowHeight: Dp = 60.dp
private val GroupRowHeight: Dp = 56.dp

/** Scrolls a lazy list just enough to keep [index] visible, with one row of context. */
private suspend fun ensureVisible(state: LazyListState, index: Int) {
    val visible = state.layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return
    val first = visible.first().index
    val last = visible.last().index
    val margin = 1
    when {
        index <= first -> state.animateScrollToItem((index - margin).coerceAtLeast(0))
        index >= last -> state.animateScrollToItem((index - (visible.size - 1 - margin)).coerceAtLeast(0))
    }
}

@Composable
private fun PickerRow(
    focused: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rowHeight: Dp = GroupRowHeight,
    content: @Composable RowScope.() -> Unit
) {
    val background = when {
        focused -> AtlasColors.TextPrimary.copy(alpha = 0.12f)
        active -> AtlasColors.Accent.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    Surface(
        onClick = onClick,
        shape = AtlasShapes.Control,
        color = background,
        border = if (focused) BorderStroke(2.dp, AtlasColors.TextPrimary) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(rowHeight)
        ) {
            // Left accent bar marks the focused / playing row, as in the Tizen sidebar.
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        when {
                            focused || active -> AtlasColors.Accent
                            else -> Color.Transparent
                        }
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp).weight(1f),
                content = content
            )
        }
    }
}

@Composable
private fun PickerMessage(text: String, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = text,
            color = AtlasColors.TextSecondary,
            fontSize = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Channel logo chip. Logos sit on a light chip (as on Tizen) so transparent artwork reads;
 * missing or failed logos fall back to the channel's initials.
 */
@Composable
private fun ChannelLogo(channel: LiveChannel, modifier: Modifier = Modifier) {
    val hasLogo = channel.logo.isNotBlank()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (hasLogo) Color(0xFFE9EDF4) else AtlasColors.SurfaceVariant)
    ) {
        if (hasLogo) {
            SubcomposeAsyncImage(
                model = channel.logo,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(3.dp),
                loading = { ChannelInitials(channel.name) },
                error = { ChannelInitials(channel.name) }
            )
        } else {
            ChannelInitials(channel.name)
        }
    }
}

@Composable
private fun ChannelInitials(name: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(AtlasColors.SurfaceVariant)
    ) {
        Text(
            text = name.trim().take(2).uppercase().ifEmpty { "?" },
            color = AtlasColors.Accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
