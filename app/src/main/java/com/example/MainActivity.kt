package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.CreatorViewModel
import com.example.ui.navigation.NavRoutes
import com.example.ui.screens.AccountManagerScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApprovalCenterScreen
import com.example.ui.screens.AutoPilotScreen
import com.example.ui.screens.ContentGeneratorScreen
import com.example.ui.screens.CreateHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FacebookStudioScreen
import com.example.ui.screens.InstagramStudioScreen
import com.example.ui.screens.OneClickVideoScreen
import com.example.ui.screens.PhotoCreatorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.YouTubeStudioScreen
import com.example.ui.theme.AISocialCreatorTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBg
import com.example.ui.theme.VoidSurface
import com.example.ui.theme.VoidSurfaceHigh

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(NavRoutes.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Home, Icons.Outlined.Home, "nav_dashboard"),
    TopLevelDestination(NavRoutes.CREATE_HUB, R.string.nav_create, Icons.Filled.AddBox, Icons.Outlined.AddBox, "nav_create"),
    TopLevelDestination(NavRoutes.AI_CHAT, R.string.nav_chat, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_chat"),
    TopLevelDestination(NavRoutes.APPROVAL_CENTER, R.string.nav_queue, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle, "nav_queue"),
    TopLevelDestination(NavRoutes.ANALYTICS, R.string.nav_analytics, Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_analytics")
)

class MainActivity : ComponentActivity() {

    private val viewModel: CreatorViewModel by viewModels {
        CreatorViewModel.Factory(applicationContext, (application as CreatorApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            AISocialCreatorTheme {
                AISocialCreatorRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        viewModel.handleOAuthRedirectUri(data)
    }
}

@Composable
private fun AISocialCreatorRoot(viewModel: CreatorViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.DASHBOARD

    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val toastMessage by viewModel.statusToast.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val showTopLevelNav = currentRoute in topLevelDestinations.map { it.route }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = VoidBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = VoidSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                modifier = Modifier.testTag(dest.tag),
                                icon = {
                                    NavIconWithOptionalBadge(
                                        dest = dest,
                                        selected = selected,
                                        pendingCount = summary.pendingApprovals
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = VoidSurfaceHigh,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = VoidSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    NavIconWithOptionalBadge(
                                        dest = dest,
                                        selected = selected,
                                        pendingCount = summary.pendingApprovals
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.DASHBOARD
                    ) {
                        composable(NavRoutes.DASHBOARD) {
                            DashboardScreen(
                                summary = summary,
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(NavRoutes.CREATE_HUB) {
                            CreateHubScreen(
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(NavRoutes.ONE_CLICK_VIDEO) {
                            OneClickVideoScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.VIDEO_EDITOR) {
                            VideoEditorScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.PHOTO_CREATOR) {
                            PhotoCreatorScreen(
                                viewModel = viewModel,
                                isThumbnailMode = false,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.THUMBNAIL_CREATOR) {
                            PhotoCreatorScreen(
                                viewModel = viewModel,
                                isThumbnailMode = true,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(
                            route = "content_generator/{kind}",
                            arguments = listOf(navArgument("kind") { type = NavType.StringType })
                        ) { entry ->
                            val kind = entry.arguments?.getString("kind") ?: "CAPTION"
                            ContentGeneratorScreen(
                                viewModel = viewModel,
                                initialKindName = kind,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.VOICE_STUDIO) {
                            VoiceStudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(NavRoutes.AUTO_PILOT) {
                            AutoPilotScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.APPROVAL_CENTER) {
                            ApprovalCenterScreen(
                                viewModel = viewModel,
                                onBack = null,
                                onOpenYouTube = { navController.navigate(NavRoutes.YOUTUBE_STUDIO) },
                                onOpenGenerator = { navController.navigate(NavRoutes.CAPTION_GENERATOR) }
                            )
                        }
                        composable(NavRoutes.FACEBOOK_STUDIO) {
                            FacebookStudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.INSTAGRAM_STUDIO) {
                            InstagramStudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.YOUTUBE_STUDIO) {
                            YouTubeStudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenApprovalCenter = { navController.navigate(NavRoutes.APPROVAL_CENTER) }
                            )
                        }
                        composable(NavRoutes.AI_CHAT) {
                            AiChatScreen(
                                viewModel = viewModel,
                                onBack = null,
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(NavRoutes.ACCOUNT_MANAGER) {
                            AccountManagerScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(NavRoutes.ANALYTICS) {
                            AnalyticsScreen(
                                viewModel = viewModel,
                                onBack = null
                            )
                        }
                        composable(NavRoutes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIconWithOptionalBadge(
    dest: TopLevelDestination,
    selected: Boolean,
    pendingCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == NavRoutes.APPROVAL_CENTER && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = NeonViolet) {
                    Text(pendingCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(icon, contentDescription = stringResource(dest.labelRes))
    }
}
