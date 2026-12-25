package app.atlas.tv.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.MediaItemSummary
import app.atlas.tv.data.MovieOfTheNightApi
import app.atlas.tv.data.MovieOfTheNightService
import app.atlas.tv.data.resolvePhoneSettingsUrl
import app.atlas.tv.ui.components.MediaCard
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.tvClickable
import app.atlas.tv.ui.i18n.Text
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import coil3.compose.AsyncImage

/**
 * "Yayın Servisleri": the website's Movie of the Night browser. Lists services, then a service's
 * movies with cursor paging. When the server has no API key, a QR code opens its web settings page
 * on the user's phone, where the key is entered.
 */
@Composable
fun StreamingServicesScreen(
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenDetails: (MediaItemSummary) -> Unit
) {
    val app = AtlasApp.instance
    val api = remember { MovieOfTheNightApi(app.repository) }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var keyMissing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var services by remember { mutableStateOf<List<MovieOfTheNightService>>(emptyList()) }
    var selected by remember { mutableStateOf<MovieOfTheNightService?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    var movies by remember { mutableStateOf<List<MediaItemSummary>>(emptyList()) }
    var nextCursor by remember { mutableStateOf("") }
    var moviesLoading by remember { mutableStateOf(false) }

    BackHandler(enabled = selected != null) { selected = null }

    LaunchedEffect(reloadKey) {
        loading = true
        errorMsg = null
        keyMissing = false
        try {
            if (!api.keyConfigured()) {
                keyMissing = true
            } else {
                services = api.services()
            }
        } catch (e: Exception) {
            if (api.isMissingKeyError(e)) keyMissing = true
            else errorMsg = e.message ?: "Servisler yüklenemedi"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selected?.id) {
        movies = emptyList()
        nextCursor = ""
        val service = selected ?: return@LaunchedEffect
        moviesLoading = true
        try {
            val page = api.movies(service.id)
            movies = page.items
            nextCursor = if (page.hasMore) page.nextCursor else ""
        } catch (e: Exception) {
            errorMsg = e.message ?: "Filmler yüklenemedi"
        } finally {
            moviesLoading = false
        }
    }

    fun loadMore() {
        val service = selected ?: return
        if (nextCursor.isEmpty() || moviesLoading) return
        scope.launch {
            moviesLoading = true
            try {
                val page = api.movies(service.id, nextCursor)
                movies = movies + page.items
                nextCursor = if (page.hasMore) page.nextCursor else ""
            } catch (e: Exception) {
                errorMsg = e.message ?: "Filmler yüklenemedi"
            } finally {
                moviesLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvPillButton(
                text = "Geri",
                onClick = { if (selected != null) selected = null else onBack() }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = selected?.name ?: "Yayın Servisleri",
                color = AtlasColors.TextPrimary,
                fontSize = if (isTv) 24.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AtlasColors.Accent)
            }

            keyMissing -> ApiKeyMissingPanel(
                onRetry = { reloadKey++ }
            )

            errorMsg != null && selected == null -> ErrorPanel(
                message = errorMsg.orEmpty(),
                onRetry = { reloadKey++ }
            )

            selected == null -> {
                if (services.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Bu bölge için servis bulunamadı.", color = AtlasColors.TextSecondary)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (isTv) 220.dp else 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
                    ) {
                        items(services, key = { it.id }) { service ->
                            ServiceCard(service = service, onClick = { selected = service })
                        }
                    }
                }
            }

            else -> {
                if (moviesLoading && movies.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AtlasColors.Accent)
                    }
                } else if (movies.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Bu serviste film bulunamadı.", color = AtlasColors.TextSecondary)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (isTv) 160.dp else 124.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(
                            items = movies,
                            key = { idx, item -> "$idx:${item.type}:${item.id}:${item.title}" },
                            contentType = { _, _ -> "media_card" }
                        ) { _, item ->
                            MediaCard(
                                item = item,
                                width = if (isTv) 158.dp else 128.dp,
                                // Items without a TMDB id have no detail page to open.
                                onClick = { if (item.id > 0) onOpenDetails(item) }
                            )
                        }
                    }
                    if (nextCursor.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TvPillButton(
                            text = if (moviesLoading) "Yükleniyor…" else "Daha fazla",
                            onClick = { loadMore() },
                            enabled = !moviesLoading,
                            primary = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(service: MovieOfTheNightService, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        shape = AtlasShapes.Card,
        color = AtlasColors.SurfaceVariant,
        border = if (focused) {
            BorderStroke(3.dp, AtlasColors.TextPrimary)
        } else {
            BorderStroke(1.dp, AtlasColors.TextPrimary.copy(alpha = 0.1f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            if (service.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = service.logoUrl,
                    contentDescription = service.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = 120.dp, height = 56.dp)
                        .clip(AtlasShapes.Control)
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = service.name,
                color = if (focused) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ApiKeyMissingPanel(onRetry: () -> Unit) {
    val app = AtlasApp.instance
    val phoneUrl by produceState<String?>(initialValue = null) {
        value = runCatching { resolvePhoneSettingsUrl(app.settings) }.getOrNull()
    }
    val qr by produceState<ImageBitmap?>(initialValue = null, key1 = phoneUrl) {
        val url = phoneUrl
        value = if (url == null) null else withContext(Dispatchers.Default) {
            runCatching { qrBitmap(url).asImageBitmap() }.getOrNull()
        }
    }

    Surface(
        shape = AtlasShapes.Card,
        color = AtlasColors.SurfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, AtlasColors.TextPrimary.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Movie of the Night API anahtarı gerekli",
                    color = AtlasColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Servis kataloğunu görmek için sunucuya bir API anahtarı kaydetmeniz gerekiyor. " +
                        "Telefonunuzla soldaki kodu okutun, açılan sayfada Ayarlar bölümündeki " +
                        "Movie of the Night API anahtarı alanına anahtarınızı girin.",
                    color = AtlasColors.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Movie of the Night Developers veya RapidAPI anahtarı kabul edilir. " +
                        "Anahtar sunucuda kaydedilir; güvenlik için ekranda gösterilmez.",
                    color = AtlasColors.TextSecondary,
                    fontSize = 13.sp
                )
                if (phoneUrl == null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Bu sunucuya telefondan erişilemiyor. Ayarlar bölümünde LAN erişimini açın " +
                            "veya harici sunucu adresini girin, sonra tekrar deneyin.",
                        color = AtlasColors.Accent,
                        fontSize = 13.sp
                    )
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = phoneUrl.orEmpty(),
                        color = AtlasColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                TvPillButton(
                    text = "Tekrar dene",
                    icon = Icons.Default.Refresh,
                    onClick = onRetry,
                    primary = true
                )
            }

            qr?.let { bitmap ->
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .background(androidx.compose.ui.graphics.Color.White, AtlasShapes.Control)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Ayarlar sayfası QR kodu",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorPanel(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = message, color = AtlasColors.TextSecondary, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(12.dp))
        TvPillButton(text = "Tekrar dene", icon = Icons.Default.Refresh, onClick = onRetry, primary = true)
    }
}

/** Encodes [content] as a black-on-white QR bitmap. */
private fun qrBitmap(content: String, size: Int = 480): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * size + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
