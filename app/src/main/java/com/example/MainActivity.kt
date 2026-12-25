package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.local.AravalliDatabase
import com.example.data.remote.FirestoreSyncManager
import com.example.data.repository.ShopRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.menuStringsFor
import com.example.localization.stringsFor
import com.example.reminders.ReminderNotificationHelper
import com.example.ui.components.AluminiumDomalCuttingDialog
import com.example.ui.components.AravalliBrandHeader
import com.example.ui.components.ReminderBellBadgeButton
import com.example.ui.components.SilentReminderBanner
import com.example.ui.components.SilentRemindersQueueSheet
import com.example.ui.screens.*
import com.example.ui.theme.AravalliXSaleTheme
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val SALES = "sales"
    const val KHATA = "khata"
    const val CATALOG = "catalog"
    const val MORE = "more"
    const val REPORTS = "reports"
    const val EXPENSES = "expenses"
    const val STAFF = "staff"
    const val CARPENTER = "carpenter"
    const val MEASUREMENTS = "measurements"
    const val MEASUREMENTS_BALCONY = "measurements_balcony"
    const val ALUMINIUM_DOMAL = "aluminium_domal"
    const val ESTIMATES = "estimates"
    const val BACKUP = "backup"
    const val AI_ASSISTANT = "ai_assistant"
}

