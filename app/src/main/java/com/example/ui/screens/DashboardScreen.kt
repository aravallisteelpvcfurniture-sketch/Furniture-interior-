package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.localization.LocalAppStrings
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.formatDate
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel

@Composable
fun DashboardScreen(
    viewModel: ShopViewModel,
    onNavigateToRoute: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val chartPoints by viewModel.monthlyChartPoints.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val balances by viewModel.customerBalances.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()

    val topUdhar = remember(balances) {
        balances.filter { it.netUdhar > 0.0 }.sortedByDescending { it.netUdhar }.take(4)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded Showroom Hero Banner
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_workshop_1797359448599),
                        contentDescription = s.businessName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        AravalliNavyDark.copy(alpha = 0.92f),
                                        AravalliNavy.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_aravalli_brand_logo),
                                    contentDescription = s.appTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shop?.shopName?.ifBlank { s.businessName } ?: s.businessName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = shop?.shopLocation?.ifBlank { s.businessLocation } ?: s.businessLocation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CopperBrassLight
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = s.netProfit,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = formatRupees(metrics.netCashflow),
                                    style = MonoMetricLarge,
                                    color = if (metrics.netCashflow >= 0) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                                )
                            }
                            FilledTonalButton(
                                onClick = { onNavigateToRoute("sales") },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = CopperBrass,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("dashboard_new_bill_button")
                            ) {
                                Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.newBill)
                            }
                        }
                    }
                }
            }
        }

        // 4 Core Accounting KPIs (2x2 Bento Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricKpiCard(
                        title = s.totalSale,
                        value = formatRupees(metrics.totalSales),
                        subtitle = "${metrics.billsCount} ${s.billsCount}",
                        icon = Icons.Filled.TrendingUp,
                        accentColor = AravalliNavy,
                        accentBg = AravalliNavyContainer,
                        onClick = { onNavigateToRoute("sales") },
                        modifier = Modifier.weight(1f).testTag("kpi_total_sale")
                    )
                    MetricKpiCard(
                        title = s.received,
                        value = formatRupees(metrics.totalReceived),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = CreditGreen,
                        accentBg = CreditGreenBg,
                        onClick = { onNavigateToRoute("khata") },
                        modifier = Modifier.weight(1f).testTag("kpi_received")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricKpiCard(
                        title = s.udharDue,
                        value = formatRupees(metrics.totalUdhar),
                        subtitle = "${topUdhar.size} ${s.customers}",
                        icon = Icons.Filled.CurrencyRupee,
                        accentColor = UdharRed,
                        accentBg = UdharRedBg,
                        onClick = { onNavigateToRoute("khata") },
                        modifier = Modifier.weight(1f).testTag("kpi_udhar")
                    )
                    MetricKpiCard(
                        title = s.expenses,
                        value = formatRupees(metrics.totalExpenses),
                        icon = Icons.Filled.ShoppingBag,
                        accentColor = ExpenseAmber,
                        accentBg = ExpenseAmberBg,
                        onClick = { onNavigateToRoute("expenses") },
                        modifier = Modifier.weight(1f).testTag("kpi_expenses")
                    )
                }
            }
        }

        // Quick Actions Strip
        item {
            SectionHeader(title = s.quickActions)
            Spacer(Modifier.height(8.dp))
            val actions = listOf(
                QuickActionItem(s.aiAssistantTitle, Icons.Filled.AutoAwesome, CopperBrass, "ai_assistant"),
                QuickActionItem(s.steelRailing, Icons.Filled.Straighten, AravalliNavy, "measurements"),
                QuickActionItem(s.aluminiumBalcony, Icons.Filled.Window, BrushedSteel, "measurements_balcony"),
                QuickActionItem(s.interiorEstimate, Icons.Filled.Kitchen, CopperBrass, "estimates"),
                QuickActionItem(s.reportsTitle, Icons.Filled.Assessment, SyncOnlineTeal, "reports"),
                QuickActionItem(s.staffAttendance, Icons.Filled.Groups, BrushedSteel, "staff"),
                QuickActionItem(s.carpenterWork, Icons.Filled.Carpenter, ExpenseAmber, "carpenter"),
                QuickActionItem(s.backupRestore, Icons.Filled.Backup, CreditGreen, "backup")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(actions) { item ->
                    Surface(
                        onClick = { onNavigateToRoute(item.route) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.width(118.dp).testTag("quick_action_${item.route}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(item.color.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(item.icon, contentDescription = item.label, tint = item.color, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                minLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 6-Month Sales vs Expenses Chart
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.monthlyOverview, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot(color = MaterialTheme.colorScheme.primary, label = s.navSales)
                            LegendDot(color = CopperBrass, label = s.expenses)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    MonthlyComparisonBarChart(points = chartPoints)
                }
            }
        }

        // Top Udhar Alerts
        if (topUdhar.isNotEmpty()) {
            item {
                SectionHeader(
                    title = s.pendingUdharAlerts,
                    actionLabel = s.udharKhata,
                    onAction = { onNavigateToRoute("khata") }
                )
            }
            items(topUdhar, key = { "udhar_${it.customer.id}" }) { summary ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRoute("khata") },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, UdharRed.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(UdharRedBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = summary.customer.name.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = UdharRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(summary.customer.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (summary.customer.phone.isNotBlank()) {
                                Text(summary.customer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = formatRupees(summary.netUdhar),
                            style = MonoMetricMedium,
                            color = UdharRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Recent Sales
        item {
            SectionHeader(
                title = s.recentSales,
                actionLabel = s.navSales,
                onAction = { onNavigateToRoute("sales") }
            )
        }
        if (sales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    message = s.noRecordsYet,
                    actionLabel = s.newBill,
                    onAction = { onNavigateToRoute("sales") }
                )
            }
        } else {
            items(sales.take(5), key = { "recent_${it.id}" }) { sale ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRoute("sales") },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sale.invoiceNumber} • ${sale.customerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${formatDate(sale.saleDateMillis)} • ${sale.paymentMode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatRupees(sale.totalAmount), style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (sale.dueAmount > 0) "${s.due}: ${formatRupees(sale.dueAmount)}" else s.settled,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sale.dueAmount > 0) UdharRed else CreditGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val route: String
)

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
