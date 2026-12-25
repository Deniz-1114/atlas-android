package app.atlas.tv

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import app.atlas.tv.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.ui.i18n.AppLanguageProvider
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.ui.screens.CatalogScreen
import app.atlas.tv.ui.screens.DetailScreen
import app.atlas.tv.ui.screens.HomeScreen
import app.atlas.tv.ui.screens.LibraryScreen
import app.atlas.tv.ui.screens.LiveTvScreen
import app.atlas.tv.ui.screens.PlayerScreen
import app.atlas.tv.ui.screens.SearchScreen
import app.atlas.tv.ui.screens.StreamingServicesScreen
import app.atlas.tv.ui.screens.SettingsScreen
import app.atlas.tv.ui.screens.ServerConsoleScreen
import app.atlas.tv.ui.screens.RemoteServerToolsScreen
import app.atlas.tv.ui.screens.RadioScreen
import app.atlas.tv.ui.components.tvClickable
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import app.atlas.tv.ui.theme.AtlasTheme
import app.atlas.tv.ui.theme.isTvDevice
import kotlinx.coroutines.launch

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private data class DeepLinkTarget(
    val type: String,
    val id: Int,
    val season: Int = 0,
    val episode: Int = 0
)

private val TopTabs = listOf(
    NavTab("home", "Ana Sayfa", Icons.Default.Home),
    NavTab("search", "Ara", Icons.Default.Search),
    NavTab("live", "Canlı TV", Icons.Default.LiveTv),
    NavTab("radio", "Radyo", Icons.Default.Radio),
    NavTab("library", "Kitaplık", Icons.Default.Bookmarks),
    NavTab("settings", "Ayarlar", Icons.Default.Settings)
)

class MainActivity : ComponentActivity() {

