package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.localization.stringsFor
import com.example.notifications.NotificationHelper
import com.example.ui.components.AravalliBrandHeader
import com.example.ui.screens.*
import androidx.compose.foundation.background
import com.example.ui.components.AluminiumDomalCuttingDialog
import com.example.ui.theme.AravalliXSaleTheme
import com.example.ui.theme.CopperBrass
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.ReportCanvasCream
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
    private var pendingTargetRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        NotificationHelper.createNotificationChannel(this)
        pendingTargetRoute = NotificationHelper.extractTargetRoute(intent)
        enableEdgeToEdge()
        setContent {
            AravalliXSaleTheme {
                AravalliXSaleRoot(
                    pendingRoute = pendingTargetRoute,
                    onRouteConsumed = { pendingTargetRoute = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationHelper.extractTargetRoute(intent)?.let { route ->
            pendingTargetRoute = route
        }
    }
}

@Composable
fun AravalliXSaleRoot(
    pendingRoute: String? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val isFirebaseAvailable = remember(context) {
        NotificationHelper.isFirebaseConfigured(context)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val notifPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ ->
            NotificationHelper.markPromptedAtStartup(context)
        }
        LaunchedEffect(Unit) {
            if (!NotificationHelper.hasNotificationPermission(context) &&
                !NotificationHelper.hasPromptedAtStartup(context)
            ) {
                NotificationHelper.markPromptedAtStartup(context)
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    if (!isFirebaseAvailable) {
        // Offline-only fallback when an APK is built externally without google-services.json:
        // keeps all 17 Room offline features 100% usable instead of crashing on launch.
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
                            userDisplayName = "Owner"
                        )
                    }
                }
            )
            AuthenticatedShopShell(
                viewModel = viewModel,
                onSignedOut = {},
                pendingRoute = pendingRoute,
                onRouteConsumed = onRouteConsumed
            )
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
        CompositionLocalProvider(LocalAppStrings provides stringsFor(authScreenLanguage)) {
            AuthScreen(
                language = authScreenLanguage,
                onToggleLanguage = {
                    authScreenLanguage = if (authScreenLanguage == AppLanguage.HI) AppLanguage.EN else AppLanguage.HI
                },
                onAuthSuccess = {
                    currentUser = auth.currentUser
                }
            )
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
                            userDisplayName = user.displayName ?: "Owner"
                        )
                    }
                }
            )
            AuthenticatedShopShell(
                viewModel = viewModel,
                onSignedOut = { currentUser = null },
                pendingRoute = pendingRoute,
                onRouteConsumed = onRouteConsumed
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShopShell(
    viewModel: ShopViewModel,
    onSignedOut: () -> Unit,
    pendingRoute: String? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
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
        AppRoutes.BACKUP -> strings.backupRestore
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

    val validRoutes = remember {
        setOf(
            AppRoutes.DASHBOARD,
            AppRoutes.SALES,
            AppRoutes.KHATA,
            AppRoutes.CATALOG,
            AppRoutes.MORE,
            AppRoutes.REPORTS,
            AppRoutes.EXPENSES,
            AppRoutes.STAFF,
            AppRoutes.CARPENTER,
            AppRoutes.MEASUREMENTS,
            AppRoutes.MEASUREMENTS_BALCONY,
            AppRoutes.ALUMINIUM_DOMAL,
            AppRoutes.ESTIMATES,
            AppRoutes.BACKUP,
            AppRoutes.AI_ASSISTANT
        )
    }

    LaunchedEffect(pendingRoute) {
        if (!pendingRoute.isNullOrBlank()) {
            if (pendingRoute in validRoutes) {
                navigateTo(pendingRoute)
            }
            onRouteConsumed()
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = topBarTitle,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontFamily = OutfitFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = CopperBrass.copy(alpha = 0.16f)
                            )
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
                                    .background(ReportCanvasCream)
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
}
