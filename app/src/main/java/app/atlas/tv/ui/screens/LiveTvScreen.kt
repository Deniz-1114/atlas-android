package app.atlas.tv.ui.screens

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONTokener
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.ChannelNowNext
import app.atlas.tv.data.EPGChannelSchedule
import app.atlas.tv.data.EPGProgramme
import app.atlas.tv.data.EPGReminder
import app.atlas.tv.data.LiveChannel
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.components.AtlasStateMessage
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.rememberTvTextFieldActivation
import app.atlas.tv.ui.components.tvTextFieldFocusExit
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private data class OfficialLivePage(val name: String, val url: String)

private val OFFICIAL_LIVE_PAGES = listOf(
    OfficialLivePage("Kanal D", "https://www.kanald.com.tr/canli-yayin"),
    OfficialLivePage("ATV", "https://www.atv.com.tr/canli-yayin"),
    OfficialLivePage("TV8", "https://www.tv8.com.tr/canli-yayin"),
    OfficialLivePage("Show TV", "https://www.showtv.com.tr/canli-yayin"),
    OfficialLivePage("Star TV", "https://www.startv.com.tr/canli-yayin"),
    OfficialLivePage("NOW", "https://www.nowtv.com.tr/canli-yayin"),
    OfficialLivePage("TRT 1", "https://www.tabii.com/tr/watch/live/trt1"),
    OfficialLivePage("Kanal 7", "https://www.kanal7.com/canli-izle"),
    OfficialLivePage("CNN Türk", "https://www.cnnturk.com/canli-yayin"),
    OfficialLivePage("TRT Haber", "https://www.trthaber.com/canli-yayin-izle.html"),
    OfficialLivePage("Halk TV", "https://halktv.com.tr/canli-yayin"),
    OfficialLivePage("Beyaz TV", "https://www.beyaztv.com.tr/canli-yayin")
)

private class LivePlayerChromeClient(
    private val container: FrameLayout,
    private val webView: WebView,
    private val onFullscreenChanged: (Boolean) -> Unit
) : WebChromeClient() {
    private var customView: View? = null
    private var customViewCallback: CustomViewCallback? = null
    var isFullscreen: Boolean = false
        private set

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        if (customView != null) {
            callback.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        webView.visibility = View.GONE
        container.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        isFullscreen = true
        onFullscreenChanged(true)
    }

    override fun onHideCustomView() {
        val view = customView ?: return
        container.removeView(view)
        customView = null
        webView.visibility = View.VISIBLE
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        isFullscreen = false
        onFullscreenChanged(false)
    }

    fun exitFullscreen() = onHideCustomView()
}

