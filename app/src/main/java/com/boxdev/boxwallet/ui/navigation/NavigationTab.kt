@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.navigation

import com.boxdev.boxwallet.ui.components.FabMenuScrim
import com.boxdev.boxwallet.ui.components.FabAction
import com.boxdev.boxwallet.ui.components.ActionFabMenu
import com.boxdev.boxwallet.ui.components.rememberHideOnScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.analytics.AnalyticsHelper
import com.boxdev.boxwallet.ui.theme.BoxTheme
import com.boxdev.boxwallet.ui.theme.NavKind

/**
 * App shell. Compact windows (phones, folded foldables) get a short navigation bar and a FAB menu;
 * wider windows (unfolded foldables, tablets) get a wide navigation rail whose header holds the
 * "New" action, and the rail hides on secondary destinations (settings, details, search).
 */
@Composable
fun NavigationTab(
    analyticsHelper: AnalyticsHelper,
    modifier: Modifier = Modifier,
    /** Main currency to open the change screen for right away (after an onboarding restore). */
    pendingCurrencyChange: String? = null,
    onPendingCurrencyChangeOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    LaunchedEffect(pendingCurrencyChange) {
        pendingCurrencyChange?.let {
            navController.currentBackStackEntryFlow.first() // The graph is set.
            navController.navigate(NavRoutes.MainCurrencyChange.createRoute(it))
            onPendingCurrencyChangeOpened()
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val layout = BoxTheme.layout
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainer

    val selectedTab = Destination.entries.firstOrNull { d ->
        navBackStackEntry?.destination?.hierarchy?.any { it.route == d.route } == true
    }
    val onTabRoute = currentRoute in Destination.entries.map { it.route }
    val showFab = currentRoute in listOf(
        NavRoutes.Home.route,
        NavRoutes.TransactionsList.route,
        NavRoutes.Loans.route,
    )

    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    val tabReselect = remember { MutableSharedFlow<String>(extraBufferCapacity = 1) }

    /**
     * Tapping a tab switches to it; tapping the tab already showing first returns to its root (for
     * example from Loan detail back to Loans) and, once at the root, scrolls that screen to the top.
     */
    val onTabClick: (Destination) -> Unit = { destination ->
        navController.performTabAction(
            action = resolveTabClick(destination.route, currentRoute, navController.tabsInBackStack()),
            onScrollToTop = { tabReselect.tryEmit(it) },
        )
    }
    val openTransactionForm = {
        fabExpanded = false
        navController.navigate(NavRoutes.TransactionForm.createRoute()) { launchSingleTop = true }
    }
    val openLoanForm = {
        fabExpanded = false
        navController.navigate(NavRoutes.LoanForm.createRoute()) { launchSingleTop = true }
    }
    val openTransferForm = {
        fabExpanded = false
        navController.navigate(NavRoutes.TransferForm.createRoute()) { launchSingleTop = true }
    }
    // A transfer needs two active accounts; with one, the menu stays as it was.
    val canTransfer by hiltViewModel<TransferAvailabilityViewModel>().canTransfer.collectAsState()
    // From the most to the least used.
    val fabActions = listOfNotNull(
        FabAction(stringResource(R.string.fab_add_transaction), Icons.AutoMirrored.Outlined.ReceiptLong, openTransactionForm),
        FabAction(stringResource(R.string.fab_add_transfer), Icons.Outlined.SwapHoriz, openTransferForm).takeIf { canTransfer },
        FabAction(stringResource(R.string.fab_add_loan), Icons.Outlined.Handshake, openLoanForm),
    )
    /** The primary action is contextual: Movements adds a movement, Loans a loan, Home asks. */
    val primaryAction: ((Boolean) -> Unit) = { checked ->
        when (currentRoute) {
            NavRoutes.TransactionsList.route -> openTransactionForm()
            NavRoutes.Loans.route -> openLoanForm()
            else -> fabExpanded = checked
        }
    }

    LaunchedEffect(currentRoute) { fabExpanded = false }
    val fabScroll = rememberHideOnScroll(currentRoute)

    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        CompositionLocalProvider(LocalTabReselect provides tabReselect) { NavGraph(
            navController = navController,
            modifier = contentModifier,
            analyticsHelper = analyticsHelper,
            onNavigateToSettings = { navController.navigate(NavRoutes.Settings.route) },
        ) }
    }

    val rail = layout.nav == NavKind.Rail
    // The rail already pads itself past the display cutout on its side; the content beside it must not again.
    val railInsets = if (rail && !isSecondary(currentRoute)) {
        Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
    } else {
        Modifier
    }
    // Without a bottom bar under them (rail layouts), the tab panes stop above the system navigation
    // bar. Secondary routes have no bottom bar either, but some draw edge to edge behind it
    // (SettingsScaffold), so each of their pane layouts pads itself instead.
    val navBarInsets = if (rail && onTabRoute) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    } else {
        Modifier
    }
    // The NavHost keeps one position in the composition whatever the navigation kind: its screens'
    // rememberSaveable state is keyed by that position, so moving it between a rail and a bar layout
    // (a fold or rotation recreates the activity) would silently drop that state.
    Row(modifier = modifier.background(MaterialTheme.colorScheme.surface)) {
        if (rail) {
            val railExpanded = layout.railExpanded
            val showRailLabels = railExpanded || !layout.compactHeight
            val railState = rememberWideNavigationRailState(
                if (railExpanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed
            )
            LaunchedEffect(railExpanded) { if (railExpanded) railState.expand() else railState.collapse() }
            AnimatedVisibility(
                visible = !isSecondary(currentRoute),
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
            BoxWithConstraints(Modifier.fillMaxHeight()) {
                // The rail fills the window height and scrolls only when its FAB and destinations don't
                // fit (short phone landscape), so every destination stays reachable. Inside a scroll it
                // would get an infinite height and crash, so it always gets a bounded one: the window's,
                // or, when taller, what its content measured (its items stack from the top, so their
                // positions don't depend on the rail height and this settles in one pass).
                val density = LocalDensity.current
                val railBottomInset = WideNavigationRailDefaults.windowInsets.getBottom(density)
                val railMeasure = remember { RailContentMeasure() }
                val railHeight = maxOf(maxHeight, with(density) { railMeasure.contentHeightPx.toDp() })
                Box(Modifier.verticalScroll(rememberScrollState())) {
                    WideNavigationRail(
                        state = railState,
                        header = {
                            // The rail places its header at x = 0, so the FAB carries the rail's item inset itself.
                            // Fully qualified: unqualified, it would resolve to the shell Row's RowScope extension,
                            // but the header is not a child of that Row.
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showFab,
                                enter = scaleIn() + fadeIn(),
                                exit = scaleOut() + fadeOut(),
                            ) {
                                // Icon-only items sit nearer the rail start; the small FAB lines up with them.
                                val fabStart = if (showRailLabels) 20.dp else 8.dp
                                Box(Modifier.padding(start = fabStart, top = 8.dp)) {
                                    if (railExpanded) {
                                        ExtendedFloatingActionButton(
                                            onClick = { primaryAction(!fabExpanded) },
                                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                            text = { Text(stringResource(R.string.fab_new)) },
                                        )
                                    } else if (layout.compactHeight) {
                                        SmallFloatingActionButton(onClick = { primaryAction(!fabExpanded) }) {
                                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.fab_new))
                                        }
                                    } else {
                                        FloatingActionButton(onClick = { primaryAction(!fabExpanded) }) {
                                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.fab_new))
                                        }
                                    }
                                    DropdownMenu(expanded = fabExpanded, onDismissRequest = { fabExpanded = false }) {
                                        fabActions.forEach { action ->
                                            DropdownMenuItem(
                                                text = { Text(action.label) },
                                                leadingIcon = { Icon(action.icon, contentDescription = null) },
                                                onClick = action.onClick,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        colors = WideNavigationRailDefaults.colors(containerColor = surfaceContainer),
                        windowInsets = WideNavigationRailDefaults.windowInsets,
                        modifier = Modifier
                            .height(railHeight)
                            .onGloballyPositioned { railMeasure.rail = it; railMeasure.update(railBottomInset) },
                    ) {
                        Destination.entries.forEach { destination ->
                            val selected = selectedTab == destination
                            WideNavigationRailItem(
                                selected = selected,
                                onClick = { onTabClick(destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.activeIcon else destination.icon,
                                        // With the label hidden, the icon carries the destination's name.
                                        contentDescription = if (showRailLabels) null else stringResource(destination.labelRes),
                                    )
                                },
                                // Phone landscape: icons only, to keep the rail short.
                                label = if (showRailLabels) {
                                    { Text(stringResource(destination.labelRes)) }
                                } else null,
                                railExpanded = railExpanded,
                                modifier = if (destination == Destination.entries.last()) {
                                    Modifier.onGloballyPositioned {
                                        railMeasure.lastItem = it
                                        railMeasure.update(railBottomInset)
                                    }
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                }
            }
            }
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.weight(1f),
            bottomBar = {
                if (!rail) {
                    AnimatedVisibility(visible = onTabRoute, enter = fadeIn(), exit = fadeOut()) {
                        ShortNavigationBar(containerColor = surfaceContainer) {
                            Destination.entries.forEach { destination ->
                                val selected = selectedTab == destination
                                ShortNavigationBarItem(
                                    selected = selected,
                                    onClick = { onTabClick(destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) destination.activeIcon else destination.icon,
                                            contentDescription = null,
                                        )
                                    },
                                    label = { Text(stringResource(destination.labelRes)) },
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!rail) {
                    ActionFabMenu(
                        label = stringResource(R.string.fab_new),
                        actions = fabActions,
                        expanded = fabExpanded,
                        onExpandedChange = primaryAction,
                        visible = showFab && fabScroll.visible,
                    )
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).then(railInsets).then(navBarInsets).nestedScroll(fabScroll)) {
                content(Modifier)
                FabMenuScrim(expanded = fabExpanded && !rail, onClose = { fabExpanded = false })
            }
        }
    }
}

/** Tracks how tall the rail's content is: the bottom of its last item plus the rail's bottom inset. */
private class RailContentMeasure {
    var rail: LayoutCoordinates? = null
    var lastItem: LayoutCoordinates? = null
    var contentHeightPx by mutableIntStateOf(0)

    fun update(bottomInsetPx: Int) {
        val rail = rail?.takeIf { it.isAttached } ?: return
        val item = lastItem?.takeIf { it.isAttached } ?: return
        val itemBottom = rail.localPositionOf(item, Offset.Zero).y + item.size.height
        contentHeightPx = itemBottom.roundToInt() + bottomInsetPx
    }
}
