package com.evolo.app.ui.nav

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.evolo.app.ui.theme.EvoloSpacing
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.today.TodayScreen
import com.evolo.app.ui.plan.PlanScreen
import com.evolo.app.ui.reward.RewardScreen
import com.evolo.app.ui.settings.SettingsScreen
import com.evolo.app.ui.settings.BatteryGuideScreen
import com.evolo.app.ui.interview.InterviewScreen
import com.evolo.app.ui.stats.StatsScreen
import com.evolo.app.ui.review.ReviewScreen

private val tabs = listOf(
    AppTab("today", R.string.tab_today, Icons.Outlined.Today, Icons.Outlined.Today),
    AppTab("plan", R.string.tab_plan, Icons.AutoMirrored.Outlined.ViewList, Icons.AutoMirrored.Outlined.ViewList),
    AppTab("reward", R.string.tab_reward, Icons.Outlined.CardGiftcard, Icons.Outlined.CardGiftcard),
    AppTab("stats", R.string.tab_stats, Icons.Outlined.BarChart, Icons.Outlined.BarChart),
    AppTab("settings", R.string.tab_settings, Icons.Outlined.Tune, Icons.Outlined.Tune),
)

@Composable
fun EvoloNavigation() {
    val navController = rememberNavController()
    val secondaryPageOffset = with(LocalDensity.current) { 24.dp.roundToPx() }
    val motionEnabled = LocalMotionEnabled.current
    val fadeAnimation = if (motionEnabled) Motion.Fade else snap()
    val pageMovement = if (motionEnabled) Motion.Gentle else snap()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: tabs.first().route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = EvoloTheme.colors.background,
        bottomBar = {
            if (tabs.any { it.route == currentRoute }) {
                EvoloBottomBar(currentRoute) { route -> navController.navigateToTab(route) }
            }
        },
    ) { innerPadding ->
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        NavHost(
            navController = navController,
            startDestination = tabs.first().route,
            modifier = Modifier.fillMaxSize().padding(bottom = if (imeVisible) 0.dp else innerPadding.calculateBottomPadding()),
            enterTransition = {
                fadeIn(fadeAnimation) + slideInVertically(
                    initialOffsetY = { 12 },
                    animationSpec = pageMovement,
                )
            },
            exitTransition = { fadeOut(fadeAnimation) },
            popEnterTransition = {
                fadeIn(fadeAnimation) + slideInVertically(
                    initialOffsetY = { 12 },
                    animationSpec = pageMovement,
                )
            },
            popExitTransition = { fadeOut(fadeAnimation) },
        ) {
            tabs.forEach { tab ->
                composable(tab.route) {
                    when (tab.route) {
                        "today" -> TodayScreen(
                            onOpenPlan = { navController.navigateToTab("plan") },
                            onOpenReview = { weekStart -> navController.navigate("review/$weekStart") },
                            onOpenInterview = { taskId -> navController.navigate("interview/$taskId") },
                            onOpenSettings = { navController.navigateToTab("settings") },
                        )
                        "plan" -> PlanScreen(onStartInterview = { navController.navigate("interview/0") })
                        "reward" -> RewardScreen()
                        "stats" -> StatsScreen(onOpenReview = { weekStart -> navController.navigate("review/$weekStart") })
                        "settings" -> SettingsScreen(onOpenBatteryGuide = { navController.navigate("battery-guide") })
                        else -> ShellScreen(title = stringResource(tab.label))
                    }
                }
            }
            composable(
                route = "interview/{lowValleyTaskId}",
                arguments = listOf(navArgument("lowValleyTaskId") { type = NavType.StringType }),
                enterTransition = {
                    fadeIn(fadeAnimation) + slideInVertically(
                        initialOffsetY = { secondaryPageOffset },
                        animationSpec = pageMovement,
                    )
                },
                exitTransition = { fadeOut(fadeAnimation) },
                popEnterTransition = {
                    fadeIn(fadeAnimation) + slideInVertically(
                        initialOffsetY = { secondaryPageOffset },
                        animationSpec = pageMovement,
                    )
                },
                popExitTransition = {
                    fadeOut(fadeAnimation) + slideOutVertically(
                        targetOffsetY = { secondaryPageOffset },
                        animationSpec = pageMovement,
                    )
                },
            ) {
                InterviewScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                )
            }
            composable(
                route = "review/{weekStart}",
                arguments = listOf(navArgument("weekStart") { type = NavType.StringType }),
            ) {
                ReviewScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") },
                )
            }
            composable("battery-guide") {
                BatteryGuideScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun EvoloBottomBar(
    currentRoute: String,
    onTabSelected: (String) -> Unit,
) {
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(EvoloSpacing.section * 2)
            .background(EvoloTheme.colors.background),
    ) {
        val tabWidth = maxWidth / tabs.size
        val indicatorX by animateDpAsState(
            targetValue = (tabWidth - EvoloSpacing.section * 1.75f) / 2 + tabWidth * selectedIndex,
            animationSpec = if (LocalMotionEnabled.current) Motion.Standard else snap(),
            label = "selectedTabIndicator",
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorX, y = EvoloSpacing.lg)
                .size(width = EvoloSpacing.section * 1.75f, height = EvoloSpacing.xxl + EvoloSpacing.sm)
                .background(EvoloTheme.colors.ink, CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val label = stringResource(tab.label)
                val iconTint by animateColorAsState(
                    targetValue = if (selected) EvoloTheme.colors.background else EvoloTheme.colors.inkSecondary,
                    animationSpec = if (LocalMotionEnabled.current) Motion.fadeSpec() else snap(),
                    label = "tabIconTint",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = label
                            this.selected = selected
                        }
                        .pressScale(role = Role.Tab) { onTabSelected(tab.route) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = null,
                        tint = iconTint,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShellScreen(title: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = EvoloSpacing.xl, vertical = EvoloSpacing.xxl),
    ) {
        Text(text = title, style = EvoloTheme.typography.title)
        Spacer(modifier = Modifier.weight(1f))
    }
}

private data class AppTab(
    val route: String,
    val label: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)
