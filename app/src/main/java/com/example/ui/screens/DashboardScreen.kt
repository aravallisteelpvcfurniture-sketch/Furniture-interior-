package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppRoutes
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.menuStringsFor
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.components.EspressoBronzeGradient
import com.example.ui.components.RedNumericBadge
import com.example.ui.components.ReminderBellBadgeButton
import com.example.ui.theme.*
import com.example.util.formatDateKey
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private data class HeroSlide(
    val title: String,
    val subtitle: String,
    val ctaLabel: String,
    val imageRes: Int,
    val targetRoute: String
)

private data class DashboardQuickTile(
    val label: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val route: String
)

private data class SearchMatchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String
)

private data class DashboardStrings(
    val brandTitle: String,
    val brandSubtitle: String,
    val searchHint: String,
    val todaySales: String,
    val pendingUdhar: String,
    val siteMeasurements: String,
    val pdfBills: String,
    val whatsappReady: String,
    val dueSuffix: String,
    val pendingSuffix: String,
    val quickActionsTitle: String,
    val remindersTitle: String,
    val viewAll: String,
    val newEstimateCta: String,
    val tileSs304: String,
    val tileDomal: String,
    val tilePvc: String,
    val tilePdfBills: String,
    val tileHisab: String,
    val tileProfile: String,
    val noMatches: String,
    val totalPrefix: String,
    val billsTodaySuffix: String
)

private fun dashboardStringsFor(lang: AppLanguage): DashboardStrings = when (lang) {
    AppLanguage.HI -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        brandSubtitle = "मोडासा • हरीश व दिनेश पटेल",
        searchHint = "ग्राहक, SS 304 रेलिंग, Domal, PVC...",
        todaySales = "आज की बिक्री",
        pendingUdhar = "बकाया उधार",
        siteMeasurements = "साइट माप",
        pdfBills = "PDF बिल",
        whatsappReady = "WhatsApp रेडी",
        dueSuffix = "बाकी",
        pendingSuffix = "पेंडिंग",
        quickActionsTitle = "त्वरित कार्य",
        remindersTitle = "रिमाइंडर",
        viewAll = "सभी देखें",
        newEstimateCta = "नया एस्टीमेट",
        tileSs304 = "SS 304",
        tileDomal = "Domal",
        tilePvc = "PVC",
        tilePdfBills = "PDF बिल",
        tileHisab = "हिसाब",
        tileProfile = "प्रोफ़ाइल",
        noMatches = "कोई मिलता रिकॉर्ड नहीं मिला",
        totalPrefix = "कुल",
        billsTodaySuffix = "बिल आज"
    )
    AppLanguage.GU -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        brandSubtitle = "મોડાસા • હરીશ અને દિનેશ પટેલ",
        searchHint = "ગ્રાહક, SS 304 રેલિંગ, Domal, PVC...",
        todaySales = "આજનું વેચાણ",
        pendingUdhar = "બાકી ઉધાર",
        siteMeasurements = "સાઇટ માપ",
        pdfBills = "PDF બિલ",
        whatsappReady = "WhatsApp રેડી",
        dueSuffix = "બાકી",
        pendingSuffix = "પેન્ડિંગ",
        quickActionsTitle = "ઝડપી કાર્યો",
        remindersTitle = "રિમાઇન્ડર",
        viewAll = "બધા જુઓ",
        newEstimateCta = "નવો એસ્ટિમેટ",
        tileSs304 = "SS 304",
        tileDomal = "Domal",
        tilePvc = "PVC",
        tilePdfBills = "PDF બિલ",
        tileHisab = "હિસાબ",
        tileProfile = "પ્રોફાઇલ",
        noMatches = "કોઈ મળતો રેકોર્ડ મળ્યો નથી",
        totalPrefix = "કુલ",
        billsTodaySuffix = "બિલ આજે"
    )
    AppLanguage.EN -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        brandSubtitle = "Modasa • Harish & Dinesh",
        searchHint = "Customer, SS 304 railing, Domal, PVC...",
        todaySales = "Today's Sales",
        pendingUdhar = "Pending Udhar",
        siteMeasurements = "Site Measurements",
        pdfBills = "PDF Bills",
        whatsappReady = "WhatsApp Ready",
        dueSuffix = "due",
        pendingSuffix = "pending",
        quickActionsTitle = "Quick Actions",
        remindersTitle = "Reminders",
        viewAll = "View All",
        newEstimateCta = "New Estimate",
        tileSs304 = "SS 304",
        tileDomal = "Domal",
        tilePvc = "PVC",
        tilePdfBills = "PDF Bills",
        tileHisab = "Hisab",
        tileProfile = "Profile",
        noMatches = "No matching records found",
        totalPrefix = "Total",
        billsTodaySuffix = "bills today"
    )
}

