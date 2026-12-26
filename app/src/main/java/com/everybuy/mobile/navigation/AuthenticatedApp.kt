package com.everybuy.mobile.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.window.core.layout.WindowSizeClass
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.R
import com.everybuy.mobile.data.AuthUser
import com.everybuy.mobile.data.CustomerListItemDto
import com.everybuy.mobile.data.StaffProfile
import com.everybuy.mobile.ui.audit.AuditScreen
import com.everybuy.mobile.ui.auth.AppFont
import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.components.BottomNavigationLabel
import com.everybuy.mobile.ui.components.EverybuyNavigationBar
import com.everybuy.mobile.ui.components.LocalAppHazeState
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.LocalBottomChromeHeight
import com.everybuy.mobile.ui.components.LocalNavigationRailVisible
import com.everybuy.mobile.ui.components.LocalShellRefreshing
import com.everybuy.mobile.ui.components.ShellRefreshReporter
import com.everybuy.mobile.ui.theme.rememberSystemAnimationsEnabled
import com.everybuy.mobile.ui.theme.systemAnimationsEnabled
import com.everybuy.mobile.ui.components.glass
import com.everybuy.mobile.ui.components.hazeBlurEnabled
import com.everybuy.mobile.ui.customers.CustomerDetailScreen
import com.everybuy.mobile.ui.customers.CustomerFormScreen
import com.everybuy.mobile.ui.customers.CustomersScreen
import com.everybuy.mobile.ui.customers.CustomersState
import com.everybuy.mobile.ui.customers.CustomersViewModel
import com.everybuy.mobile.ui.expenses.ExpensesScreen
import com.everybuy.mobile.ui.inventory.InventoryScreen
import com.everybuy.mobile.ui.inventory.ProductDetailScreen
import com.everybuy.mobile.ui.inventory.ProductFormScreen
import com.everybuy.mobile.ui.more.MoreBottomSheet
import com.everybuy.mobile.ui.reports.OverviewScreen
import com.everybuy.mobile.ui.sales.RecordSaleScreen
import com.everybuy.mobile.ui.sales.RecordSaleViewModel
import com.everybuy.mobile.ui.sales.SaleDetailScreen
import com.everybuy.mobile.ui.sales.SalesScreen
import com.everybuy.mobile.ui.settings.CatalogScreen
import com.everybuy.mobile.ui.settings.SettingsScreen
import com.everybuy.mobile.ui.settings.SuppliersAdminScreen
import com.everybuy.mobile.ui.settings.TeamScreen
import com.everybuy.mobile.ui.settings.UpdatePromptSheet
import com.everybuy.mobile.updater.UpdateViewModel
import com.everybuy.mobile.ui.stock.ReceiveStockScreen
import com.everybuy.mobile.ui.stock.StockMovementDetailScreen
import com.everybuy.mobile.ui.stock.StockMovementsScreen
import com.everybuy.mobile.ui.stocktakes.StockTakeDetailScreen
import com.everybuy.mobile.ui.stocktakes.StockTakesScreen
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val ShellHeaderContentHeight = 64.dp

/** Top inset applied outside the header content so tall cutouts never shrink its 64dp row. */
@Composable
private fun shellHeaderInsets(): WindowInsets =
    WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Display title for the current destination, shown in the persistent top app bar. */
@Composable
private fun screenTitleFor(route: String?): String = when (route) {
    "inventory" -> stringResource(R.string.inventory_title)
    "overview" -> stringResource(R.string.overview_title)
    "expenses" -> stringResource(R.string.expenses_title)
    "audit" -> stringResource(R.string.audit_title)
    "settings" -> stringResource(R.string.settings_title)
    "settings/profile" -> "Profile"
    "settings/appearance" -> "Appearance"
    "settings/updates" -> "App updates"
    "settings/shop" -> "Shop details"
    "settings/team" -> "Team"
    "settings/catalog" -> "Categories & brands"
    "settings/suppliers" -> "Suppliers"
    "movements", "movements/product/{productId}" -> stringResource(R.string.history_title)
    "movements/{movementId}" -> "Movement details"
    "sales" -> stringResource(R.string.sales_title)
    "sales/new" -> "Record sale"
    "sales/{saleId}" -> "Sale details"
    "customers" -> stringResource(R.string.customers_title)
    "customers/new", "customers/new/from-sale" -> "Add customer"
    "customers/{customerId}/edit" -> "Edit customer"
    "customers/{customerId}" -> "Customer statement"
    "stocktakes" -> stringResource(R.string.counts_title)
    "stocktakes/{stockTakeId}" -> "Stocktake"
    "inventory/product/{productId}" -> "Product details"
    "inventory/product/{productId}/receive" -> "Receive stock"
    "inventory/product/{productId}/edit" -> "Edit product"
    "inventory/new" -> "Add product"
    else -> ""
}