private data class TopLevelNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val pendingNotificationRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        // Create dedicated business reminders notification channel safely on startup
        ReminderNotificationHelper.ensureChannel(this)
        pendingNotificationRoute.value = ReminderNotificationHelper.extractTargetRoute(intent)
        enableEdgeToEdge()
        setContent {
            val targetRoute by pendingNotificationRoute
            AravalliXSaleRoot(
                pendingNotificationRoute = targetRoute,
                onNotificationRouteHandled = { pendingNotificationRoute.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ReminderNotificationHelper.extractTargetRoute(intent)?.let { route ->
            pendingNotificationRoute.value = route
        }
    }
}

@Composable
fun AravalliXSaleRoot(
    pendingNotificationRoute: String? = null,
    onNotificationRouteHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val isFirebaseAvailable = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    if (!isFirebaseAvailable) {
        // Offline-only fallback when an APK is built externally without google-services.json:
        // keeps all Room offline features 100% usable instead of crashing on launch.
        val offlineUid = "local_offline_shop"
        key(offlineUid) {
            val viewModel: ShopViewModel = viewModel(
                key = offlineUid,
                factory = viewModelFactory {
                    initializer {
                        val db = AravalliDatabase.getInstance(app)
                        val repo = ShopRepository(app, db, syncManager = null)
                        ShopViewModel(
                            repository = repo,
                            currentUserId = offlineUid,
                            userDisplayName = "Harish bhai Patel & Dinesh bhai Patel"
                        )
                    }
                }
            )
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            AravalliXSaleTheme(darkTheme = isDarkMode) {
                AuthenticatedShopShell(
                    viewModel = viewModel,
                    pendingNotificationRoute = pendingNotificationRoute,
                    onNotificationRouteHandled = onNotificationRouteHandled,
                    onSignedOut = {}
                )
            }
        }
        return
    }

    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var authScreenLanguage by remember { mutableStateOf(AppLanguage.HI) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AravalliXSaleTheme(darkTheme = false) {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(authScreenLanguage)) {
                AuthScreen(
                    language = authScreenLanguage,
                    onToggleLanguage = {
                        authScreenLanguage = when (authScreenLanguage) {
                            AppLanguage.HI -> AppLanguage.EN
                            AppLanguage.EN -> AppLanguage.GU
                            AppLanguage.GU -> AppLanguage.HI
                        }
                    },
                    onAuthSuccess = {
                        currentUser = auth.currentUser
                    }
                )
            }
        }
    } else {
        key(user.uid) {
            val viewModel: ShopViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val db = AravalliDatabase.getInstance(app)
                        val sync = FirestoreSyncManager(app, db)
                        val repo = ShopRepository(app, db, sync)
                        ShopViewModel(
                            repository = repo,
                            currentUserId = user.uid,
                            userDisplayName = user.displayName ?: "Harish bhai Patel & Dinesh bhai Patel"
                        )
                    }
                }
            )
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            AravalliXSaleTheme(darkTheme = isDarkMode) {
                AuthenticatedShopShell(
                    viewModel = viewModel,
                    pendingNotificationRoute = pendingNotificationRoute,
                    onNotificationRouteHandled = onNotificationRouteHandled,
                    onSignedOut = { currentUser = null }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShopShell(
    viewModel: ShopViewModel,
    pendingNotificationRoute: String?,
    onNotificationRouteHandled: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }
    val menuStrings = remember(language) { menuStringsFor(language) }
    val dueReminders by viewModel.dueReminders.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()
    val bannerVisible by viewModel.reminderBannerVisible.collectAsStateWithLifecycle()
    val doneIds by viewModel.reminderDoneIds.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    var showReminderSheet by remember { mutableStateOf(false) }

    // Polite one-time in-app explanation before prompting for POST_NOTIFICATIONS on Android 13+
    val notifPrefs = remember(context) {
        context.getSharedPreferences("aravalli_notif_prefs", Context.MODE_PRIVATE)
    }
    var showNotifRationaleDialog by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ReminderNotificationHelper.hasPostNotificationPermission(context) &&
                !notifPrefs.getBoolean("rationale_dismissed", false)
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.syncStatusBarRemindersNow()
        }
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    // Re-evaluate reminders cleanly on resume and sync business status-bar badge count
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.evaluateSilentReminders(forcePreview = false)
                viewModel.syncStatusBarRemindersNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val topLevelItems = remember(strings) {
        listOf(
            TopLevelNavItem(AppRoutes.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard),
            TopLevelNavItem(AppRoutes.SALES, strings.navSales, Icons.Filled.ReceiptLong),
            TopLevelNavItem(AppRoutes.KHATA, strings.navKhata, Icons.Filled.AccountBalanceWallet),
            TopLevelNavItem(AppRoutes.CATALOG, strings.navCatalog, Icons.Filled.Chair),
            TopLevelNavItem(AppRoutes.MORE, strings.navMore, Icons.Filled.GridView)
        )
    }
    val topLevelRoutes = remember {
        setOf(AppRoutes.DASHBOARD, AppRoutes.SALES, AppRoutes.KHATA, AppRoutes.CATALOG, AppRoutes.MORE)
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    val isTopLevel = currentRoute in topLevelRoutes

    val topBarTitle = when (currentRoute) {
        AppRoutes.DASHBOARD -> strings.appTitle
        AppRoutes.SALES -> strings.customerSales
        AppRoutes.KHATA -> "${strings.customers} & ${strings.udharKhata}"
        AppRoutes.CATALOG -> strings.pvcCatalog
        AppRoutes.MORE -> strings.moreToolsTitle
        AppRoutes.REPORTS -> strings.reportsTitle
        AppRoutes.EXPENSES -> strings.purchaseExpenses
        AppRoutes.STAFF -> strings.staffAttendance
        AppRoutes.CARPENTER -> strings.carpenterWork
        AppRoutes.MEASUREMENTS -> strings.steelRailing
        AppRoutes.MEASUREMENTS_BALCONY -> strings.steelRailing
        AppRoutes.ALUMINIUM_DOMAL -> "Aluminium & Domal"
        AppRoutes.ESTIMATES -> strings.interiorEstimate
        AppRoutes.BACKUP -> menuStrings.settingsHeader
        AppRoutes.AI_ASSISTANT -> strings.aiAssistantTitle
        else -> strings.appTitle
    }

    fun navigateTo(route: String) {
        if (route in topLevelRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(pendingNotificationRoute) {
        if (!pendingNotificationRoute.isNullOrBlank()) {
            navigateTo(pendingNotificationRoute)
            onNotificationRouteHandled()
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        topLevelItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_rail_${item.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TopAppBar(
                                title = {
                                    if (currentRoute == AppRoutes.DASHBOARD) {
                                        AravalliBrandHeader(title = strings.appTitle)
                                    } else {
                                        Text(
                                            text = topBarTitle,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                navigationIcon = {
                                    if (!isTopLevel) {
                                        IconButton(
                                            onClick = { navController.popBackStack() },
                                            modifier = Modifier.testTag("top_bar_back_button")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back"
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    ReminderBellBadgeButton(
                                        dueCount = unreadReminderCount,
                                        onClick = { showReminderSheet = true }
                                    )
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            )
                            AnimatedVisibility(visible = bannerVisible && dueReminders.isNotEmpty()) {
                                dueReminders.firstOrNull()?.let { topItem ->
                                    SilentReminderBanner(
                                        topItem = topItem,
                                        totalCount = dueReminders.size,
                                        strings = menuStrings,
                                        onOpenQueue = { showReminderSheet = true },
                                        onSnooze1h = { viewModel.snoozeRemindersOneHour() },
                                        onMarkDone = { viewModel.markReminderDone(topItem.id) },
                                        onDismiss = { viewModel.dismissReminderBanner() }
                                    )
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 3.dp
                            ) {
                                topLevelItems.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = { navigateTo(item.route) },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = {
                                            Text(
                                                item.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_bar_${item.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        composable(AppRoutes.DASHBOARD) {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToRoute = { navigateTo(it) }
                            )
                        }
                        composable(AppRoutes.SALES) {
                            SalesScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.KHATA) {
                            CustomersAndKhataScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.CATALOG) {
                            CatalogScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.MORE) {
                            MoreToolsScreen(
                                viewModel = viewModel,
                                onNavigateToRoute = { navigateTo(it) }
                            )
                        }
                        composable(AppRoutes.REPORTS) {
                            ReportsScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.EXPENSES) {
                            ExpensesScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.STAFF) {
                            StaffAttendanceScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.CARPENTER) {
                            CarpenterWorkScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.MEASUREMENTS) {
                            MeasurementsScreen(viewModel = viewModel, initialTab = 0)
                        }
                        composable(AppRoutes.MEASUREMENTS_BALCONY) {
                            MeasurementsScreen(viewModel = viewModel, initialTab = 1)
                        }
                        composable(AppRoutes.ALUMINIUM_DOMAL) {
                            val shop by viewModel.shopSettings.collectAsStateWithLifecycle()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                AluminiumDomalCuttingDialog(
                                    shop = shop,
                                    onDismiss = { navController.popBackStack() }
                                )
                            }
                        }
                        composable(AppRoutes.ESTIMATES) {
                            InteriorEstimateScreen(viewModel = viewModel)
                        }
                        composable(AppRoutes.BACKUP) {
                            BackupAndSettingsScreen(
                                viewModel = viewModel,
                                onSignedOut = onSignedOut
                            )
                        }
                        composable(AppRoutes.AI_ASSISTANT) {
                            AiAssistantScreen(shopViewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    if (showReminderSheet) {
        SilentRemindersQueueSheet(
            items = dueReminders,
            hasDismissedItems = doneIds.isNotEmpty(),
            strings = menuStrings,
            onItemClick = { item ->
                showReminderSheet = false
                navigateTo(item.targetRoute)
            },
            onSnooze1h = {
                viewModel.snoozeRemindersOneHour()
                showReminderSheet = false
            },
            onMarkDone = { id ->
                viewModel.markReminderDone(id)
            },
            onClearDone = {
                viewModel.clearDoneReminders()
            },
            onDismiss = { showReminderSheet = false }
        )
    }

    if (showNotifRationaleDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AlertDialog(
            onDismissRequest = {
                notifPrefs.edit().putBoolean("rationale_dismissed", true).apply()
                showNotifRationaleDialog = false
            },
            icon = {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            title = {
                Text(menuStrings.rationaleDialogTitle, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    menuStrings.statusBarPermissionExplanation,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        notifPrefs.edit().putBoolean("rationale_dismissed", true).apply()
                        showNotifRationaleDialog = false
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier.testTag("rationale_allow_button")
                ) {
                    Text(menuStrings.allowRemindersBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        notifPrefs.edit().putBoolean("rationale_dismissed", true).apply()
                        showNotifRationaleDialog = false
                    },
                    modifier = Modifier.testTag("rationale_not_now_button")
                ) {
                    Text(menuStrings.notNowBtn)
                }
            }
        )
    }
}
