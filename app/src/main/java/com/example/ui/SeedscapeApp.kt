package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.explore.ExploreScreen
import com.example.ui.library.LibraryScreen
import com.example.ui.scripts.ScriptEditorScreen
import com.example.ui.scripts.ScriptsManagerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.theme.SeedscapeTheme
import com.example.ui.viewmodel.SeedscapeViewModel
import kotlinx.coroutines.flow.collectLatest

object SeedscapeRoutes {
    const val EXPLORE = "explore"
    const val LIBRARY = "library"
    const val SCRIPTS = "scripts"
    const val SETTINGS = "settings"
    const val STUDIO = "studio"
    const val SCRIPT_EDITOR = "script_editor"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryDestinations = listOf(
    NavDestination(SeedscapeRoutes.EXPLORE, "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    NavDestination(SeedscapeRoutes.LIBRARY, "Library", Icons.Rounded.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
    NavDestination(SeedscapeRoutes.SCRIPTS, "Scripts", Icons.Rounded.Code, Icons.Outlined.Code),
    NavDestination(SeedscapeRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
fun SeedscapeApp(viewModel: SeedscapeViewModel = viewModel()) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var openAiOnScriptsNext by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: SeedscapeRoutes.EXPLORE
    val showPrimaryNav = currentRoute in setOf(
        SeedscapeRoutes.EXPLORE,
        SeedscapeRoutes.LIBRARY,
        SeedscapeRoutes.SCRIPTS,
        SeedscapeRoutes.SETTINGS
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    SeedscapeTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showPrimaryNav && !useNavRail) {
                        NavigationBar {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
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
                    if (showPrimaryNav && useNavRail) {
                        NavigationRail {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = SeedscapeRoutes.EXPLORE
                        ) {
                            composable(SeedscapeRoutes.EXPLORE) {
                                ExploreScreen(
                                    viewModel = viewModel,
                                    onOpenStyle = { script ->
                                        viewModel.openStyleInStudio(script)
                                        navController.navigate(SeedscapeRoutes.STUDIO)
                                    },
                                    onOpenAiGenerator = {
                                        openAiOnScriptsNext = true
                                        navigateTopLevel(SeedscapeRoutes.SCRIPTS)
                                    }
                                )
                            }

                            composable(SeedscapeRoutes.LIBRARY) {
                                LibraryScreen(
                                    viewModel = viewModel,
                                    onOpenStudio = { navController.navigate(SeedscapeRoutes.STUDIO) },
                                    onOpenStyle = { script ->
                                        viewModel.openStyleInStudio(script)
                                        navController.navigate(SeedscapeRoutes.STUDIO)
                                    }
                                )
                            }

                            composable(SeedscapeRoutes.SCRIPTS) {
                                val openAiNow = openAiOnScriptsNext
                                LaunchedEffect(openAiNow) {
                                    if (openAiNow) openAiOnScriptsNext = false
                                }
                                ScriptsManagerScreen(
                                    viewModel = viewModel,
                                    onOpenEditor = { navController.navigate(SeedscapeRoutes.SCRIPT_EDITOR) },
                                    onOpenStyleInStudio = { script ->
                                        viewModel.openStyleInStudio(script)
                                        navController.navigate(SeedscapeRoutes.STUDIO)
                                    },
                                    openAiDialogInitially = openAiNow
                                )
                            }

                            composable(SeedscapeRoutes.SETTINGS) {
                                SettingsScreen(viewModel = viewModel)
                            }

                            composable(SeedscapeRoutes.STUDIO) {
                                StudioScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenInEditor = { navController.navigate(SeedscapeRoutes.SCRIPT_EDITOR) }
                                )
                            }

                            composable(SeedscapeRoutes.SCRIPT_EDITOR) {
                                ScriptEditorScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onInstalledOpenStudio = { installed ->
                                        viewModel.openStyleInStudio(installed)
                                        navController.navigate(SeedscapeRoutes.STUDIO) {
                                            popUpTo(SeedscapeRoutes.SCRIPT_EDITOR) { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