@Composable
fun LiveTvScreen(
    isTv: Boolean,
    onPlayChannel: (PlaybackArgs, List<PlaybackArgs>) -> Unit
) {
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var channels by remember { mutableStateOf<List<LiveChannel>>(emptyList()) }
    var epgMap by remember { mutableStateOf<Map<String, ChannelNowNext>>(emptyMap()) }
    val favoriteIds by app.settings.favoriteLiveIdsFlow.collectAsState(initial = emptySet())
    val epgReminders by app.settings.epgRemindersFlow.collectAsState(initial = emptyList())
    var selectedGroup by remember { mutableStateOf("Tümü") }
    var query by remember { mutableStateOf("") }
    var showTvSearch by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var selectedOfficialPage by remember { mutableStateOf<OfficialLivePage?>(null) }
    var guideLoading by remember { mutableStateOf(false) }
    var guideSchedules by remember { mutableStateOf<List<EPGChannelSchedule>>(emptyList()) }
    var guideQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    val searchFieldFocus = remember { FocusRequester() }
    val firstGroupFocus = remember { FocusRequester() }
    val firstChannelFocus = remember { FocusRequester() }
    val channelSearchActivation = rememberTvTextFieldActivation(isTv)
    val guideSearchActivation = rememberTvTextFieldActivation(isTv)

    LaunchedEffect(showTvSearch) {
        if (isTv && showTvSearch) {
            runCatching { searchFieldFocus.requestFocus() }
        }
    }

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

    fun loadGuide() {
        if (guideLoading) return
        guideLoading = true
        scope.launch {
            guideSchedules = runCatching { app.repository.getLiveGuide(16) }.getOrDefault(emptyList())
            guideLoading = false
        }
    }

    LaunchedEffect(Unit) { loadLive() }

    val groups = remember(channels) {
        val g = channels.map { it.cleanGroup }.filter { it.isNotBlank() }.distinct()
        listOf("Tümü", "Favoriler") + g
    }

    val filtered = remember(channels, selectedGroup, query, favoriteIds) {
        val baseList = channels.filter { ch ->
            val groupOk = when (selectedGroup) {
                "Tümü" -> true
                "Favoriler" -> favoriteIds.contains(ch.id)
                else -> ch.cleanGroup == selectedGroup
            }
            val queryOk = query.isBlank() || ch.name.contains(query, ignoreCase = true) || ch.cleanGroup.contains(query, ignoreCase = true)
            groupOk && queryOk
        }
        if (selectedGroup == "Tümü" && favoriteIds.isNotEmpty()) {
            baseList.sortedByDescending { favoriteIds.contains(it.id) }
        } else {
            baseList
        }
    }

    fun exitChannelSearchToGrid() {
        keyboardController?.hide()
        if (filtered.isNotEmpty()) {
            runCatching { firstChannelFocus.requestFocus() }
                .onFailure { runCatching { firstGroupFocus.requestFocus() } }
        } else {
            runCatching { firstGroupFocus.requestFocus() }
        }
    }

    BackHandler(enabled = isTv && (searchFocused || showTvSearch)) {
        keyboardController?.hide()
        if (searchFocused) {
            exitChannelSearchToGrid()
        } else {
            showTvSearch = false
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
                Text("Canlı TV", color = AtlasColors.TextPrimary, fontSize = if (isTv) 24.sp else 22.sp, fontWeight = FontWeight.Bold)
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
                TvPillButton(
                    text = "Program Rehberi",
                    icon = Icons.Default.LiveTv,
                    primary = false,
                    onClick = {
                        showGuide = true
                        if (guideSchedules.isEmpty()) loadGuide()
                    }
                )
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    readOnly = channelSearchActivation.readOnly,
                    onValueChange = { query = it },
                    placeholder = { Text("Kanal ara...", color = AtlasColors.TextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AtlasColors.TextSecondary) },
                    trailingIcon = if (!isTv && query.isNotBlank()) {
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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { exitChannelSearchToGrid() }),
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
                        .focusRequester(searchFieldFocus)
                        .then(channelSearchActivation.modifier)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .onPreviewKeyEvent { ev ->
                            if (isTv && ev.type == KeyEventType.KeyDown) {
                                when (ev.key) {
                                    Key.DirectionDown, Key.Escape, Key.Back -> {
                                        exitChannelSearchToGrid()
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
                if (isTv) {
                    TvPillButton(
                        text = "Kanallar",
                        icon = Icons.Default.ArrowDownward,
                        primary = false,
                        onClick = { exitChannelSearchToGrid() },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    )
                    if (query.isNotEmpty()) {
                        TvPillButton(
                            text = "Temizle",
                            icon = Icons.Default.Close,
                            primary = false,
                            onClick = { query = "" },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(groups) { idx, g ->
                TvChip(
                    label = g,
                    selected = selectedGroup == g,
                    onClick = { selectedGroup = g },
                    modifier = if (idx == 0) Modifier.focusRequester(firstGroupFocus) else Modifier
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "Resmi Canlı Yayınlar · Uygulama içinde",
            color = AtlasColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 8.dp)
        ) {
            items(OFFICIAL_LIVE_PAGES, key = OfficialLivePage::name) { page ->
                TvChip(
                    label = page.name,
                    selected = false,
                    icon = Icons.Default.PlayArrow,
                    onClick = { selectedOfficialPage = page }
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (loading && channels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }
        } else if (errorMsg != null && channels.isEmpty()) {
            AtlasStateMessage(
                title = "Canlı TV yüklenemedi",
                message = errorMsg.orEmpty(),
                isError = true,
                actionLabel = "Yeniden Dene",
                onAction = { scope.launch { loadLive() } }
            )
        } else if (selectedGroup == "Favoriler" && filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Henüz favori kanal yok. Yıldız simgesine tıklayın veya kanala basılı tutun.",
                    color = AtlasColors.TextSecondary
                )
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
                itemsIndexed(
                    items = filtered,
                    key = { _, it -> it.id },
                    contentType = { _, _ -> "live_channel" }
                ) { idx, ch ->
                    val epg = epgMap[ch.id] ?: epgMap[ch.key]
                    LiveChannelCard(
                        channel = ch,
                        epg = epg,
                        nowSec = nowSec,
                        isTv = isTv,
                        isFavorite = favoriteIds.contains(ch.id),
                        onToggleFavorite = { scope.launch { app.settings.toggleFavoriteLiveChannel(ch.id) } },
                        reminderIds = epgReminders.map { it.id }.toSet(),
                        onToggleReminder = { programme ->
                            val reminderId = "${ch.id}:${programme.startUnix}"
                            scope.launch {
                                if (epgReminders.any { it.id == reminderId }) {
                                    app.settings.removeEPGReminder(reminderId)
                                } else {
                                    app.settings.addEPGReminder(
                                        EPGReminder(
                                            id = reminderId,
                                            channelId = ch.id,
                                            channelName = ch.name,
                                            programmeTitle = programme.title,
                                            description = programme.description,
                                            startUnix = programme.startUnix
                                        )
                                    )
                                }
                            }
                        },
                        modifier = if (idx == 0) Modifier.focusRequester(firstChannelFocus) else Modifier,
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

    if (showGuide) {
        Dialog(
            onDismissRequest = { showGuide = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(if (isTv) 20.dp else 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = AtlasColors.Background,
                border = BorderStroke(1.dp, AtlasColors.CardBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(if (isTv) 18.dp else 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Program Rehberi", color = AtlasColors.TextPrimary, fontSize = if (isTv) 22.sp else 19.sp, fontWeight = FontWeight.Bold)
                            Text("6 saatlik zaman çizelgesi • programa dokunarak hatırlatıcı kurun", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                        TvPillButton(text = "Yenile", icon = Icons.Default.Refresh, onClick = { loadGuide() })
                        TvIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Rehberi kapat",
                            onClick = { showGuide = false },
                            size = 40.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = guideQuery,
                        readOnly = guideSearchActivation.readOnly,
                        onValueChange = { guideQuery = it.take(80) },
                        modifier = Modifier.fillMaxWidth().then(guideSearchActivation.modifier).tvTextFieldFocusExit(isTv),
                        singleLine = true,
                        label = { Text("Program, kanal veya kategori ara") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Program rehberinde ara") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AtlasColors.Accent,
                            unfocusedBorderColor = AtlasColors.CardBorder,
                            focusedTextColor = AtlasColors.TextPrimary,
                            unfocusedTextColor = AtlasColors.TextPrimary,
                            focusedLabelColor = AtlasColors.Accent,
                            unfocusedLabelColor = AtlasColors.TextSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    when {
                        guideLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AtlasColors.Accent)
                        }
                        guideSchedules.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("EPG programı bulunamadı. Rehberi yenileyerek tekrar deneyin.", color = AtlasColors.TextSecondary)
                        }
                        else -> {
                            val windowStart = (nowSec / 3600L) * 3600L
                            val timelineWidth = 720.dp
                            val nowOffsetDp = (((nowSec - windowStart) / 60.0).coerceIn(0.0, 360.0) * 2.0).dp
                            val timelineScrollState = rememberScrollState()
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Kanallar", modifier = Modifier.width(140.dp), color = AtlasColors.TextSecondary, fontSize = 11.sp)
                                    Row(modifier = Modifier.weight(1f).horizontalScroll(timelineScrollState)) {
                                        (0 until 6).forEach { hour ->
                                            val tick = windowStart + hour * 3600L
                                            val label = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(tick * 1000L))
                                            Box(modifier = Modifier.width(120.dp).padding(vertical = 6.dp)) {
                                                Text(label, color = AtlasColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(
                                        guideSchedules.filter { schedule ->
                                            val channel = channels.firstOrNull { it.id == schedule.channelId || it.key == schedule.channelKey }
                                            val categoryMatch = when (selectedGroup) {
                                                "Tümü" -> true
                                                "Favoriler" -> channel?.let { favoriteIds.contains(it.id) } == true
                                                else -> schedule.group.equals(selectedGroup, ignoreCase = true)
                                            }
                                            val textMatch = guideQuery.isBlank() || schedule.channelName.contains(guideQuery, true) ||
                                                schedule.group.contains(guideQuery, true) || schedule.programmes.any {
                                                    it.title.contains(guideQuery, true) || it.description.contains(guideQuery, true)
                                                }
                                            categoryMatch && textMatch
                                        },
                                        key = { it.channelId }
                                    ) { schedule ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(82.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.width(140.dp).padding(end = 8.dp).clickable {
                                                    showGuide = false
                                                    selectedGroup = if (schedule.group in groups) schedule.group else "Tümü"
                                                    query = schedule.channelName
                                                    showTvSearch = true
                                                    scope.launch {
                                                        delay(120)
                                                        runCatching { firstChannelFocus.requestFocus() }
                                                    }
                                                }
                                            ) {
                                                Text(schedule.channelName, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                if (schedule.group.isNotBlank()) Text(schedule.group, color = AtlasColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
                                            }
                                            Box(modifier = Modifier.weight(1f).horizontalScroll(timelineScrollState).height(78.dp)) {
                                                Box(modifier = Modifier.width(timelineWidth).height(78.dp)) {
                                                    (0..6).forEach { hour ->
                                                        Box(
                                                            modifier = Modifier.offset(x = (hour * 120).dp).width(1.dp).height(78.dp)
                                                                .background(AtlasColors.CardBorder.copy(alpha = 0.7f))
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier.offset(x = nowOffsetDp).width(2.dp).height(78.dp)
                                                            .background(AtlasColors.Accent.copy(alpha = 0.9f))
                                                    )
                                                    schedule.programmes.filter { programme ->
                                                        guideQuery.isBlank() || schedule.channelName.contains(guideQuery, true) ||
                                                            schedule.group.contains(guideQuery, true) || programme.title.contains(guideQuery, true) ||
                                                            programme.description.contains(guideQuery, true)
                                                    }.forEach { programme ->
                                                        val leftMinutes = ((programme.startUnix - windowStart) / 60.0).coerceAtLeast(0.0)
                                                        val rightMinutes = ((programme.stopUnix - windowStart) / 60.0).coerceAtMost(360.0)
                                                        val minutes = rightMinutes - leftMinutes
                                                        if (minutes > 0) {
                                                            val reminderId = "${schedule.channelId}:${programme.startUnix}"
                                                            val isReminderSet = epgReminders.any { it.id == reminderId }
                                                            val startTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(programme.startUnix * 1000L))
                                                            val endTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(programme.stopUnix * 1000L))
                                                            Surface(
                                                                modifier = Modifier.offset(x = (leftMinutes * 2).dp, y = 4.dp)
                                                                    .width((minutes * 2).dp.coerceAtLeast(38.dp)).height(70.dp)
                                                                    .padding(horizontal = 2.dp)
                                                                    .clickable {
                                                                        scope.launch {
                                                                            if (isReminderSet) app.settings.removeEPGReminder(reminderId)
                                                                            else app.settings.addEPGReminder(
                                                                                EPGReminder(
                                                                                    id = reminderId,
                                                                                    channelId = schedule.channelId,
                                                                                    channelName = schedule.channelName,
                                                                                    programmeTitle = programme.title,
                                                                                    description = programme.description,
                                                                                    startUnix = programme.startUnix
                                                                                )
                                                                            )
                                                                        }
                                                                    },
                                                                color = if (isReminderSet) AtlasColors.Accent.copy(alpha = 0.32f) else AtlasColors.SurfaceVariant,
                                                                shape = RoundedCornerShape(8.dp),
                                                                border = BorderStroke(1.dp, if (isReminderSet) AtlasColors.Accent else AtlasColors.CardBorder)
                                                            ) {
                                                                Column(modifier = Modifier.padding(6.dp)) {
                                                                    Text("$startTime–$endTime", color = AtlasColors.Sky, fontSize = 9.sp, maxLines = 1)
                                                                    Text(programme.title, color = AtlasColors.TextPrimary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                                    Text(if (isReminderSet) "● Hatırlatılıyor" else "Hatırlatmak için seç", color = AtlasColors.TextSecondary, fontSize = 9.sp, maxLines = 1)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedOfficialPage?.let { page ->
        var pageWebView by remember(page.url) { mutableStateOf<WebView?>(null) }
        var playerChrome by remember(page.url) { mutableStateOf<LivePlayerChromeClient?>(null) }
        var isVideoFullscreen by remember(page.url) { mutableStateOf(false) }
        BackHandler {
            when {
                isVideoFullscreen -> playerChrome?.exitFullscreen()
                pageWebView?.canGoBack() == true -> pageWebView?.goBack()
                else -> selectedOfficialPage = null
            }
        }
        Dialog(
            onDismissRequest = { selectedOfficialPage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    val container = FrameLayout(viewContext).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        isFocusableInTouchMode = true
                    }
                    val webView = WebView(viewContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                    }
                    container.addView(
                        webView,
                        FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    )

                    val chrome = LivePlayerChromeClient(container, webView) { isFullscreen ->
                        isVideoFullscreen = isFullscreen
                    }
                    playerChrome = chrome
                    pageWebView = webView
                    webView.webChromeClient = chrome
                    webView.webViewClient = object : WebViewClient() {
                        private var playerLookupStarted = false
                        private var playerFrameLoaded = false

                        override fun onPageFinished(view: WebView, url: String?) {
                            super.onPageFinished(view, url)
                            if (playerLookupStarted || playerFrameLoaded) return
                            playerLookupStarted = true
                            probeForPlayerFrame(view, retriesRemaining = 5)
                        }

                        private fun probeForPlayerFrame(view: WebView, retriesRemaining: Int) {
                            val script = """
                                (function() {
                                  const blocked = /(doubleclick|googlesyndication|adservice|analytics|tracking|\/ads?\/)/i;
                                  const frames = Array.from(document.querySelectorAll('iframe[src]'))
                                    .map(frame => ({
                                      src: frame.src,
                                      rect: frame.getBoundingClientRect()
                                    }))
                                    .filter(frame => frame.src.startsWith('https://') &&
                                      !blocked.test(frame.src) && frame.rect.width >= 280 && frame.rect.height >= 150)
                                    .sort((a, b) => (b.rect.width * b.rect.height) - (a.rect.width * a.rect.height));
                                  return frames.length ? encodeURIComponent(frames[0].src) : '';
                                })();
                            """.trimIndent()
                            view.evaluateJavascript(script) { result ->
                                val encodedUrl = runCatching {
                                    JSONTokener(result ?: "\"\"").nextValue() as? String
                                }.getOrNull().orEmpty()
                                val frameUrl = Uri.decode(encodedUrl)
                                val uri = runCatching { Uri.parse(frameUrl) }.getOrNull()
                                if (uri?.scheme == "https" && !uri.host.isNullOrBlank()) {
                                    playerFrameLoaded = true
                                    val safeFrameUrl = uri.toString()
                                        .replace("&", "&amp;")
                                        .replace("\"", "&quot;")
                                        .replace("<", "&lt;")
                                    val playerOnlyDocument = """
                                        <!doctype html>
                                        <html><head><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                                        <body style="margin:0;background:#000;overflow:hidden">
                                          <iframe src="$safeFrameUrl" title="${page.name} live player"
                                            allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                                            allowfullscreen
                                            style="position:fixed;inset:0;width:100vw;height:100vh;border:0"></iframe>
                                        </body></html>
                                    """.trimIndent()
                                    view.loadDataWithBaseURL(page.url, playerOnlyDocument, "text/html", "UTF-8", null)
                                } else if (retriesRemaining > 0) {
                                    view.postDelayed({ probeForPlayerFrame(view, retriesRemaining - 1) }, 900L)
                                }
                            }
                        }
                    }
                    webView.loadUrl(page.url)
                    container
                },
                update = { }
            )
        }
        DisposableEffect(page.url) {
            onDispose {
                playerChrome?.exitFullscreen()
                pageWebView?.apply {
                    (parent as? ViewGroup)?.removeView(this)
                    stopLoading()
                    loadUrl("about:blank")
                    removeAllViews()
                    destroy()
                }
                pageWebView = null
                playerChrome = null
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveChannelCard(
    channel: LiveChannel,
    epg: ChannelNowNext?,
    nowSec: Long,
    isTv: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    reminderIds: Set<String>,
    onToggleReminder: (EPGProgramme) -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.03f else 1f,
        animationSpec = tween(75),
        label = "liveScale"
    )
    val logoReq = remember(channel.logo) {
        ImageRequest.Builder(context)
            .data(channel.logo)
            .size(144, 144)
            .build()
    }

    Surface(
        shape = AtlasShapes.Card,
        color = if (focused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
        border = if (focused) BorderStroke(2.5.dp, AtlasColors.Accent) else BorderStroke(1.dp, AtlasColors.CardBorder),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (isTv) null else LocalIndication.current,
                onClick = onClick,
                onLongClick = onToggleFavorite
            )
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
                        .background(AtlasColors.TextPrimary.copy(alpha = 0.08f)),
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
                        color = AtlasColors.TextPrimary,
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
                TvIconButton(
                    icon = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Favorilerden Çıkar" else "Favoriye Ekle",
                    onClick = onToggleFavorite,
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = if (isFavorite) AtlasColors.AccentGold else AtlasColors.TextSecondary,
                    containerColor = Color.Transparent
                )
                Spacer(modifier = Modifier.width(4.dp))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Sonra: ${nxt.title}",
                            color = AtlasColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TvIconButton(
                            icon = if ("${channel.id}:${nxt.startUnix}" in reminderIds) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                            contentDescription = if ("${channel.id}:${nxt.startUnix}" in reminderIds) "Hatırlatmayı kaldır" else "Programı hatırlat",
                            onClick = { onToggleReminder(nxt) },
                            size = 30.dp,
                            iconSize = 16.dp,
                            tint = if ("${channel.id}:${nxt.startUnix}" in reminderIds) AtlasColors.AccentGold else AtlasColors.TextSecondary,
                            containerColor = Color.Transparent
                        )
                    }
                }
            }
        }
    }
}
