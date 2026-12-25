package app.atlas.tv.ui.components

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import app.atlas.tv.ui.i18n.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.data.ContinueWatchingItem
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import app.atlas.tv.ui.theme.mediaTypeLabel
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.material.icons.filled.Movie
import coil3.request.ImageRequest

/** Website poster card: 2:3 poster, 12dp corners, hairline border, title + year beneath. */
private val PosterCardShape = RoundedCornerShape(12.dp)

@Composable
fun MediaCard(
    item: MediaItemSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 136.dp
) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    // Like the website, the poster shrinks on focus instead of growing, so it never overlaps its
    // neighbours; the ring carries the focus signal. Title text stays put.
    val scale by animateFloatAsState(
        targetValue = if (focused) 0.95f else 1f,
        animationSpec = tween(150),
        label = "cardScale"
    )
    val imgUrl = item.posterUrl.ifBlank { item.backdropUrl }
    val imgRequest = remember(imgUrl) {
        ImageRequest.Builder(context)
            .data(imgUrl)
            .size(340, 510)
            .build()
    }
    val accessibleLabel = buildString {
        append(item.title)
        if (item.year.isNotBlank()) append(", ${item.year}")
        append(", ${mediaTypeLabel(item.type)}")
        if (item.rating > 0.1) append(", puan ${String.format("%.1f", item.rating)}")
    }

    Column(
        modifier = modifier
            .width(width)
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = accessibleLabel
            }
            .padding(4.dp)
    ) {
        Surface(
            shape = PosterCardShape,
            color = AtlasColors.SurfaceVariant,
            border = if (focused) BorderStroke(3.dp, AtlasColors.TextPrimary) else BorderStroke(1.dp, AtlasColors.CardBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                SubcomposeAsyncImage(
                    model = imgRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { PosterPlaceholder(title = null) },
                    error = { PosterPlaceholder(title = item.title) }
                )
                // Top-left type badge
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = mediaTypeLabel(item.type),
                        color = AtlasColors.Sky,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                // Top-right rating badge
                if (item.rating > 0.1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = AtlasColors.AccentGold,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format("%.1f", item.rating),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            color = AtlasColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item.year.isNotBlank()) {
            Text(
                text = item.year,
                color = AtlasColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

/** Loading (title == null) and failed-image placeholder for poster cards. */
@Composable
private fun PosterPlaceholder(title: String?) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(AtlasColors.SurfaceVariant)
            .padding(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Movie,
            contentDescription = null,
            tint = AtlasColors.TextSecondary.copy(alpha = 0.6f),
            modifier = Modifier.size(28.dp)
        )
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = AtlasColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
fun MediaCarousel(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
    isTv: Boolean = false,
    onSeeAllClick: (() -> Unit)? = null
) {
    if (items.isEmpty()) return
    val cardWidth = if (isTv) 158.dp else 128.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = AtlasColors.TextPrimary,
                fontSize = if (isTv) 20.sp else 17.sp,
                fontWeight = FontWeight.Bold
            )
            if (onSeeAllClick != null) {
                TvChip(
                    label = "Tümünü Gör ›",
                    selected = false,
                    onClick = onSeeAllClick
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = if (isTv) 18.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp)
        ) {
            items(
                items = items,
                key = { "${it.type}:${it.id}" },
                contentType = { "media_card" }
            ) { item ->
                MediaCard(
                    item = item,
                    width = cardWidth,
                    onClick = { onItemClick(item) }
                )
            }
        }
        Spacer(modifier = Modifier.height(if (isTv) 14.dp else 10.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchingCarousel(
    items: List<ContinueWatchingItem>,
    onResumeClick: (ContinueWatchingItem) -> Unit,
    onRemoveClick: (ContinueWatchingItem) -> Unit,
    isTv: Boolean = false
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val cardWidth = if (isTv) 216.dp else 184.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Devam Et",
            color = AtlasColors.TextPrimary,
            fontSize = if (isTv) 20.sp else 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = if (isTv) 18.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 10.dp)
        ) {
            items(
                items = items,
                key = { it.key },
                contentType = { "continue_card" }
            ) { entry ->
                var focused by remember { mutableStateOf(false) }
                val scale by animateFloatAsState(
                    targetValue = if (focused) 1.045f else 1f,
                    animationSpec = tween(75),
                    label = "cwScale"
                )
                val imgUrl = entry.backdropUrl.ifBlank { entry.posterUrl }
                val imgReq = remember(imgUrl) {
                    ImageRequest.Builder(context)
                        .data(imgUrl)
                        .size(480, 270)
                        .build()
                }

                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = if (isTv) null else LocalIndication.current,
                            onClick = { onResumeClick(entry) },
                            onLongClick = { onRemoveClick(entry) }
                        )
                        .focusable()
                        .padding(4.dp)
                ) {
                    Surface(
                        shape = AtlasShapes.Poster,
                        color = AtlasColors.SurfaceVariant,
                        border = if (focused) BorderStroke(2.5.dp, AtlasColors.Accent) else BorderStroke(1.dp, AtlasColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = imgReq,
                                contentDescription = entry.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.24f))
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Devam Et",
                                    tint = if (focused) AtlasColors.Accent else Color.White,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(22.dp)
                                )
                            }
                            if (entry.remainingMinutes > 0) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "${entry.remainingMinutes} dk kaldı",
                                        color = AtlasColors.Sky,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { entry.progress.coerceAtLeast(0.04f) },
                                color = AtlasColors.Accent,
                                trackColor = Color.White.copy(alpha = 0.28f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .align(Alignment.BottomCenter)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = entry.title,
                        color = AtlasColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = if (entry.mediaType != "movie") {
                        "S${entry.season} • B${entry.episode}"
                    } else {
                        "Film • %${(entry.progress * 100).toInt()}"
                    }
                    Text(
                        text = meta,
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(if (isTv) 14.dp else 10.dp))
    }
}

@Composable
fun HeroBanner(
    item: MediaItemSummary,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    isTv: Boolean = false,
    playFocusRequester: FocusRequester? = null
) {
    val context = LocalContext.current
    val heroUrl = item.backdropUrl.ifBlank { item.posterUrl }
    val heroReq = remember(heroUrl) {
        ImageRequest.Builder(context)
            .data(heroUrl)
            .size(960, 540)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isTv) 310.dp else 240.dp)
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AtlasColors.Surface)
    ) {
        AsyncImage(
            model = heroReq,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Left-to-right cinematic vignette on TV + bottom fade
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AtlasColors.Backdrop.copy(alpha = if (isTv) 0.92f else 0.65f),
                            AtlasColors.Backdrop.copy(alpha = if (isTv) 0.45f else 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AtlasColors.Backdrop.copy(alpha = 0.50f),
                            AtlasColors.Backdrop.copy(alpha = 0.97f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (isTv) 0.66f else 1f)
                .padding(if (isTv) 26.dp else 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = AtlasColors.Violet,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = mediaTypeLabel(item.type),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (item.year.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = item.year, color = AtlasColors.TextSecondary, fontSize = 13.sp)
                }
                if (item.rating > 0.1) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "★ ${String.format("%.1f", item.rating)}",
                        color = AtlasColors.AccentGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.title,
                color = Color.White,
                fontSize = if (isTv) 30.sp else 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.overview,
                    color = AtlasColors.TextSecondary,
                    fontSize = if (isTv) 14.sp else 13.sp,
                    maxLines = if (isTv) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPillButton(
                    text = "İzle",
                    icon = Icons.Default.PlayArrow,
                    primary = true,
                    onClick = onPlayClick,
                    modifier = if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester) else Modifier
                )
                TvPillButton(
                    text = "Detaylar",
                    icon = Icons.Default.Info,
                    primary = false,
                    onClick = onDetailsClick
                )
            }
        }
    }
}
