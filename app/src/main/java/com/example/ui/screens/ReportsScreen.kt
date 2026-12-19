package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SaleEntity
import com.example.localization.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.*
import com.example.viewmodel.ShopViewModel

private enum class ActiveDatePickerTarget {
    DAILY,
    MONTHLY_FROM,
    MONTHLY_TO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daily Report, 1 = Monthly Report
    var dailyDateMillis by remember { mutableLongStateOf(ReportPeriodUtils.startOfDayMillis(System.currentTimeMillis())) }

    val initialMonthRange = remember { ReportPeriodUtils.currentMonthRange() }
    var fromDateMillis by remember { mutableLongStateOf(initialMonthRange.first) }
    var toDateMillis by remember { mutableLongStateOf(initialMonthRange.second) }

    var activePicker by remember { mutableStateOf<ActiveDatePickerTarget?>(null) }

    val periodLabel = remember(selectedTab, dailyDateMillis, fromDateMillis, toDateMillis) {
        if (selectedTab == 0) {
            formatDate(dailyDateMillis)
        } else {
            val low = minOf(fromDateMillis, toDateMillis)
            val high = maxOf(fromDateMillis, toDateMillis)
            "${formatDate(low)} to ${formatDate(high)}"
        }
    }

    val filteredSales = remember(sales, selectedTab, dailyDateMillis, fromDateMillis, toDateMillis) {
        if (selectedTab == 0) {
            ReportPeriodUtils.filterSalesForDaily(sales, dailyDateMillis)
        } else {
            ReportPeriodUtils.filterSalesForRange(sales, fromDateMillis, toDateMillis)
        }
    }

    val filteredReceived = remember(payments, selectedTab, dailyDateMillis, fromDateMillis, toDateMillis) {
        if (selectedTab == 0) {
            ReportPeriodUtils.filterReceivedForDaily(payments, dailyDateMillis)
        } else {
            ReportPeriodUtils.filterReceivedForRange(payments, fromDateMillis, toDateMillis)
        }
    }

    val filteredExpenses = remember(expenses, selectedTab, dailyDateMillis, fromDateMillis, toDateMillis) {
        if (selectedTab == 0) {
            ReportPeriodUtils.filterExpensesForDaily(expenses, dailyDateMillis)
        } else {
            ReportPeriodUtils.filterExpensesForRange(expenses, fromDateMillis, toDateMillis)
        }
    }

    val groupedSales = remember(filteredSales) {
        ReportPeriodUtils.groupSalesByDate(filteredSales)
    }

    val periodSalesTotal = filteredSales.sumOf { it.totalAmount }
    val periodReceivedTotal = filteredReceived.sumOf { it.amount }
    val periodExpensesTotal = filteredExpenses.sumOf { it.amount }
    val periodNetCashflow = periodReceivedTotal - periodExpensesTotal