    private var isInPipMode by mutableStateOf(false)
    private var canAutoEnterPip = false
    private var deepLinkTarget by mutableStateOf<DeepLinkTarget?>(null)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private fun extractDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "atlas" && data.host == "open") {
            val type = data.getQueryParameter("type")?.ifBlank { "movie" } ?: "movie"
            val id = data.getQueryParameter("id")?.toIntOrNull() ?: 0
            val season = data.getQueryParameter("season")?.toIntOrNull() ?: 0
            val episode = data.getQueryParameter("episode")?.toIntOrNull() ?: 0
            if (id > 0) {
                deepLinkTarget = DeepLinkTarget(type, id, season, episode)
            }
        }
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isTvDevice(this)) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractDeepLink(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val appearance by AtlasApp.instance.settings.settingsFlow.collectAsState(initial = AtlasSettings())
            AtlasTheme(themeMode = appearance.themeMode, colorPalette = appearance.colorPalette) {
                AppLanguageProvider(appearance.appLanguage) {
                    AtlasRootApp(
                        isInPipMode = isInPipMode,
                        deepLinkTarget = deepLinkTarget,
                        onConsumeDeepLink = { deepLinkTarget = null },
                        onEnterPip = { enterPipSafely() },
                        onCanAutoPipChanged = { allowed -> canAutoEnterPip = allowed },
                        onPlayerModeChanged = { inPlayer, isTv ->
                            val controller = WindowCompat.getInsetsController(window, window.decorView)
                            if (inPlayer) {
                                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                controller.hide(WindowInsetsCompat.Type.systemBars())
                                if (!isTv) {
                                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            } else {
                                canAutoEnterPip = false
                                controller.show(WindowInsetsCompat.Type.systemBars())
                                if (!isTv) {
                                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canAutoEnterPip && !isInPipMode) {
            enterPipSafely()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }
}

@Composable
private fun AtlasRootApp(
    isInPipMode: Boolean,
    deepLinkTarget: DeepLinkTarget?,
    onConsumeDeepLink: () -> Unit,
    onEnterPip: () -> Unit,
    onCanAutoPipChanged: (Boolean) -> Unit,
    onPlayerModeChanged: (Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isTv = remember { isTvDevice(context) }
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"

    var pendingPlayback by remember { mutableStateOf<PlaybackArgs?>(null) }
    var pendingLiveQueue by remember { mutableStateOf<List<PlaybackArgs>>(emptyList()) }
    val isTopTab = TopTabs.any { it.route == currentRoute }
    val isPlayer = currentRoute == "player"

    LaunchedEffect(isPlayer) {
        onPlayerModeChanged(isPlayer, isTv)
    }

    LaunchedEffect(deepLinkTarget) {
        val target = deepLinkTarget ?: return@LaunchedEffect
        val detailRoute = buildString {
            append("detail/${target.type}/${target.id}")
            if (target.season > 0 && target.episode > 0) append("?season=${target.season}&episode=${target.episode}")
        }
        navController.navigate(detailRoute)
        onConsumeDeepLink()
    }

    fun openDetails(type: String, id: Int) {
        navController.navigate("detail/$type/$id")
    }

    fun openCatalog(title: String, category: String, mediaType: String, genreId: Int) {
        val params = buildList {
            add("title=${Uri.encode(title.ifBlank { "Keşfet" })}")
            if (category.isNotBlank()) add("category=${Uri.encode(category)}")
            if (mediaType.isNotBlank()) add("type=${Uri.encode(mediaType)}")
            if (genreId > 0) add("genreId=$genreId")
        }.joinToString("&")
        navController.navigate("catalog/discover?$params")
    }

    fun openPerson(personId: Int, name: String) {
        val params = "title=${Uri.encode(name.ifBlank { "Oyuncu" })}&personId=$personId"
        navController.navigate("catalog/person?$params")
    }

    fun startPlayback(args: PlaybackArgs, queue: List<PlaybackArgs> = emptyList()) {
        pendingPlayback = args
        pendingLiveQueue = if (args.isLive) queue else emptyList()
        navController.navigate("player")
    }

    fun selectTab(route: String) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (isTv) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(AtlasColors.Background)
        ) {
            if (!isPlayer) {
                TvSideRail(
                    currentRoute = currentRoute,
                    onSelectTab = ::selectTab
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                AtlasNavHost(
                    navController = navController,
                    isTv = true,
                    isInPipMode = isInPipMode,
                    pendingPlayback = pendingPlayback,
                    pendingLiveQueue = pendingLiveQueue,
                    onOpenDetails = { openDetails(it.type, it.id) },
                    onOpenCatalog = ::openCatalog,
                    onOpenPerson = ::openPerson,
                    onPlayNow = { args -> startPlayback(args) },
                    onPlayLive = { args, queue -> startPlayback(args, queue) },
                    onOpenSettings = { selectTab("settings") },
                    onEnterPip = onEnterPip,
                    onCanAutoPipChanged = onCanAutoPipChanged
                )
            }
        }
    } else {
        Scaffold(
            containerColor = AtlasColors.Background,
            bottomBar = {
                if (isTopTab && !isInPipMode) {
                    NavigationBar(
                        containerColor = AtlasColors.Surface,
                        contentColor = AtlasColors.TextPrimary
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AtlasColors.Accent,
                                    selectedTextColor = AtlasColors.TextPrimary,
                                    unselectedIconColor = AtlasColors.TextSecondary,
                                    unselectedTextColor = AtlasColors.TextSecondary,
                                    indicatorColor = AtlasColors.SurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .let { m -> if (isPlayer || isInPipMode) m else m.padding(innerPadding) }
            ) {
                AtlasNavHost(
                    navController = navController,
                    isTv = false,
                    isInPipMode = isInPipMode,
                    pendingPlayback = pendingPlayback,
                    pendingLiveQueue = pendingLiveQueue,
                    onOpenDetails = { openDetails(it.type, it.id) },
                    onOpenCatalog = ::openCatalog,
                    onOpenPerson = ::openPerson,
                    onPlayNow = { args -> startPlayback(args) },
                    onPlayLive = { args, queue -> startPlayback(args, queue) },
                    onOpenSettings = { selectTab("settings") },
                    onEnterPip = onEnterPip,
                    onCanAutoPipChanged = onCanAutoPipChanged
                )
            }
        }
    }
}

@Composable
private fun TvSideRail(
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    // Floating, compact pill rail like the Atlas website: a rounded glass capsule that sits inset
    // from the screen edge. Each item stacks icon over label. Active = accent icon + raised pill,
    // focused = bright ring that stays readable from across the room.
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .safeDrawingPadding()
            .padding(start = 14.dp, top = 16.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(104.dp)
                .clip(RoundedCornerShape(44.dp))
                .background(AtlasColors.Surface.copy(alpha = 0.94f))
                .border(1.dp, AtlasColors.TextPrimary.copy(alpha = 0.10f), RoundedCornerShape(44.dp))
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.atlas_logo),
                contentDescription = "Atlas",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .size(26.dp)
            )

            TopTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                var focused by remember { mutableStateOf(false) }

                Surface(
                    shape = AtlasShapes.Pill,
                    color = when {
                        focused -> AtlasColors.TextPrimary.copy(alpha = 0.14f)
                        selected -> AtlasColors.SurfaceVariant
                        else -> Color.Transparent
                    },
                    border = when {
                        focused -> BorderStroke(3.dp, AtlasColors.TextPrimary)
                        selected -> BorderStroke(1.dp, AtlasColors.TextPrimary.copy(alpha = 0.5f))
                        else -> null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .tvClickable { onSelectTab(tab.route) }
                        .focusable()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) AtlasColors.Accent else AtlasColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            color = if (selected || focused) AtlasColors.TextPrimary else AtlasColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtlasNavHost(
    navController: androidx.navigation.NavHostController,
    isTv: Boolean,
    isInPipMode: Boolean,
    pendingPlayback: PlaybackArgs?,
    pendingLiveQueue: List<PlaybackArgs>,
    onOpenDetails: (app.atlas.tv.data.MediaItemSummary) -> Unit,
    onOpenCatalog: (title: String, category: String, mediaType: String, genreId: Int) -> Unit,
    onOpenPerson: (personId: Int, name: String) -> Unit,
    onPlayNow: (PlaybackArgs) -> Unit,
    onPlayLive: (PlaybackArgs, List<PlaybackArgs>) -> Unit,
    onOpenSettings: () -> Unit,
    onEnterPip: () -> Unit,
    onCanAutoPipChanged: (Boolean) -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = "home",
        enterTransition = { fadeIn(tween(110)) },
        exitTransition = { fadeOut(tween(80)) },
        popEnterTransition = { fadeIn(tween(110)) },
        popExitTransition = { fadeOut(tween(80)) }
    ) {
        composable("home") {
            HomeScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails,
                onPlayNow = onPlayNow,
                onOpenSettings = onOpenSettings,
                onOpenCatalog = onOpenCatalog
            )
        }
        composable("search") {
            SearchScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails,
                onOpenStreamingServices = { navController.navigate("streaming") }
            )
        }
        composable("streaming") {
            StreamingServicesScreen(
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenDetails = onOpenDetails
            )
        }
        composable("live") {
            LiveTvScreen(
                isTv = isTv,
                onPlayChannel = onPlayLive
            )
        }
        composable("radio") {
            RadioScreen(isTv = isTv)
        }
        composable("library") {
            LibraryScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails,
                onPlayOffline = onPlayNow
            )
        }
        composable("settings") {
            SettingsScreen(
                isTv = isTv,
                onOpenServerConsole = { navController.navigate("server-console") },
                onOpenRemoteServerTools = { navController.navigate("server-tools") }
            )
        }
        composable("server-console") {
            ServerConsoleScreen(onBack = { navController.popBackStack() })
        }
        composable("server-tools") {
            RemoteServerToolsScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = "catalog/{mode}?title={title}&category={category}&type={type}&genreId={genreId}&personId={personId}",
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType; defaultValue = "Keşfet" },
                navArgument("category") { type = NavType.StringType; defaultValue = "" },
                navArgument("type") { type = NavType.StringType; defaultValue = "" },
                navArgument("genreId") { type = NavType.IntType; defaultValue = 0 },
                navArgument("personId") { type = NavType.IntType; defaultValue = 0 }
            )
        ) { entry ->
            val mode = entry.arguments?.getString("mode") ?: "discover"
            val title = entry.arguments?.getString("title") ?: "Keşfet"
            val category = entry.arguments?.getString("category") ?: ""
            val type = entry.arguments?.getString("type") ?: ""
            val genreId = entry.arguments?.getInt("genreId") ?: 0
            val personId = entry.arguments?.getInt("personId") ?: 0
            CatalogScreen(
                mode = mode,
                title = title,
                category = category,
                initialMediaType = type,
                genreId = genreId,
                personId = personId,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenDetails = onOpenDetails
            )
        }
        composable(
            route = "detail/{type}/{id}?season={season}&episode={episode}",
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("id") { type = NavType.IntType },
                navArgument("season") { type = NavType.IntType; defaultValue = 0 },
                navArgument("episode") { type = NavType.IntType; defaultValue = 0 }
            )
        ) { entry ->
            val type = entry.arguments?.getString("type") ?: "movie"
            val id = entry.arguments?.getInt("id") ?: 0
            val requestedSeason = entry.arguments?.getInt("season") ?: 0
            val requestedEpisode = entry.arguments?.getInt("episode") ?: 0
            DetailScreen(
                mediaType = type,
                tmdbId = id,
                requestedSeason = requestedSeason,
                requestedEpisode = requestedEpisode,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenDetails = onOpenDetails,
                onPlay = onPlayNow,
                onOpenPerson = onOpenPerson
            )
        }
        composable("player") {
            val args = pendingPlayback
            if (args != null) {
                PlayerScreen(
                    initialArgs = args,
                    liveChannelQueue = pendingLiveQueue,
                    isTv = isTv,
                    isInPipMode = isInPipMode,
                    onEnterPip = onEnterPip,
                    onPlaybackStateForPip = { playing -> onCanAutoPipChanged(!isTv && playing) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
