package com.myai.uvs.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.myai.uvs.UvsApp
import com.myai.uvs.ui.glossary.GlossaryScreen
import com.myai.uvs.ui.history.HistoryScreen
import com.myai.uvs.ui.history.HistoryViewModel
import com.myai.uvs.ui.settings.SettingsScreen
import com.myai.uvs.ui.settings.SettingsViewModel
import com.myai.uvs.ui.workbench.WorkbenchScreen
import com.myai.uvs.ui.workbench.WorkbenchViewModel

object Routes {
    const val WORKBENCH = "workbench"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val GLOSSARY = "glossary"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab(Routes.WORKBENCH, "工作台", Icons.Outlined.Home),
    Tab(Routes.HISTORY, "历史", Icons.Outlined.History),
    Tab(Routes.SETTINGS, "设置", Icons.Outlined.Settings),
)

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as UvsApp).container }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.WORKBENCH
    val showBar = TABS.any { it.route == route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        TABS.forEach { tab ->
                            NavigationBarItem(
                                modifier = Modifier.testTag("tab-${tab.route}"),
                                selected = route == tab.route,
                                onClick = {
                                    if (route != tab.route) {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.WORKBENCH,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.WORKBENCH) {
                val vm: WorkbenchViewModel = viewModel(factory = WorkbenchViewModel.factory(container))
                WorkbenchScreen(vm = vm, onOpenGlossary = { nav.navigate(Routes.GLOSSARY) })
            }
            composable(Routes.HISTORY) {
                val vm: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(container))
                HistoryScreen(
                    vm = vm,
                    onOpenProject = {
                        nav.navigate(Routes.WORKBENCH) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenGlossary = { nav.navigate(Routes.GLOSSARY) },
                )
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
                SettingsScreen(vm)
            }
            composable(Routes.GLOSSARY) {
                GlossaryScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