    fun triggerDetailedPdfExport() {
        PdfGenerator.printOrShareDetailedReportPdf(
            context = context,
            isDaily = selectedTab == 0,
            periodLabel = periodLabel,
            groupedSales = groupedSales,
            expenses = filteredExpenses,
            totalSales = periodSalesTotal,
            totalReceived = periodReceivedTotal,
            totalExpenses = periodExpensesTotal,
            netCashflow = periodNetCashflow,
            billsCount = filteredSales.size,
            shop = shop
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ReportCanvasCream)
            .testTag("reports_screen")
    ) {
        // Two Tabs: Daily Report & Monthly Report (#111827 active accent)
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = SurfaceWhite,
            contentColor = AppleDarkInk,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        height = 3.dp,
                        color = AppleDarkInk
                    )
                }
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                selectedContentColor = AppleDarkInk,
                unselectedContentColor = AppleTextMuted,
                text = {
                    Text(
                        text = s.dailyReport,
                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("tab_daily_report")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                selectedContentColor = AppleDarkInk,
                unselectedContentColor = AppleTextMuted,
                text = {
                    Text(
                        text = s.monthlyReport,
                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("tab_monthly_report")
            )
        }

        // Date / Range Switcher + Compact PDF Icon Button
        Surface(
            color = SurfaceWhite,
            border = BorderStroke(1.dp, AppleBorderLight),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedTab == 0) {
                            dailyDateMillis = ReportPeriodUtils.shiftDay(dailyDateMillis, -1)
                        } else {
                            val shifted = ReportPeriodUtils.shiftFullMonthRange(fromDateMillis, -1)
                            fromDateMillis = shifted.first
                            toDateMillis = shifted.second
                        }
                    },
                    modifier = Modifier.testTag("report_prev_period")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronLeft,
                        contentDescription = "Previous",
                        tint = AppleDarkInk
                    )
                }

                if (selectedTab == 0) {
                    // Single-date switcher ("< 18 Dec 2026 >")
                    Surface(
                        onClick = { activePicker = ActiveDatePickerTarget.DAILY },
                        shape = RoundedCornerShape(10.dp),
                        color = AppleSurfaceMuted,
                        border = BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("report_daily_date_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = formatDate(dailyDateMillis),
                                color = AppleDarkInk,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    // Monthly Range switcher: "< [From Date] to [To Date] >" side-by-side
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DateRangeChipButton(
                            text = formatDate(fromDateMillis),
                            onClick = { activePicker = ActiveDatePickerTarget.MONTHLY_FROM },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_from_date_button")
                        )
                        Text(
                            text = "to",
                            color = AppleTextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                        DateRangeChipButton(
                            text = formatDate(toDateMillis),
                            onClick = { activePicker = ActiveDatePickerTarget.MONTHLY_TO },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_to_date_button")
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (selectedTab == 0) {
                            dailyDateMillis = ReportPeriodUtils.shiftDay(dailyDateMillis, 1)
                        } else {
                            val shifted = ReportPeriodUtils.shiftFullMonthRange(fromDateMillis, 1)
                            fromDateMillis = shifted.first
                            toDateMillis = shifted.second
                        }
                    },
                    modifier = Modifier.testTag("report_next_period")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Next",
                        tint = AppleDarkInk
                    )
                }

                Spacer(Modifier.width(2.dp))

                FilledIconButton(
                    onClick = { triggerDetailedPdfExport() },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = AppleDarkInk,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("share_report_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = s.exportReportPdf,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Scrollable KPI Grid & Customer Sales List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2x2 KPI Grid (No extra Download/Share buttons below KPI cards)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ReportKpiCard(
                        title = s.totalSale,
                        value = formatRupees(periodSalesTotal),
                        subtitle = "${filteredSales.size} ${s.billsCount}",
                        icon = Icons.Filled.TrendingUp,
                        accentColor = AppleDarkInk,
                        accentBg = AppleSurfacePill,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_kpi_total_sale")
                    )
                    ReportKpiCard(
                        title = s.cashInflow,
                        value = formatRupees(periodReceivedTotal),
                        icon = Icons.Filled.ArrowDownward,
                        accentColor = CreditGreen,
                        accentBg = CreditGreenBg,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_kpi_cash_inflow")
                    )
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ReportKpiCard(
                        title = s.cashOutflow,
                        value = formatRupees(periodExpensesTotal),
                        icon = Icons.Filled.ArrowUpward,
                        accentColor = ExpenseAmber,
                        accentBg = ExpenseAmberBg,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_kpi_cash_outflow")
                    )
                    ReportKpiCard(
                        title = s.netProfit,
                        value = formatRupees(periodNetCashflow),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = if (periodNetCashflow >= 0) CreditGreen else UdharRed,
                        accentBg = if (periodNetCashflow >= 0) CreditGreenBg else UdharRedBg,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_kpi_net_cashflow")
                    )
                }
            }

            // Customer Sales & Bills List
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${s.customerSales} (${filteredSales.size})",
                    color = AppleDarkInk,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (filteredSales.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Assessment,
                        message = s.noRecordsYet
                    )
                }
            } else {
                items(filteredSales, key = { "rep_sale_${it.id}" }) { sale ->
                    ReportSaleBillCard(sale = sale)
                }
            }

            if (filteredExpenses.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${s.purchaseExpenses} (${filteredExpenses.size})",
                        color = AppleDarkInk,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(filteredExpenses, key = { "rep_exp_${it.id}" }) { exp ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        border = BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = exp.title,
                                    color = AppleDarkInk,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${formatDate(exp.dateMillis)} • ${exp.entryType} • ${exp.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppleTextMuted
                                )
                            }
                            Text(
                                text = "-${formatRupees(exp.amount)}",
                                style = MonoMetricMedium,
                                color = ExpenseAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Material 3 DatePickerDialog for Daily Date, Monthly From Date, or Monthly To Date
    activePicker?.let { target ->
        val initialLocalMillis = when (target) {
            ActiveDatePickerTarget.DAILY -> dailyDateMillis
            ActiveDatePickerTarget.MONTHLY_FROM -> fromDateMillis
            ActiveDatePickerTarget.MONTHLY_TO -> toDateMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = ReportPeriodUtils.localDayToUtcDatePickerMillis(initialLocalMillis)
        )
        DatePickerDialog(
            onDismissRequest = { activePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val pickedLocal = ReportPeriodUtils.utcDatePickerMillisToLocalDay(utcMillis)
                            when (target) {
                                ActiveDatePickerTarget.DAILY -> {
                                    dailyDateMillis = pickedLocal
                                }
                                ActiveDatePickerTarget.MONTHLY_FROM -> {
                                    fromDateMillis = pickedLocal
                                    if (fromDateMillis > toDateMillis) {
                                        toDateMillis = ReportPeriodUtils.endOfDayMillis(pickedLocal)
                                    }
                                }
                                ActiveDatePickerTarget.MONTHLY_TO -> {
                                    val endPicked = ReportPeriodUtils.endOfDayMillis(pickedLocal)
                                    toDateMillis = endPicked
                                    if (toDateMillis < fromDateMillis) {
                                        fromDateMillis = ReportPeriodUtils.startOfDayMillis(pickedLocal)
                                    }
                                }
                            }
                        }
                        activePicker = null
                    }
                ) {
                    Text("OK", color = AppleDarkInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { activePicker = null }) {
                    Text(s.cancel, color = AppleTextMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DateRangeChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = AppleSurfaceMuted,
        border = BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                color = AppleDarkInk,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    accentBg: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, AppleBorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = AppleTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                style = MonoMetricLarge,
                color = AppleDarkInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppleDarkInk,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReportSaleBillCard(sale: SaleEntity) {
    val itemSummary = remember(sale.items) {
        if (sale.items.isEmpty()) {
            sale.paymentMode
        } else {
            sale.items.joinToString(", ") { "${it.name} (${formatNumber(it.qty)} ${it.unit})" }
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, AppleBorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AppleSurfacePill
                    ) {
                        Text(
                            text = sale.invoiceNumber,
                            color = AppleDarkInk,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = sale.customerName.ifBlank { "Walk-in" },
                        color = AppleDarkInk,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = itemSummary,
                    color = AppleTextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatDate(sale.saleDateMillis)} • ${sale.paymentMode}",
                    color = AppleTextMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatRupees(sale.totalAmount),
                style = MonoMetricMedium,
                color = AppleDarkInk,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
