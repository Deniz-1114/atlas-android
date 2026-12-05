package app.atlas.tv

import android.Manifest
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.atlas.tv.data.PlaybackArgs
import app.atlas.tv.data.ServerMode
import app.atlas.tv.service.AtlasServerService
import app.atlas.tv.ui.screens.DetailScreen
import app.atlas.tv.ui.screens.HomeScreen
import app.atlas.tv.ui.screens.LibraryScreen
import app.atlas.tv.ui.screens.LiveTvScreen
import app.atlas.tv.ui.screens.PlayerScreen
import app.atlas.tv.ui.screens.SearchScreen
import app.atlas.tv.ui.screens.SettingsScreen
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasTheme
import app.atlas.tv.ui.theme.isTvDevice
import kotlinx.coroutines.launch

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val TopTabs = listOf(
    NavTab("home", "Ana Sayfa", Icons.Default.Home),
    NavTab("search", "Ara", Icons.Default.Search),
    NavTab("live", "Canlı TV", Icons.Default.LiveTv),
    NavTab("library", "Kitaplık", Icons.Default.Bookmarks),
    NavTab("settings", "Ayarlar", Icons.Default.Settings)
)

class MainActivity : ComponentActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        lifecycleScope.launch {
            val s = AtlasApp.instance.settings.getSettings()
            if (s.serverMode == ServerMode.ON_DEVICE) {
                AtlasServerService.start(applicationContext, s.bindLan, s.localPort)
            }
        }

        setContent {
            AtlasTheme {
                AtlasRootApp(
                    onPlayerModeChanged = { inPlayer, isTv ->
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        if (inPlayer) {
                            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                            if (!isTv) {
                                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        } else {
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

@Composable
private fun AtlasRootApp(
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

    fun openDetails(type: String, id: Int) {
        navController.navigate("detail/$type/$id")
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
                    pendingPlayback = pendingPlayback,
                    pendingLiveQueue = pendingLiveQueue,
                    onOpenDetails = { openDetails(it.type, it.id) },
                    onPlayNow = { args -> startPlayback(args) },
                    onPlayLive = { args, queue -> startPlayback(args, queue) },
                    onOpenSettings = { selectTab("settings") }
                )
            }
        }
    } else {
        Scaffold(
            containerColor = AtlasColors.Background,
            bottomBar = {
                if (isTopTab) {
                    NavigationBar(
                        containerColor = AtlasColors.Surface,
                        contentColor = Color.White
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
                                    selectedTextColor = AtlasColors.Accent,
                                    unselectedIconColor = AtlasColors.TextSecondary,
                                    unselectedTextColor = AtlasColors.TextSecondary,
                                    indicatorColor = AtlasColors.Accent.copy(alpha = 0.16f)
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
                    .let { m -> if (isPlayer) m else m.padding(innerPadding) }
            ) {
                AtlasNavHost(
                    navController = navController,
                    isTv = false,
                    pendingPlayback = pendingPlayback,
                    pendingLiveQueue = pendingLiveQueue,
                    onOpenDetails = { openDetails(it.type, it.id) },
                    onPlayNow = { args -> startPlayback(args) },
                    onPlayLive = { args, queue -> startPlayback(args, queue) },
                    onOpenSettings = { selectTab("settings") }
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
    var railHasFocus by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) 206.dp else 74.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "railWidth"
    )

    Column(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(AtlasColors.Surface)
            .onFocusChanged { railHasFocus = it.hasFocus }
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (railHasFocus) Arrangement.Start else Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.atlas_logo),
                contentDescription = "Atlas",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(30.dp)
            )
            AnimatedVisibility(
                visible = railHasFocus,
                enter = fadeIn(tween(150)) + slideInHorizontally(tween(180)) { -12 },
                exit = fadeOut(tween(110))
            ) {
                Row {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ATLAS",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        TopTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            var focused by remember { mutableStateOf(false) }
            val itemScale by animateFloatAsState(
                targetValue = if (focused) 1.04f else 1f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                label = "railItemScale"
            )
            val itemBg by animateColorAsState(
                targetValue = when {
                    focused -> AtlasColors.Accent.copy(alpha = 0.28f)
                    selected -> AtlasColors.Accent.copy(alpha = 0.16f)
                    else -> Color.Transparent
                },
                animationSpec = tween(140),
                label = "railItemBg"
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = itemBg,
                border = when {
                    focused -> BorderStroke(2.dp, AtlasColors.Accent)
                    selected -> BorderStroke(1.dp, AtlasColors.Accent.copy(alpha = 0.50f))
                    else -> null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = itemScale
                        scaleY = itemScale
                    }
                    .onFocusChanged { focused = it.isFocused }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tab.route) }
                    .focusable()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (railHasFocus) Arrangement.Start else Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (focused) AtlasColors.Accent else if (selected) Color.White else AtlasColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    AnimatedVisibility(
                        visible = railHasFocus,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(100))
                    ) {
                        Row {
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tab.label,
                                color = if (selected || focused) Color.White else AtlasColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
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
    pendingPlayback: PlaybackArgs?,
    pendingLiveQueue: List<PlaybackArgs>,
    onOpenDetails: (app.atlas.tv.data.MediaItemSummary) -> Unit,
    onPlayNow: (PlaybackArgs) -> Unit,
    onPlayLive: (PlaybackArgs, List<PlaybackArgs>) -> Unit,
    onOpenSettings: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = "home",
        enterTransition = { fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180)) },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(180)) },
        popExitTransition = { fadeOut(tween(140)) }
    ) {
        composable("home") {
            HomeScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails,
                onPlayNow = onPlayNow,
                onOpenSettings = onOpenSettings
            )
        }
        composable("search") {
            SearchScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails
            )
        }
        composable("live") {
            LiveTvScreen(
                isTv = isTv,
                onPlayChannel = onPlayLive
            )
        }
        composable("library") {
            LibraryScreen(
                isTv = isTv,
                onOpenDetails = onOpenDetails
            )
        }
        composable("settings") {
            SettingsScreen(isTv = isTv)
        }
        composable(
            route = "detail/{type}/{id}",
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("id") { type = NavType.IntType }
            )
        ) { entry ->
            val type = entry.arguments?.getString("type") ?: "movie"
            val id = entry.arguments?.getInt("id") ?: 0
            DetailScreen(
                mediaType = type,
                tmdbId = id,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenDetails = onOpenDetails,
                onPlay = onPlayNow
            )
        }
        composable("player") {
            val args = pendingPlayback
            if (args != null) {
                PlayerScreen(
                    initialArgs = args,
                    liveChannelQueue = pendingLiveQueue,
                    isTv = isTv,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
