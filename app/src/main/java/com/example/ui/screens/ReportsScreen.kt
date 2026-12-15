package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.MonthlyComparisonBarChart
import com.example.ui.theme.*
import com.example.util.*
import com.example.viewmodel.ShopViewModel
import java.util.Calendar

@Composable
fun ReportsScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val chartPoints by viewModel.monthlyChartPoints.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daily, 1 = Monthly
    var dayOffset by remember { mutableIntStateOf(0) }
    var monthOffset by remember { mutableIntStateOf(0) }

    val selectedCal = remember(selectedTab, dayOffset, monthOffset) {
        Calendar.getInstance().apply {
            if (selectedTab == 0) add(Calendar.DAY_OF_YEAR, dayOffset)
            else add(Calendar.MONTH, monthOffset)
        }
    }
    val selectedKey = if (selectedTab == 0) formatDateKey(selectedCal.timeInMillis) else formatMonthKey(selectedCal.timeInMillis)
    val periodLabel = if (selectedTab == 0) formatDate(selectedCal.timeInMillis) else formatMonthDisplay(selectedCal.timeInMillis)

    val filteredSales = remember(sales, selectedTab, selectedKey) {
        sales.filter {
            val k = if (selectedTab == 0) formatDateKey(it.saleDateMillis) else formatMonthKey(it.saleDateMillis)
            k == selectedKey
        }
    }
    val filteredReceived = remember(payments, selectedTab, selectedKey) {
        payments.filter {
            it.type == "RECEIVED" &&
                (if (selectedTab == 0) formatDateKey(it.dateMillis) else formatMonthKey(it.dateMillis)) == selectedKey
        }
    }
    val filteredExpenses = remember(expenses, selectedTab, selectedKey) {
        expenses.filter {
            (if (selectedTab == 0) formatDateKey(it.dateMillis) else formatMonthKey(it.dateMillis)) == selectedKey
        }
    }

    val periodSalesTotal = filteredSales.sumOf { it.totalAmount }
    val periodReceivedTotal = filteredReceived.sumOf { it.amount }
    val periodExpensesTotal = filteredExpenses.sumOf { it.amount }
    val periodNetCashflow = periodReceivedTotal - periodExpensesTotal

    Column(modifier = Modifier.fillMaxSize().testTag("reports_screen")) {
        TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.dailyReport) }, modifier = Modifier.testTag("tab_daily_report"))
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.monthlyReport) }, modifier = Modifier.testTag("tab_monthly_report"))
        }

        // Date / Month Navigator
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { if (selectedTab == 0) dayOffset-- else monthOffset-- }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous")
                }
                Text(periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = { if (selectedTab == 0) dayOffset++ else monthOffset++ }) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next")
                    }
                    FilledTonalIconButton(
                        onClick = {
                            PdfGenerator.shareReportPdf(
                                context = context,
                                reportTitle = if (selectedTab == 0) s.dailyReport else s.monthlyReport,
                                periodLabel = periodLabel,
                                totalSales = periodSalesTotal,
                                totalReceived = periodReceivedTotal,
                                totalExpenses = periodExpensesTotal,
                                netCashflow = periodNetCashflow,
                                billsCount = filteredSales.size,
                                shop = shop
                            )
                        },
                        modifier = Modifier.testTag("share_report_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = s.exportReportPdf)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricKpiCard(
                        title = s.totalSale,
                        value = formatRupees(periodSalesTotal),
                        subtitle = "${filteredSales.size} ${s.billsCount}",
                        icon = Icons.Filled.TrendingUp,
                        accentColor = AravalliNavy,
                        accentBg = AravalliNavyContainer,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiCard(
                        title = s.cashInflow,
                        value = formatRupees(periodReceivedTotal),
                        icon = Icons.Filled.ArrowDownward,
                        accentColor = CreditGreen,
                        accentBg = CreditGreenBg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricKpiCard(
                        title = s.cashOutflow,
                        value = formatRupees(periodExpensesTotal),
                        icon = Icons.Filled.ArrowUpward,
                        accentColor = ExpenseAmber,
                        accentBg = ExpenseAmberBg,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiCard(
                        title = s.netProfit,
                        value = formatRupees(periodNetCashflow),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = if (periodNetCashflow >= 0) CreditGreen else UdharRed,
                        accentBg = if (periodNetCashflow >= 0) CreditGreenBg else UdharRedBg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedTab == 1) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(s.monthlyOverview, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            MonthlyComparisonBarChart(points = chartPoints)
                        }
                    }
                }
            }

            item {
                Text("${s.customerSales} (${filteredSales.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            if (filteredSales.isEmpty()) {
                item { EmptyStateCard(icon = Icons.Filled.Assessment, message = s.noRecordsYet) }
            } else {
                items(filteredSales, key = { "rep_sale_${it.id}" }) { sale ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sale.invoiceNumber} • ${sale.customerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(formatDate(sale.saleDateMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatRupees(sale.totalAmount), style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (filteredExpenses.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("${s.purchaseExpenses} (${filteredExpenses.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                items(filteredExpenses, key = { "rep_exp_${it.id}" }) { exp ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${exp.entryType} • ${exp.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("-${formatRupees(exp.amount)}", style = MonoMetricMedium, color = ExpenseAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