private data class MainDestination(
    val route: String?,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val destinations = listOf(
    MainDestination("inventory", R.string.nav_stock, Icons.Rounded.Inventory2),
    MainDestination("sales", R.string.nav_sales, Icons.Rounded.ShoppingBag),
    MainDestination("customers", R.string.nav_customers, Icons.Rounded.People),
    MainDestination("overview", R.string.nav_overview, Icons.Rounded.Assessment),
    MainDestination(null, R.string.nav_more, Icons.Rounded.MoreHoriz),
)

private val mainRoutes = destinations.mapNotNull { it.route }.toSet()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuthenticatedApp(
    user: AuthUser,
    staff: StaffProfile,
    theme: AppTheme,
    amoledDarkMode: Boolean,
    font: AppFont,
    onSignOut: () -> Unit,
    setTheme: (AppTheme) -> Unit,
    setAmoledDarkMode: (Boolean) -> Unit,
    setFont: (AppFont) -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showChrome = destination?.route in mainRoutes
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val widthAtLeastMedium = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val widthAtLeastExpanded = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val useRail = showChrome && widthAtLeastMedium
    val shellTitle = screenTitleFor(destination?.route)
    val hazeState = rememberHazeState(blurEnabled = hazeBlurEnabled())
    var moreSheetOpen by rememberSaveable { mutableStateOf(false) }
    val updateViewModel: UpdateViewModel = hiltViewModel()
    val updateState by updateViewModel.state.collectAsState()
    LaunchedEffect(Unit) { updateViewModel.maybeAutoCheck() }
    RefreshOnResume { updateViewModel.onHostResumed() }
    val refreshReporter = remember { ShellRefreshReporter() }
    val shellRefreshing = refreshReporter.isRefreshing
    val shellBack: (() -> Unit)? = if (destination != null && destination.route !in mainRoutes) {
        { navController.popBackStack() }
    } else {
        null
    }
    fun navigateTo(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
            restoreState = true
            popUpTo(navController.graph.startDestinationId) { saveState = true }
        }
    }

    val shellInsets = shellHeaderInsets()
    val shellHeaderHeight = ShellHeaderContentHeight + with(LocalDensity.current) {
        shellInsets.getTop(this).toDp()
    }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val chromeDurationMs = if (animationsEnabled) SETTINGS_SHARED_AXIS_DURATION_MS else REDUCED_MOTION_DURATION_MS
    val bottomChromeHeight by animateDpAsState(
        targetValue = if (showChrome && !useRail) 80.dp else 0.dp,
        animationSpec = tween(chromeDurationMs, easing = SharedAxisEasing),
        label = "bottomChromeHeight",
    )
    CompositionLocalProvider(
        LocalAppHazeState provides hazeState,
        LocalBottomChromeHeight provides bottomChromeHeight,
        LocalNavigationRailVisible provides useRail,
        LocalShellRefreshing provides refreshReporter,
    ) {
        if (useRail) {
            val railState = rememberWideNavigationRailState(
                initialValue = if (widthAtLeastExpanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed,
            )
            LaunchedEffect(widthAtLeastExpanded) {
                if (widthAtLeastExpanded) railState.expand() else railState.collapse()
            }
            Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                WideNavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .glass(hazeState),
                    state = railState,
                    colors = WideNavigationRailDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    windowInsets = WindowInsets.systemBars,
                ) {
                    NavigationRailItems(
                        selectedHierarchy = destination,
                        railExpanded = widthAtLeastExpanded,
                        moreSelected = moreSheetOpen,
                        onNavigate = ::navigateTo,
                        onOpenMore = { moreSheetOpen = true },
                    )
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxHeight()) {
                    NavGraph(
                        navController = navController,
                        user = user,
                        staff = staff,
                        theme = theme,
                        amoledDarkMode = amoledDarkMode,
                        font = font,
                        onSignOut = onSignOut,
                        setTheme = setTheme,
                        setAmoledDarkMode = setAmoledDarkMode,
                        setFont = setFont,
                        modifier = Modifier.fillMaxSize().padding(top = shellHeaderHeight),
                        onOpenSettings = { navController.navigate("settings") },
                        updateState = updateState,
                        updateViewModel = updateViewModel,
                    )
                    if (destination != null) {
                        Crossfade(
                            targetState = destination.route,
                            animationSpec = tween(chromeDurationMs, easing = SharedAxisEasing),
                            modifier = Modifier.align(Alignment.TopCenter),
                            label = "shellHeaderRail",
                        ) { route ->
                            ShellHeader(
                                title = screenTitleFor(route),
                                onBack = if (route !in mainRoutes) {
                                    { navController.popBackStack() }
                                } else {
                                    null
                                },
                                refreshing = shellRefreshing,
                                onProfile = { navController.navigate("settings") },
                            )
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                NavGraph(
                    navController = navController,
                    user = user,
                    staff = staff,
                    theme = theme,
                    amoledDarkMode = amoledDarkMode,
                    font = font,
                    onSignOut = onSignOut,
                    setTheme = setTheme,
                    setAmoledDarkMode = setAmoledDarkMode,
                    setFont = setFont,
                    modifier = Modifier.fillMaxSize().padding(top = shellHeaderHeight),
                    onOpenSettings = { navController.navigate("settings") },
                    updateState = updateState,
                    updateViewModel = updateViewModel,
                )
                if (destination != null) {
                    Crossfade(
                        targetState = destination.route,
                        animationSpec = tween(chromeDurationMs, easing = SharedAxisEasing),
                        modifier = Modifier.align(Alignment.TopCenter),
                        label = "shellHeader",
                    ) { route ->
                        ShellHeader(
                            title = screenTitleFor(route),
                            onBack = if (route !in mainRoutes) {
                                { navController.popBackStack() }
                            } else {
                                null
                            },
                            refreshing = shellRefreshing,
                            onProfile = { navController.navigate("settings") },
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn(tween(chromeDurationMs, easing = SharedAxisEasing)),
                    exit = fadeOut(tween(chromeDurationMs, easing = SharedAxisEasing)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .glass(hazeState),
                        )
                        EverybuyNavigationBar(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color.Transparent,
                        ) {
                            destinations.forEach { item ->
                                val selected = item.route?.let { route ->
                                    destination?.hierarchy?.any { it.route == route } == true
                                } ?: false
                                val isMore = item.route == null
                                val label = stringResource(item.labelRes)
                                NavigationBarItem(
                                    selected = selected || (isMore && moreSheetOpen),
                                    onClick = {
                                        if (item.route == null) moreSheetOpen = true else navigateTo(item.route)
                                    },
                                    icon = { Icon(item.icon, contentDescription = label) },
                                    alwaysShowLabel = true,
                                    label = {
                                        BottomNavigationLabel(text = label)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (moreSheetOpen) {
            MoreBottomSheet(
                onDismiss = { moreSheetOpen = false },
                onNavigate = ::navigateTo,
                onSignOut = onSignOut,
            )
        }
        if (updateState.promptVisible) {
            UpdatePromptSheet(
                status = updateState.status,
                onDismiss = updateViewModel::dismissPrompt,
                onInstall = updateViewModel::startDownload,
                onCancelDownload = updateViewModel::cancelDownload,
                onOpenPermissionSettings = updateViewModel::requestInstallPermission,
                onLaunchInstaller = updateViewModel::launchReadyInstall,
                onRetry = updateViewModel::startDownload,
            )
        }
    }
}

@Composable
private fun NavigationRailItems(
    selectedHierarchy: androidx.navigation.NavDestination?,
    railExpanded: Boolean,
    moreSelected: Boolean,
    onNavigate: (String) -> Unit,
    onOpenMore: () -> Unit,
) {
    destinations.forEach { item ->
        val selected = item.route?.let { route ->
            selectedHierarchy?.hierarchy?.any { it.route == route } == true
        } ?: false
        val label = stringResource(item.labelRes)
        WideNavigationRailItem(
            selected = selected || (item.route == null && moreSelected),
            onClick = { item.route?.let(onNavigate) ?: onOpenMore() },
            icon = { Icon(item.icon, contentDescription = label) },
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            railExpanded = railExpanded,
        )
    }
}

@Composable
private fun ShellHeader(
    title: String,
    onBack: (() -> Unit)?,
    refreshing: Boolean,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val motionScheme = MaterialTheme.motionScheme
    val bagScale = remember { Animatable(1f) }
    val bagAlpha = remember { Animatable(1f) }
    LaunchedEffect(refreshing, animationsEnabled, motionScheme) {
        if (!animationsEnabled) {
            bagScale.snapTo(1f)
            bagAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        if (!refreshing) {
            launch { bagScale.animateTo(1f, motionScheme.slowEffectsSpec()) }
            launch { bagAlpha.animateTo(1f, motionScheme.slowEffectsSpec()) }
            return@LaunchedEffect
        }
        // Let very fast refreshes finish before showing motion, avoiding a brief flash.
        delay(180)
        launch {
            while (isActive) {
                bagScale.animateTo(0.94f, motionScheme.slowSpatialSpec())
                bagScale.animateTo(1f, motionScheme.slowSpatialSpec())
            }
        }
        launch {
            while (isActive) {
                bagAlpha.animateTo(0.72f, motionScheme.slowEffectsSpec())
                bagAlpha.animateTo(1f, motionScheme.slowEffectsSpec())
            }
        }
    }
    val headerInsets = shellHeaderInsets()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(headerInsets),
    ) {
        TopAppBar(
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(32.dp)
                            .graphicsLayer {
                                scaleX = bagScale.value
                                scaleY = bagScale.value
                                alpha = bagAlpha.value
                            },
                    ) {
                        Icon(Icons.Rounded.ShoppingBag, null, Modifier.padding(7.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            },
            actions = {
                androidx.compose.material3.IconButton(onClick = onProfile) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.action_open_settings))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            windowInsets = WindowInsets(0),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ShellHeaderContentHeight),
        )
    }
}

private const val SHARED_AXIS_OFFSET_DP = 28
private const val SHARED_AXIS_DURATION_MS = 300
private const val SETTINGS_SHARED_AXIS_DURATION_MS = 420
private const val REDUCED_MOTION_DURATION_MS = 180
private val SharedAxisEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenMainTabs(): Boolean =
    initialState.destination.route in mainRoutes && targetState.destination.route in mainRoutes

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenSettingsScreens(): Boolean =
    initialState.destination.route.isSettingsRoute() && targetState.destination.route.isSettingsRoute()

private fun String?.isSettingsRoute(): Boolean = this == "settings" || this?.startsWith("settings/") == true

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisEnter(
    animationsEnabled: Boolean,
    offsetPx: Int,
    durationMs: Int = SETTINGS_SHARED_AXIS_DURATION_MS,
): EnterTransition =
    if (animationsEnabled) {
        val fadeOutMs = durationMs / 3
        slideInHorizontally(
            animationSpec = tween(durationMs, easing = SharedAxisEasing),
            initialOffsetX = { offsetPx },
        ) + fadeIn(tween(durationMs - fadeOutMs, delayMillis = fadeOutMs, easing = SharedAxisEasing))
    } else {
        fadeIn(tween(REDUCED_MOTION_DURATION_MS))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisExit(
    animationsEnabled: Boolean,
    offsetPx: Int,
    durationMs: Int = SETTINGS_SHARED_AXIS_DURATION_MS,
): ExitTransition =
    if (animationsEnabled) {
        slideOutHorizontally(
            animationSpec = tween(durationMs, easing = SharedAxisEasing),
            targetOffsetX = { -offsetPx },
        ) + fadeOut(tween(durationMs / 3, easing = SharedAxisEasing))
    } else {
        fadeOut(tween(REDUCED_MOTION_DURATION_MS))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisPopEnter(
    animationsEnabled: Boolean,
    offsetPx: Int,
    durationMs: Int = SETTINGS_SHARED_AXIS_DURATION_MS,
): EnterTransition =
    if (animationsEnabled) {
        val fadeOutMs = durationMs / 3
        slideInHorizontally(
            animationSpec = tween(durationMs, easing = SharedAxisEasing),
            initialOffsetX = { -offsetPx },
        ) + fadeIn(tween(durationMs - fadeOutMs, delayMillis = fadeOutMs, easing = SharedAxisEasing))
    } else {
        fadeIn(tween(REDUCED_MOTION_DURATION_MS))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisPopExit(
    animationsEnabled: Boolean,
    offsetPx: Int,
    durationMs: Int = SETTINGS_SHARED_AXIS_DURATION_MS,
): ExitTransition =
    if (animationsEnabled) {
        slideOutHorizontally(
            animationSpec = tween(durationMs, easing = SharedAxisEasing),
            targetOffsetX = { offsetPx },
        ) + fadeOut(tween(durationMs / 3, easing = SharedAxisEasing))
    } else {
        fadeOut(tween(REDUCED_MOTION_DURATION_MS))
    }

@Composable
private fun NavGraph(
    navController: androidx.navigation.NavHostController,
    user: AuthUser,
    staff: StaffProfile,
    theme: AppTheme,
    amoledDarkMode: Boolean,
    font: AppFont,
    onSignOut: () -> Unit,
    setTheme: (AppTheme) -> Unit,
    setAmoledDarkMode: (Boolean) -> Unit,
    setFont: (AppFont) -> Unit,
    onOpenSettings: () -> Unit,
    updateState: com.everybuy.mobile.updater.UpdaterUiState,
    updateViewModel: UpdateViewModel,
    modifier: Modifier,
) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val offsetPx = with(LocalDensity.current) { SHARED_AXIS_OFFSET_DP.dp.roundToPx() }
    val enterTransitionValue: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
        { sharedAxisEnter(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) }
    val exitTransitionValue: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
        { sharedAxisExit(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) }
    val popEnterTransitionValue: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
        { sharedAxisPopEnter(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) }
    val popExitTransitionValue: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
        { sharedAxisPopExit(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) }
    val predictiveEnterValue: (AnimatedContentTransitionScope<NavBackStackEntry>, Int) -> EnterTransition =
        { scope, _ -> with(scope) { sharedAxisPopEnter(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) } }
    val predictiveExitValue: (AnimatedContentTransitionScope<NavBackStackEntry>, Int) -> ExitTransition =
        { scope, _ -> with(scope) { sharedAxisPopExit(animationsEnabled, offsetPx, SETTINGS_SHARED_AXIS_DURATION_MS) } }
    NavHost(
        navController,
        startDestination = "inventory",
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        enterTransition = enterTransitionValue,
        exitTransition = exitTransitionValue,
        popEnterTransition = popEnterTransitionValue,
        popExitTransition = popExitTransitionValue,
        predictivePopEnterTransition = predictiveEnterValue,
        predictivePopExitTransition = predictiveExitValue,
        sizeTransform = null,
    ) {
        composable("inventory") {
            InventoryScreen(
                isOwner = staff.role == "Owner",
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
                onProductSelected = { navController.navigate("inventory/product/$it") },
                onAddProduct = { navController.navigate("inventory/new") },
            )
        }
        composable("overview") {
            OverviewScreen(
                user = user,
                onOpenSettings = onOpenSettings,
                onOpenSale = { id -> navController.navigate("sales/$id") },
                onOpenProduct = { id -> navController.navigate("inventory/product/$id") },
                onOpenSales = {
                    navController.navigate("sales") {
                        launchSingleTop = true
                        restoreState = true
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                    }
                },
                onOpenCustomers = {
                    navController.navigate("customers") {
                        launchSingleTop = true
                        restoreState = true
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                    }
                },
                onOpenStock = {
                    navController.navigate("inventory") {
                        launchSingleTop = true
                        restoreState = true
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                    }
                },
                onRecordSale = { navController.navigate("sales/new") },
                onSessionExpired = onSignOut,
            )
        }
        composable("expenses") { ExpensesScreen(onSessionExpired = onSignOut) }
        composable("audit") { AuditScreen(onSessionExpired = onSignOut) }
        composable("settings") {
            SettingsScreen(
                userName = user.name.ifBlank { user.email },
                userEmail = user.email,
                role = staff.role,
                theme = theme,
                onThemeChange = setTheme,
                amoledDarkMode = amoledDarkMode,
                onAmoledDarkModeChange = setAmoledDarkMode,
                font = font,
                onFontChange = setFont,
                isOwner = staff.role == "Owner",
                onOpenProfile = { navController.navigate("settings/profile") },
                onOpenAppearance = { navController.navigate("settings/appearance") },
                onOpenUpdates = { navController.navigate("settings/updates") },
                onOpenShop = { navController.navigate("settings/shop") },
                onOpenTeam = { navController.navigate("settings/team") },
                onOpenCatalog = { navController.navigate("settings/catalog") },
                onOpenSuppliers = { navController.navigate("settings/suppliers") },
                onSignOut = onSignOut,
                onSessionExpired = onSignOut,
                updateState = updateState,
                onUpdateChannelChange = updateViewModel::selectChannel,
                onCheckForUpdates = updateViewModel::checkNow,
                onViewUpdate = updateViewModel::openPrompt,
            )
        }
        composable("settings/profile") {
            SettingsScreen(
                userName = user.name.ifBlank { user.email }, userEmail = user.email, role = staff.role,
                theme = theme, onThemeChange = setTheme, amoledDarkMode = amoledDarkMode,
                onAmoledDarkModeChange = setAmoledDarkMode, font = font, onFontChange = setFont,
                isOwner = staff.role == "Owner",
                onOpenProfile = {}, onOpenAppearance = {}, onOpenUpdates = {}, onOpenShop = {},
                onOpenTeam = { navController.navigate("settings/team") }, onOpenCatalog = { navController.navigate("settings/catalog") },
                onOpenSuppliers = { navController.navigate("settings/suppliers") }, onSignOut = onSignOut,
                onSessionExpired = onSignOut, destination = "profile", updateState = updateState,
                onUpdateChannelChange = updateViewModel::selectChannel, onCheckForUpdates = updateViewModel::checkNow,
                onViewUpdate = updateViewModel::openPrompt,
            )
        }
        composable("settings/appearance") {
            SettingsScreen(userName = user.name.ifBlank { user.email }, userEmail = user.email, role = staff.role,
                theme = theme, onThemeChange = setTheme, amoledDarkMode = amoledDarkMode,
                onAmoledDarkModeChange = setAmoledDarkMode, font = font, onFontChange = setFont,
                isOwner = staff.role == "Owner",
                onOpenProfile = {}, onOpenAppearance = {}, onOpenUpdates = {}, onOpenShop = {},
                onOpenTeam = { navController.navigate("settings/team") }, onOpenCatalog = { navController.navigate("settings/catalog") },
                onOpenSuppliers = { navController.navigate("settings/suppliers") }, onSignOut = onSignOut,
                onSessionExpired = onSignOut, destination = "appearance", updateState = updateState,
                onUpdateChannelChange = updateViewModel::selectChannel, onCheckForUpdates = updateViewModel::checkNow,
                onViewUpdate = updateViewModel::openPrompt)
        }
        composable("settings/updates") {
            SettingsScreen(userName = user.name.ifBlank { user.email }, userEmail = user.email, role = staff.role,
                theme = theme, onThemeChange = setTheme, amoledDarkMode = amoledDarkMode,
                onAmoledDarkModeChange = setAmoledDarkMode, font = font, onFontChange = setFont,
                isOwner = staff.role == "Owner",
                onOpenProfile = {}, onOpenAppearance = {}, onOpenUpdates = {}, onOpenShop = {},
                onOpenTeam = { navController.navigate("settings/team") }, onOpenCatalog = { navController.navigate("settings/catalog") },
                onOpenSuppliers = { navController.navigate("settings/suppliers") }, onSignOut = onSignOut,
                onSessionExpired = onSignOut, destination = "updates", updateState = updateState,
                onUpdateChannelChange = updateViewModel::selectChannel, onCheckForUpdates = updateViewModel::checkNow,
                onViewUpdate = updateViewModel::openPrompt)
        }
        composable("settings/shop") {
            SettingsScreen(userName = user.name.ifBlank { user.email }, userEmail = user.email, role = staff.role,
                theme = theme, onThemeChange = setTheme, amoledDarkMode = amoledDarkMode,
                onAmoledDarkModeChange = setAmoledDarkMode, font = font, onFontChange = setFont,
                isOwner = staff.role == "Owner",
                onOpenProfile = {}, onOpenAppearance = {}, onOpenUpdates = {}, onOpenShop = {},
                onOpenTeam = { navController.navigate("settings/team") }, onOpenCatalog = { navController.navigate("settings/catalog") },
                onOpenSuppliers = { navController.navigate("settings/suppliers") }, onSignOut = onSignOut,
                onSessionExpired = onSignOut, destination = "shop", updateState = updateState,
                onUpdateChannelChange = updateViewModel::selectChannel, onCheckForUpdates = updateViewModel::checkNow,
                onViewUpdate = updateViewModel::openPrompt)
        }
        composable("settings/team") { TeamScreen(currentUserId = user.id, onSessionExpired = onSignOut) }
        composable("settings/catalog") { CatalogScreen(onSessionExpired = onSignOut) }
        composable("settings/suppliers") { SuppliersAdminScreen(onSessionExpired = onSignOut) }
        composable("movements") {
            StockMovementsScreen(
                isOwner = staff.role == "Owner",
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
                onMovementSelected = { id -> navController.navigate("movements/$id") },
            )
        }
        composable("movements/product/{productId}", arguments = listOf(navArgument("productId") { type = NavType.StringType })) { entry ->
            StockMovementsScreen(
                isOwner = staff.role == "Owner",
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
                onMovementSelected = { id -> navController.navigate("movements/$id") },
                initialProductId = entry.arguments?.getString("productId"),
            )
        }
        composable("movements/{movementId}", arguments = listOf(navArgument("movementId") { type = NavType.StringType })) { entry ->
            val movementId = entry.arguments?.getString("movementId")
            if (movementId != null) StockMovementDetailScreen(movementId, onBack = { navController.popBackStack() }, onProductSelected = { id -> navController.navigate("inventory/product/$id") }, onSessionExpired = onSignOut)
        }
        composable("sales") {
            SalesScreen(
                onOpenSale = { id -> navController.navigate("sales/$id") },
                onRecordSale = { navController.navigate("sales/new") },
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
            )
        }
        composable("sales/new") { entry ->
            val saleViewModel: RecordSaleViewModel = hiltViewModel()
            val createdCustomerId by entry.savedStateHandle
                .getStateFlow<String?>("saleCreatedCustomerId", null)
                .collectAsState()
            var refreshedCustomers by remember(entry) { mutableStateOf<List<CustomerListItemDto>?>(null) }
            var customerRefreshError by remember(entry) { mutableStateOf<String?>(null) }
            var retryCustomerRefresh by remember(entry) { mutableStateOf<(() -> Unit)?>(null) }
            val createdId = createdCustomerId
            if (createdId != null) {
                SaleCustomerRefresh(
                    requestId = createdId,
                    onLoading = { customerRefreshError = null },
                    onLoaded = { customers ->
                        refreshedCustomers = customers.filter { it.active }
                        customerRefreshError = null
                        retryCustomerRefresh = null
                        saleViewModel.setCustomer(createdId)
                        entry.savedStateHandle.remove<String>("saleCreatedCustomerId")
                    },
                    onFailed = { message, retry ->
                        customerRefreshError = message
                        retryCustomerRefresh = retry
                    },
                    onSessionExpired = onSignOut,
                )
            }
            RecordSaleScreen(
                onBack = { navController.popBackStack() },
                onViewMovements = { navController.navigate("movements") { launchSingleTop = true } },
                onSessionExpired = onSignOut,
                onNewCustomer = { navController.navigate("customers/new/from-sale") },
                onClearCustomerRefresh = {
                    refreshedCustomers = null
                    customerRefreshError = null
                    retryCustomerRefresh = null
                },
                customersOverride = refreshedCustomers,
                customerRefreshError = customerRefreshError,
                onRetryCustomerRefresh = { retryCustomerRefresh?.invoke() },
                viewModel = saleViewModel,
            )
        }
        composable("sales/{saleId}", arguments = listOf(navArgument("saleId") { type = NavType.StringType })) { entry ->
            val saleId = entry.arguments?.getString("saleId")
            if (saleId != null) SaleDetailScreen(saleId, onBack = { navController.popBackStack() }, onCustomerSelected = { id -> navController.navigate("customers/$id") }, onSessionExpired = onSignOut)
        }
        composable("customers") {
            CustomersScreen(
                onOpenCustomer = { id -> navController.navigate("customers/$id") },
                onAddCustomer = { navController.navigate("customers/new") },
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
            )
        }
        composable("customers/new") { CustomerFormScreen(null, onBack = { navController.popBackStack() }, onSaved = { id -> navController.navigate("customers/$id") { popUpTo("customers") } }, onSessionExpired = onSignOut) }
        composable("customers/new/from-sale") {
            CustomerFormScreen(
                id = null,
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    navController.previousBackStackEntry?.savedStateHandle?.set("saleCreatedCustomerId", id)
                    navController.popBackStack()
                },
                onSessionExpired = onSignOut,
            )
        }
        composable("customers/{customerId}", arguments = listOf(navArgument("customerId") { type = NavType.StringType })) { entry ->
            val customerId = entry.arguments?.getString("customerId")
            if (customerId != null) CustomerDetailScreen(
                id = customerId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate("customers/$customerId/edit") },
                onOpenSale = { saleId -> navController.navigate("sales/$saleId") },
                onSessionExpired = onSignOut,
            )
        }

        composable("customers/{customerId}/edit", arguments = listOf(navArgument("customerId") { type = NavType.StringType })) { entry ->
            val customerId = entry.arguments?.getString("customerId")
            if (customerId != null) CustomerFormScreen(customerId, onBack = { navController.popBackStack() }, onSaved = { id -> navController.navigate("customers/$id") { popUpTo("customers") } }, onSessionExpired = onSignOut)
        }
        composable("stocktakes") {
            StockTakesScreen(
                onOpenStockTake = { id -> navController.navigate("stocktakes/$id") },
                onOpenSettings = onOpenSettings,
                onSessionExpired = onSignOut,
            )
        }
        composable("stocktakes/{stockTakeId}", arguments = listOf(navArgument("stockTakeId") { type = NavType.StringType })) { entry ->
            val stockTakeId = entry.arguments?.getString("stockTakeId")
            if (stockTakeId != null) StockTakeDetailScreen(
                id = stockTakeId,
                isOwner = staff.role == "Owner",
                currentUserId = user.id,
                onBack = { navController.popBackStack() },
                onEditProduct = { productId -> navController.navigate("inventory/product/$productId/edit") },
                onSessionExpired = onSignOut,
            )
        }
        composable("inventory/product/{productId}", arguments = listOf(navArgument("productId") { type = NavType.StringType })) { entry ->
            val productId = entry.arguments?.getString("productId")
            if (productId != null) ProductDetailScreen(productId, isOwner = staff.role == "Owner", onBack = { navController.popBackStack() }, onEdit = { navController.navigate("inventory/product/$productId/edit") }, onReceiveStock = { navController.navigate("inventory/product/$productId/receive") }, onViewMovements = { navController.navigate("movements/product/$productId") }, onSessionExpired = onSignOut)
        }
        composable("inventory/product/{productId}/receive", arguments = listOf(navArgument("productId") { type = NavType.StringType })) { entry ->
            val productId = entry.arguments?.getString("productId")
            ReceiveStockScreen(productId, onBack = { navController.popBackStack() }, onSessionExpired = onSignOut)
        }
        composable("inventory/new") {
            ProductFormScreen(null, onBack = { navController.popBackStack() }, onSaved = { id -> navController.navigate("inventory/product/$id") { popUpTo("inventory") } }, onSessionExpired = onSignOut)
        }
        composable("inventory/product/{productId}/edit", arguments = listOf(navArgument("productId") { type = NavType.StringType })) { entry ->
            val productId = entry.arguments?.getString("productId")
            if (productId != null) ProductFormScreen(productId, onBack = { navController.popBackStack() }, onSaved = { id -> navController.navigate("inventory/product/$id") { popUpTo("inventory") } }, onSessionExpired = onSignOut)
        }
    }

}

@Composable
private fun SaleCustomerRefresh(
    requestId: String,
    onLoading: () -> Unit,
    onLoaded: (List<CustomerListItemDto>) -> Unit,
    onFailed: (String, () -> Unit) -> Unit,
    onSessionExpired: () -> Unit,
) {
    val viewModel: CustomersViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    RefreshOnResume(requestId) { viewModel.refresh() }
    LaunchedEffect(state) {
        when (val current = state) {
            CustomersState.Loading -> onLoading()
            is CustomersState.Ready -> onLoaded(current.customers)
            is CustomersState.Failed -> onFailed(current.message) { viewModel.refresh() }
            CustomersState.SessionExpired -> onSessionExpired()
        }
    }
}
