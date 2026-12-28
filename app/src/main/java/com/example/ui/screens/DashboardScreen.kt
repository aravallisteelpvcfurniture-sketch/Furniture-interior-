package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.CleanMosaicHeroSlider
import com.example.ui.components.DarkMetallicCurvedHeader
import com.example.ui.components.RedNumericBadge
import com.example.ui.theme.*
import com.example.util.formatDateKey
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel
import java.util.Calendar
import kotlin.math.roundToInt

private data class DashboardQuickTile(
    val label: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val route: String,
    val subtitle: String? = null
)

private data class DashboardStrings(
    val brandTitle: String,
    val todaySales: String,
    val pendingUdhar: String,
    val siteMeasurements: String,
    val siteMeasurementsSub: String,
    val pdfBills: String,
    val whatsappReady: String,
    val dueSuffix: String,
    val quickActionsTitle: String,
    val remindersTitle: String,
    val viewAll: String,
    val newEstimateCta: String,
    val tileRailing: String,
    val tileWindows: String,
    val tilePvcFurniture: String,
    val tileStaff: String,
    val tileCarpenter: String,
    val tileReport: String,
    val tileAiAssistant: String,
    val tileAiSubtitle: String,
    val totalPrefix: String,
    val billsTodaySuffix: String,
    val heroPrimaryTitle: String,
    val heroPrimarySubtitle: String,
    val heroSecondaryTitle: String,
    val heroSecondarySubtitle: String,
    val heroThirdTitle: String,
    val heroThirdSubtitle: String
)