@Composable
fun DashboardScreen(
    viewModel: ShopViewModel,
    onNavigateToRoute: (String) -> Unit,
    onBellClick: () -> Unit = { onNavigateToRoute(AppRoutes.REMINDERS) }
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val ds = remember(language) { dashboardStringsFor(language) }
    val ms = remember(language) { menuStringsFor(language) }

    val profile by viewModel.businessProfile.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val balances by viewModel.customerBalances.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val dueReminders by viewModel.dueReminders.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }

    // Live Today vs Yesterday Sales KPI computation from Room
    val (todaySalesAmount, todaySubtitle) = remember(sales, metrics.totalSales, ds) {
        val now = System.currentTimeMillis()
        val todayKey = formatDateKey(now)
        val yestCal = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayKey = formatDateKey(yestCal.timeInMillis)
        val todayList = sales.filter { formatDateKey(it.saleDateMillis) == todayKey }
        val todayTotal = todayList.sumOf { it.totalAmount }
        val yesterdayTotal = sales.filter { formatDateKey(it.saleDateMillis) == yesterdayKey }.sumOf { it.totalAmount }
        val sub = when {
            yesterdayTotal > 0.0 -> {
                val pct = (((todayTotal - yesterdayTotal) / yesterdayTotal) * 100.0).roundToInt()
                val sign = if (pct >= 0) "+" else ""
                "$sign$pct% today"
            }
            todayList.isNotEmpty() -> "${todayList.size} ${ds.billsTodaySuffix}"
            metrics.totalSales > 0.0 -> "${ds.totalPrefix}: ${formatRupees(metrics.totalSales)}"
            else -> "0 ${ds.billsTodaySuffix}"
        }
        Pair(todayTotal, sub)
    }

    val pendingUdharCount = remember(balances) {
        balances.count { it.netUdhar > 0.0 }
    }

    val searchMatches = remember(searchQuery, customers, sales, measurements, ds) {
        val q = searchQuery.trim()
        if (q.isEmpty()) return@remember emptyList<SearchMatchItem>()
        val list = mutableListOf<SearchMatchItem>()

        // Helpful shortcut matches for materials/categories
        if ("ss".contains(q, true) || "304".contains(q, true) || "railing".contains(q, true) || "steel".contains(q, true)) {
            list.add(SearchMatchItem("shortcut_ss", "SS 304 Railing Measurements", "Open measurement calculator", Icons.Filled.Straighten, AppRoutes.MEASUREMENTS))
        }
        if ("domal".contains(q, true) || "alum".contains(q, true) || "glass".contains(q, true) || "window".contains(q, true)) {
            list.add(SearchMatchItem("shortcut_domal", "Domal & Aluminium List", "12/16 Ft optimal pipe list", Icons.Filled.Window, AppRoutes.ALUMINIUM_DOMAL))
        }
        if ("pvc".contains(q, true) || "kitchen".contains(q, true) || "wardrobe".contains(q, true)) {
            list.add(SearchMatchItem("shortcut_pvc", "PVC Kitchen & Interior", "Quick estimates & sheets", Icons.Filled.Kitchen, AppRoutes.ESTIMATES))
        }

        customers.filter {
            it.name.contains(q, true) || it.phone.contains(q, true) || it.address.contains(q, true)
        }.take(3).forEach { c ->
            list.add(SearchMatchItem("c_${c.id}", c.name, c.phone.ifBlank { "Customer Khata" }, Icons.Filled.Person, AppRoutes.KHATA))
        }
        sales.filter {
            it.customerName.contains(q, true) || it.invoiceNumber.contains(q, true)
        }.take(3).forEach { sale ->
            list.add(SearchMatchItem("s_${sale.id}", "${sale.invoiceNumber} • ${sale.customerName}", formatRupees(sale.totalAmount), Icons.Filled.PictureAsPdf, AppRoutes.SALES))
        }
        measurements.filter {
            it.customerName.contains(q, true) || it.materialSpec.contains(q, true) || it.siteLocation.contains(q, true)
        }.take(3).forEach { m ->
            val route = if (m.category.contains("ALUMINIUM", true)) AppRoutes.MEASUREMENTS_BALCONY else AppRoutes.MEASUREMENTS
            list.add(SearchMatchItem("m_${m.id}", m.customerName.ifBlank { "Site" }, m.materialSpec.ifBlank { m.siteLocation }, Icons.Filled.Straighten, route))
        }
        list.take(6)
    }

    val heroSlides = remember(ds) {
        listOf(
            HeroSlide(
                title = "SS 304 Railings & PVC Kitchen",
                subtitle = "12mm Glass • Quick Estimates",
                ctaLabel = ds.newEstimateCta,
                imageRes = R.drawable.img_steel_railing_1797359451513,
                targetRoute = AppRoutes.ESTIMATES
            ),
            HeroSlide(
                title = "Domal Windows & 12mm Glass",
                subtitle = "12 / 16 Ft Optimal Pipe • PDF List",
                ctaLabel = ds.newEstimateCta,
                imageRes = R.drawable.img_domal_glass_banner_1798434308558,
                targetRoute = AppRoutes.ALUMINIUM_DOMAL
            ),
            HeroSlide(
                title = "Modular PVC Kitchen",
                subtitle = "Waterproof Realplast & RAMA Sheets",
                ctaLabel = ds.newEstimateCta,
                imageRes = R.drawable.img_pvc_kitchen_1797359449450,
                targetRoute = AppRoutes.ESTIMATES
            )
        )
    }

    val quickTiles = remember(ds) {
        listOf(
            DashboardQuickTile(ds.tileSs304, Icons.Filled.Straighten, EspressoBronzeStart, WarmPillSurface, AppRoutes.MEASUREMENTS),
            DashboardQuickTile(ds.tileDomal, Icons.Filled.Window, BrushedGold, GoldContainerLight, AppRoutes.ALUMINIUM_DOMAL),
            DashboardQuickTile(ds.tilePvc, Icons.Filled.Kitchen, CopperBrass, CopperContainer, AppRoutes.ESTIMATES),
            DashboardQuickTile(ds.tilePdfBills, Icons.Filled.PictureAsPdf, CrispAlertRed, CrispAlertRedBg, AppRoutes.SALES),
            DashboardQuickTile(ds.tileHisab, Icons.Filled.AccountBalanceWallet, CreditGreen, CreditGreenBg, AppRoutes.KHATA),
            DashboardQuickTile(ds.tileProfile, Icons.Filled.Person, EspressoBronzeStart, WarmPillSurface, AppRoutes.BACKUP)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Edge-to-Edge Rounded Espresso Bronze Header + AS Gold Monogram + Bell + Pill Search Bar
        item {
            EspressoDashboardHeader(
                shopTitle = ds.brandTitle,
                shopSubtitle = ds.brandSubtitle,
                customLogoPath = profile.customLogoPath,
                unreadCount = unreadReminderCount,
                searchQuery = searchQuery,
                searchPlaceholder = ds.searchHint,
                onSearchQueryChange = { searchQuery = it },
                onClearSearch = { searchQuery = "" },
                onProfileClick = { onNavigateToRoute(AppRoutes.BACKUP) },
                onBellClick = onBellClick
            )
        }

        // Live Search Results Tray (only when user types in search bar)
        if (searchQuery.isNotBlank()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("dashboard_search_results"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.55f))
                ) {
                    if (searchMatches.isEmpty()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(ds.noMatches, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            searchMatches.forEachIndexed { idx, match ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            searchQuery = ""
                                            onNavigateToRoute(match.route)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(match.icon, contentDescription = null, tint = EspressoBronzeStart, modifier = Modifier.size(19.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(match.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(match.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BrushedGold, modifier = Modifier.size(18.dp))
                                }
                                if (idx < searchMatches.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Auto-Sliding Hero Banner Card
        item {
            AutoSlidingHeroBanner(
                slides = heroSlides,
                onCtaClick = { route -> onNavigateToRoute(route) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 3. 2x2 Compact High-Contrast KPI Grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EspressoKpiCard(
                        title = ds.todaySales,
                        value = formatRupees(todaySalesAmount),
                        subtitle = todaySubtitle,
                        subtitleColor = CreditGreen,
                        icon = Icons.Filled.TrendingUp,
                        iconTint = EspressoBronzeStart,
                        iconBg = WarmPillSurface,
                        onClick = { onNavigateToRoute(AppRoutes.SALES) },
                        modifier = Modifier.weight(1f).testTag("kpi_today_sales")
                    )
                    EspressoKpiCard(
                        title = ds.pendingUdhar,
                        value = formatRupees(metrics.totalUdhar),
                        subtitle = "$pendingUdharCount ${ds.dueSuffix}",
                        subtitleColor = CrispAlertRed,
                        icon = Icons.Filled.AccountBalanceWallet,
                        iconTint = CrispAlertRed,
                        iconBg = CrispAlertRedBg,
                        onClick = { onNavigateToRoute(AppRoutes.KHATA) },
                        modifier = Modifier.weight(1f).testTag("kpi_pending_udhar")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EspressoKpiCard(
                        title = ds.siteMeasurements,
                        value = "${measurements.size}",
                        subtitle = "${measurements.size} ${ds.pendingSuffix}",
                        subtitleColor = BrushedGold,
                        icon = Icons.Filled.Straighten,
                        iconTint = BrushedGold,
                        iconBg = GoldContainerLight,
                        onClick = { onNavigateToRoute(AppRoutes.MEASUREMENTS) },
                        modifier = Modifier.weight(1f).testTag("kpi_site_measurements")
                    )
                    EspressoKpiCard(
                        title = ds.pdfBills,
                        value = "${sales.size}",
                        subtitle = ds.whatsappReady,
                        subtitleColor = SyncOnlineTeal,
                        icon = Icons.Filled.PictureAsPdf,
                        iconTint = SyncOnlineTeal,
                        iconBg = SyncOnlineBg,
                        onClick = { onNavigateToRoute(AppRoutes.SALES) },
                        modifier = Modifier.weight(1f).testTag("kpi_pdf_bills")
                    )
                }
            }
        }

        // 4. 3x2 Quick Action Tiles (SS 304, Domal, PVC, PDF Bills, Hisab, Profile)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = ds.quickActionsTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickTiles.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { tile ->
                                QuickActionTileCard(
                                    tile = tile,
                                    onClick = { onNavigateToRoute(tile.route) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Compact Reminders Section with Snooze 1h & Mark Done
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ds.remindersTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (unreadReminderCount > 0) {
                        RedNumericBadge(count = unreadReminderCount)
                    }
                }
                TextButton(
                    onClick = { onNavigateToRoute(AppRoutes.REMINDERS) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = ds.viewAll,
                        color = BrushedGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (dueReminders.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CreditGreenBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CreditGreen, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = ms.noDueReminders,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            items(dueReminders.take(3), key = { "dash_rem_${it.id}" }) { item ->
                ReminderActionCard(
                    item = item,
                    snoozeLabel = ms.snooze1h,
                    doneLabel = ms.markDone,
                    onOpen = { onNavigateToRoute(item.targetRoute) },
                    onSnooze = { viewModel.snoozeRemindersOneHour() },
                    onMarkDone = { viewModel.markReminderDone(item.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun EspressoDashboardHeader(
    shopTitle: String,
    shopSubtitle: String,
    customLogoPath: String?,
    unreadCount: Int,
    searchQuery: String,
    searchPlaceholder: String,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onProfileClick: () -> Unit,
    onBellClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = EspressoBronzeGradient,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onProfileClick)
                    .testTag("dashboard_header_logo")
            ) {
                BusinessLogoAvatar(
                    customLogoPath = customLogoPath,
                    contentDescription = shopTitle,
                    size = 46.dp,
                    showCameraButton = false
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onProfileClick),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = shopTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = shopSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = BrushedGoldLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ReminderBellBadgeButton(
                dueCount = unreadCount,
                onClick = onBellClick,
                iconTint = BrushedGoldLight,
                showContainer = true
            )
        }

        // Compact Pill Search Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("dashboard_search_bar"),
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.55f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = EspressoBronzeStart,
                    modifier = Modifier.size(20.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = searchPlaceholder,
                            color = EspressoMutedText,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(EspressoBronzeStart),
                        textStyle = TextStyle(
                            color = EspressoInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClearSearch),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = EspressoMutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSlidingHeroBanner(
    slides: List<HeroSlide>,
    onCtaClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(pagerState, isDragged, slides.size) {
        if (slides.size <= 1) return@LaunchedEffect
        while (!isDragged) {
            delay(4500)
            val next = (pagerState.currentPage + 1) % slides.size
            pagerState.animateScrollToPage(next)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_banner"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(158.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val slide = slides[page]
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = slide.imageRes),
                        contentDescription = slide.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        HeroBronzeOverlayStart,
                                        HeroBronzeOverlayMid,
                                        HeroBronzeOverlayEnd
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.84f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = slide.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 18.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = slide.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = BrushedGoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Space reserved for indicators below overlay
                            Spacer(modifier = Modifier.width(64.dp))
                            Button(
                                onClick = { onCtaClick(slide.targetRoute) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrushedGold,
                                    contentColor = EspressoBronzeEnd
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hero_new_estimate_cta")
                            ) {
                                Text(
                                    text = slide.ctaLabel,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Slide indicators anchored cleanly bottom-left
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 20.dp else 7.dp,
                        label = "hero_dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (selected) BrushedGoldLight else Color.White.copy(alpha = 0.45f))
                    )
                }
            }
        }
    }
}

@Composable
private fun EspressoKpiCard(
    title: String,
    value: String,
    subtitle: String,
    subtitleColor: Color,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(19.dp))
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoMetricLarge.copy(fontSize = 21.sp, lineHeight = 25.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTileCard(
    tile: DashboardQuickTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag("quick_action_${tile.route}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tile.iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.label,
                    tint = tile.iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