private fun dashboardStringsFor(lang: AppLanguage): DashboardStrings = when (lang) {
    AppLanguage.HI -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        todaySales = "आज की बिक्री",
        pendingUdhar = "बकाया उधार",
        siteMeasurements = "साइट माप",
        siteMeasurementsSub = "SS 304 / PVC",
        pdfBills = "PDF बिल",
        whatsappReady = "WhatsApp रेडी",
        dueSuffix = "बाकी",
        quickActionsTitle = "त्वरित कार्य",
        remindersTitle = "रिमाइंडर",
        viewAll = "सभी देखें",
        newEstimateCta = "नया एस्टीमेट",
        tileRailing = "रेलिंग",
        tileWindows = "खिड़कियाँ",
        tilePvcFurniture = "PVC फ़र्नीचर",
        tileStaff = "स्टाफ़",
        tileCarpenter = "कारपेंटर",
        tileReport = "दैनिक/मासिक रिपोर्ट",
        tileAiAssistant = "AI शॉप असिस्टेंट",
        tileAiSubtitle = "कोटेशन, रेट और स्मार्ट बिज़नेस मदद",
        totalPrefix = "कुल",
        billsTodaySuffix = "बिल आज",
        heroPrimaryTitle = "SS 304 रेलिंग और PVC किचन",
        heroPrimarySubtitle = "12mm ग्लास • त्वरित एस्टीमेट",
        heroSecondaryTitle = "Domal विंडो और 12mm ग्लास",
        heroSecondarySubtitle = "12 / 16 फ़ीट पाइप • PDF लिस्ट",
        heroThirdTitle = "मॉड्यूलर PVC किचन",
        heroThirdSubtitle = "वाटरप्रूफ़ Realplast और RAMA शीट"
    )
    AppLanguage.GU -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        todaySales = "આજનું વેચાણ",
        pendingUdhar = "બાકી ઉધાર",
        siteMeasurements = "સાઇટ માપ",
        siteMeasurementsSub = "SS 304 / PVC",
        pdfBills = "PDF બિલ",
        whatsappReady = "WhatsApp રેડી",
        dueSuffix = "બાકી",
        quickActionsTitle = "ઝડપી કાર્યો",
        remindersTitle = "રિમાઇન્ડર",
        viewAll = "બધા જુઓ",
        newEstimateCta = "નવો એસ્ટિમેટ",
        tileRailing = "રેલિંગ",
        tileWindows = "બારીઓ",
        tilePvcFurniture = "PVC ફર્નિચર",
        tileStaff = "સ્ટાફ",
        tileCarpenter = "કારપેન્ટર",
        tileReport = "દૈનિક/માસિક રિપોર્ટ",
        tileAiAssistant = "AI શોપ આસિસ્ટન્ટ",
        tileAiSubtitle = "ક્વોટેશન, રેટ અને સ્માર્ટ બિઝનેસ મદદ",
        totalPrefix = "કુલ",
        billsTodaySuffix = "બિલ આજે",
        heroPrimaryTitle = "SS 304 રેલિંગ અને PVC કિચન",
        heroPrimarySubtitle = "12mm ગ્લાસ • ઝડપી એસ્ટિમેટ",
        heroSecondaryTitle = "Domal વિન્ડો અને 12mm ગ્લાસ",
        heroSecondarySubtitle = "12 / 16 ફૂટ પાઇપ • PDF લિસ્ટ",
        heroThirdTitle = "મોડ્યુલર PVC કિચન",
        heroThirdSubtitle = "વોટરપ્રૂફ Realplast અને RAMA શીટ"
    )
    AppLanguage.EN -> DashboardStrings(
        brandTitle = "Aravalli Steel & PVC",
        todaySales = "Today's Sales",
        pendingUdhar = "Pending Udhar",
        siteMeasurements = "Site Measurements",
        siteMeasurementsSub = "SS 304 / PVC",
        pdfBills = "PDF Bills",
        whatsappReady = "WhatsApp Ready",
        dueSuffix = "due",
        quickActionsTitle = "Quick Actions",
        remindersTitle = "Reminders",
        viewAll = "View All",
        newEstimateCta = "New Estimate",
        tileRailing = "Railing",
        tileWindows = "Windows",
        tilePvcFurniture = "PVC Furniture",
        tileStaff = "Staff",
        tileCarpenter = "Carpenter",
        tileReport = "Daily/Monthly Report",
        tileAiAssistant = "AI Shop Assistant",
        tileAiSubtitle = "Quotes, pricing & instant shop insights",
        totalPrefix = "Total",
        billsTodaySuffix = "bills today",
        heroPrimaryTitle = "SS 304 Railings & PVC Kitchen",
        heroPrimarySubtitle = "12mm Glass • Quick Estimates",
        heroSecondaryTitle = "Domal Windows & 12mm Glass",
        heroSecondarySubtitle = "12 / 16 Ft Optimal Pipe • PDF List",
        heroThirdTitle = "Modular PVC Kitchen",
        heroThirdSubtitle = "Waterproof Realplast & RAMA Sheets"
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

    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val balances by viewModel.customerBalances.collectAsStateWithLifecycle()
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val dueReminders by viewModel.dueReminders.collectAsStateWithLifecycle()
    val unreadReminderCount by viewModel.unreadReminderCount.collectAsStateWithLifecycle()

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

    val heroImages = remember {
        listOf(
            R.drawable.img_steel_railing_1797359451513,
            R.drawable.img_domal_glass_banner_1798434308558,
            R.drawable.img_pvc_kitchen_1797359449450
        )
    }

    // Exact 7 requested quick-action tiles ONLY
    val primaryQuickTiles = remember(ds) {
        listOf(
            DashboardQuickTile(ds.tileRailing, Icons.Filled.Straighten, MorningGloryBlueDark, SoftSkySurface, AppRoutes.MEASUREMENTS),
            DashboardQuickTile(ds.tileWindows, Icons.Filled.Window, Color(0xFFB45309), GoldContainerLight, AppRoutes.ALUMINIUM_DOMAL),
            DashboardQuickTile(ds.tilePvcFurniture, Icons.Filled.Kitchen, MorningGloryBlue, Color(0xFFE0E7FF), AppRoutes.ESTIMATES),
            DashboardQuickTile(ds.tileStaff, Icons.Filled.Groups, SyncOnlineTeal, SyncOnlineBg, AppRoutes.STAFF),
            DashboardQuickTile(ds.tileCarpenter, Icons.Filled.Handyman, CopperBrass, CopperContainer, AppRoutes.CARPENTER),
            DashboardQuickTile(ds.tileReport, Icons.Filled.Assessment, CreditGreen, CreditGreenBg, AppRoutes.REPORTS)
        )
    }

    val aiAssistantTile = remember(ds) {
        DashboardQuickTile(
            label = ds.tileAiAssistant,
            subtitle = ds.tileAiSubtitle,
            icon = Icons.Filled.AutoAwesome,
            iconTint = BrushedGoldLight,
            iconBg = MorningGloryBlueDark,
            route = AppRoutes.AI_ASSISTANT
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen")
    ) {
        // 1. Extended Dark Metallic Curved Top Header (non-interactive branding + bell only)
        DarkMetallicCurvedHeader(
            unreadCount = unreadReminderCount,
            onBellClick = onBellClick
        )

        // Scrollable Dashboard Body directly below the curved metallic wave border
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 2. Clean Full-Bleed Mosaic Hero Slider (no tints, no text, no buttons)
            item {
                CleanMosaicHeroSlider(
                    imageResList = heroImages,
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
                        MorningGloryKpiCard(
                            title = ds.todaySales,
                            value = formatRupees(todaySalesAmount),
                            subtitle = todaySubtitle,
                            subtitleColor = CreditGreen,
                            icon = Icons.Filled.TrendingUp,
                            iconTint = MorningGloryBlueDark,
                            iconBg = SoftSkySurface,
                            onClick = { onNavigateToRoute(AppRoutes.SALES) },
                            modifier = Modifier.weight(1f).testTag("kpi_today_sales")
                        )
                        MorningGloryKpiCard(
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
                        MorningGloryKpiCard(
                            title = ds.siteMeasurements,
                            value = "${measurements.size}",
                            subtitle = ds.siteMeasurementsSub,
                            subtitleColor = MorningGloryBlue,
                            icon = Icons.Filled.Straighten,
                            iconTint = Color(0xFFB45309),
                            iconBg = GoldContainerLight,
                            onClick = { onNavigateToRoute(AppRoutes.MEASUREMENTS) },
                            modifier = Modifier.weight(1f).testTag("kpi_site_measurements")
                        )
                        MorningGloryKpiCard(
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

            // 4. Exact 7 Quick-Action Tiles (3 + 3 grid + featured AI Shop Assistant card)
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = ds.quickActionsTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        primaryQuickTiles.chunked(3).forEach { rowItems ->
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
                        AiAssistantQuickTileCard(
                            tile = aiAssistantTile,
                            onClick = { onNavigateToRoute(aiAssistantTile.route) }
                        )
                    }
                }
            }

            // 5. Reminders List with Instant "Mark Done" & "Snooze 1h"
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
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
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
                            color = MorningGloryBlueDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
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
}

@Composable
private fun MorningGloryKpiCard(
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
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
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
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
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
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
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
            .heightIn(min = 96.dp)
            .testTag("quick_action_${tile.route}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tile.iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.label,
                    tint = tile.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AiAssistantQuickTileCard(
    tile: DashboardQuickTile,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = SoftSkySurface,
        border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.65f)),
        shadowElevation = 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .testTag("quick_action_${tile.route}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(MorningGloryBlueDark, MorningGloryBlue)
                        )
                    )
                    .border(1.dp, BrushedGold.copy(alpha = 0.70f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.label,
                    tint = BrushedGoldLight,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tile.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MorningGloryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                tile.subtitle?.let { sub ->
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MorningGloryMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MorningGloryBlueDark,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
