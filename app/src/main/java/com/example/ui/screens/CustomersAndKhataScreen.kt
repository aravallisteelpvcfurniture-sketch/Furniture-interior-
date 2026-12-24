package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.notifications.NotificationHelper
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.dialPhone
import com.example.util.formatDate
import com.example.util.formatRupees
import com.example.util.shareTextMessage
import com.example.viewmodel.CustomerBalanceSummary
import com.example.viewmodel.ShopViewModel

@Composable
fun CustomersAndKhataScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val balances by viewModel.customerBalances.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Udhar Khata, 2=Payment History
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var deleteCustomerTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var ledgerCustomer by remember { mutableStateOf<CustomerBalanceSummary?>(null) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var paymentPreselectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var paymentInitialType by remember { mutableStateOf("RECEIVED") }
    var deletePaymentTarget by remember { mutableStateOf<PaymentEntity?>(null) }

    val filteredBalances = remember(balances, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) balances
        else balances.filter {
            it.customer.name.lowercase().contains(q) ||
                it.customer.phone.lowercase().contains(q) ||
                it.customer.address.lowercase().contains(q)
        }
    }
    val udharList = remember(filteredBalances) {
        filteredBalances.filter { it.netUdhar > 0.0 }.sortedByDescending { it.netUdhar }
    }
    val totalReceivable = remember(balances) { balances.sumOf { it.netUdhar.coerceAtLeast(0.0) } }
    val totalReceivedAll = remember(payments) { payments.filter { it.type == "RECEIVED" }.sumOf { it.amount } }
    val totalGivenAll = remember(payments) { payments.filter { it.type == "GIVEN" }.sumOf { it.amount } }

    Box(modifier = Modifier.fillMaxSize().testTag("khata_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Segmented Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${s.customers} (${balances.size})") },
                    modifier = Modifier.testTag("tab_customers")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${s.udharKhata} (${udharList.size})") },
                    modifier = Modifier.testTag("tab_udhar")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(s.paymentHistory) },
                    modifier = Modifier.testTag("tab_payments")
                )
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("khata_search_input")
            )

            when (selectedTab) {
                0 -> {
                    // FEATURE 2: CUSTOMER MANAGEMENT (Add, Edit, Delete, Search, Call, Open Len-Den)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredBalances.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.PersonAdd,
                                    message = s.noRecordsYet,
                                    actionLabel = s.addCustomer,
                                    onAction = { editingCustomer = null; showCustomerDialog = true }
                                )
                            }
                        } else {
                            items(filteredBalances, key = { it.customer.id }) { summary ->
                                CustomerCard(
                                    summary = summary,
                                    canDelete = role == UserRole.OWNER,
                                    onOpenLedger = { ledgerCustomer = summary },
                                    onReceive = {
                                        paymentPreselectedCustomer = summary.customer
                                        paymentInitialType = "RECEIVED"
                                        showPaymentDialog = true
                                    },
                                    onCall = { dialPhone(context, summary.customer.phone) },
                                    onEdit = { editingCustomer = summary.customer; showCustomerDialog = true },
                                    onDelete = { deleteCustomerTarget = summary.customer }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // FEATURE 5: UDHAR KHATA
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = UdharRedBg),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(s.totalReceivable, style = MaterialTheme.typography.labelMedium, color = UdharRed)
                                        Text(formatRupees(totalReceivable), style = MonoMetricLarge, color = UdharRed)
                                    }
                                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = UdharRed, modifier = Modifier.size(34.dp))
                                }
                            }
                        }
                        if (udharList.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.CheckCircle,
                                    message = s.settled
                                )
                            }
                        } else {
                            items(udharList, key = { "due_${it.customer.id}" }) { summary ->
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, UdharRed.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth().clickable { ledgerCustomer = summary }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(summary.customer.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                if (summary.customer.phone.isNotBlank()) {
                                                    Text(summary.customer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(s.udharDue, style = MaterialTheme.typography.labelSmall, color = UdharRed)
                                                Text(formatRupees(summary.netUdhar), style = MonoMetricLarge, color = UdharRed)
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = {
                                                    paymentPreselectedCustomer = summary.customer
                                                    paymentInitialType = "RECEIVED"
                                                    showPaymentDialog = true
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(s.receivePayment, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    NotificationHelper.notifyUdharReminder(
                                                        context = context,
                                                        title = "Payment Reminder Sent",
                                                        message = "${summary.customer.name}: pending balance ${formatRupees(summary.netUdhar)}."
                                                    )
                                                    shareTextMessage(
                                                        context,
                                                        "Payment Reminder - ${summary.customer.name}",
                                                        "Namaste ${summary.customer.name}, your pending balance with Aravalli Steel PVC Furniture, Modasa is ${formatRupees(summary.netUdhar)}. Please arrange payment at your convenience. Thank you!"
                                                    )
                                                }
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = "Reminder", modifier = Modifier.size(16.dp))
                                            }
                                            if (summary.customer.phone.isNotBlank()) {
                                                OutlinedButton(onClick = { dialPhone(context, summary.customer.phone) }) {
                                                    Icon(Icons.Filled.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // FEATURE 6: PAYMENT HISTORY (Received & Given)
                    val filteredPayments = remember(payments, searchQuery) {
                        val q = searchQuery.trim().lowercase()
                        if (q.isEmpty()) payments
                        else payments.filter {
                            it.customerName.lowercase().contains(q) ||
                                it.note.lowercase().contains(q) ||
                                it.mode.lowercase().contains(q)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = CreditGreenBg,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(s.received, style = MaterialTheme.typography.labelSmall, color = CreditGreen)
                                        Text(formatRupees(totalReceivedAll), style = MonoMetricMedium, color = CreditGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = UdharRedBg,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(s.givePayment, style = MaterialTheme.typography.labelSmall, color = UdharRed)
                                        Text(formatRupees(totalGivenAll), style = MonoMetricMedium, color = UdharRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        if (filteredPayments.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Payments,
                                    message = s.noRecordsYet,
                                    actionLabel = s.receivePayment,
                                    onAction = {
                                        paymentPreselectedCustomer = null
                                        paymentInitialType = "RECEIVED"
                                        showPaymentDialog = true
                                    }
                                )
                            }
                        } else {
                            items(filteredPayments, key = { it.id }) { pay ->
                                val isRec = pay.type == "RECEIVED"
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(if (isRec) CreditGreenBg else UdharRedBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                if (isRec) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                                contentDescription = pay.type,
                                                tint = if (isRec) CreditGreen else UdharRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pay.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${formatDate(pay.dateMillis)} • ${pay.mode}${if (pay.note.isNotBlank()) " • ${pay.note}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${if (isRec) "+" else "-"}${formatRupees(pay.amount)}",
                                            style = MonoMetricMedium,
                                            color = if (isRec) CreditGreen else UdharRed,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (role == UserRole.OWNER) {
                                            IconButton(onClick = { deletePaymentTarget = pay }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Contextual FAB
        ExtendedFloatingActionButton(
            onClick = {
                if (selectedTab == 2) {
                    paymentPreselectedCustomer = null
                    paymentInitialType = "RECEIVED"
                    showPaymentDialog = true
                } else {
                    editingCustomer = null
                    showCustomerDialog = true
                }
            },
            icon = { Icon(if (selectedTab == 2) Icons.Filled.Payments else Icons.Filled.PersonAdd, contentDescription = null) },
            text = { Text(if (selectedTab == 2) s.receivePayment else s.addCustomer) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("khata_primary_fab")
        )
    }

    // Customer Add/Edit Dialog
    if (showCustomerDialog) {
        CustomerEditorDialog(
            initial = editingCustomer,
            onSave = { customer ->
                viewModel.saveCustomer(customer)
                showCustomerDialog = false
            },
            onDismiss = { showCustomerDialog = false }
        )
    }

    // Payment Add Dialog
    if (showPaymentDialog) {
        PaymentEditorDialog(
            customers = balances.map { it.customer },
            preselected = paymentPreselectedCustomer,
            initialType = paymentInitialType,
            onSave = { payment ->
                viewModel.savePayment(payment)
                showPaymentDialog = false
            },
            onDismiss = { showPaymentDialog = false }
        )
    }

    // FEATURE 4: CUSTOMER LEN-DEN LEDGER DIALOG
    ledgerCustomer?.let { summary ->
        val entries = remember(summary, viewModel.sales.collectAsStateWithLifecycle().value, payments) {
            viewModel.getCustomerLedger(summary.customer)
        }
        AlertDialog(
            onDismissRequest = { ledgerCustomer = null },
            title = {
                Column {
                    Text("${s.lenDen} • ${summary.customer.name}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${s.runningBalance}: ${formatRupees(summary.netUdhar)}",
                        style = MonoMetricMedium,
                        color = if (summary.netUdhar > 0) UdharRed else CreditGreen
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                paymentPreselectedCustomer = summary.customer
                                paymentInitialType = "RECEIVED"
                                ledgerCustomer = null
                                showPaymentDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.receivePayment, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                paymentPreselectedCustomer = summary.customer
                                paymentInitialType = "GIVEN"
                                ledgerCustomer = null
                                showPaymentDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.givePayment, maxLines = 1)
                        }
                    }
                    HorizontalDivider()
                    if (entries.isEmpty()) {
                        Text(s.noRecordsYet, style = MaterialTheme.typography.bodySmall)
                    } else {
                        entries.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(formatDate(entry.dateMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (entry.subtitle.isNotBlank()) {
                                            Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (entry.debit > 0) {
                                            Text("+${formatRupees(entry.debit)}", style = MonoMetricMedium, color = UdharRed)
                                        }
                                        if (entry.credit > 0) {
                                            Text("-${formatRupees(entry.credit)}", style = MonoMetricMedium, color = CreditGreen)
                                        }
                                        Text(
                                            "Bal: ${formatRupees(entry.runningBalance)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { ledgerCustomer = null }) { Text(s.cancel) }
            }
        )
    }

    deleteCustomerTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.name} — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteCustomer(target); deleteCustomerTarget = null },
            onDismiss = { deleteCustomerTarget = null }
        )
    }

    deletePaymentTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.customerName} (${formatRupees(target.amount)}) — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deletePayment(target); deletePaymentTarget = null },
            onDismiss = { deletePaymentTarget = null }
        )
    }
}

@Composable
private fun CustomerCard(
    summary: CustomerBalanceSummary,
    canDelete: Boolean,
    onOpenLedger: () -> Unit,
    onReceive: () -> Unit,
    onCall: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val c = summary.customer
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenLedger),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(c.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (c.phone.isNotBlank()) {
                        Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (c.address.isNotBlank()) {
                        Text(c.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (summary.netUdhar > 0) s.udharDue else s.settled,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.netUdhar > 0) UdharRed else CreditGreen
                    )
                    Text(
                        text = formatRupees(summary.netUdhar),
                        style = MonoMetricMedium,
                        color = if (summary.netUdhar > 0) UdharRed else CreditGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(onClick = onOpenLedger, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.lenDen, maxLines = 1)
                }
                OutlinedButton(onClick = onReceive, modifier = Modifier.weight(1f)) {
                    Text(s.receivePayment, maxLines = 1)
                }
                if (c.phone.isNotBlank()) {
                    IconButton(onClick = onCall) { Icon(Icons.Filled.Call, contentDescription = "Call") }
                }
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = s.edit) }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: CustomerEntity?,
    onSave: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var opening by remember { mutableStateOf(if ((initial?.openingBalance ?: 0.0) == 0.0) "" else initial!!.openingBalance.toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.addCustomer else s.editCustomer) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("${s.name} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_phone_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(s.address) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = { Text(s.openingBalance) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.notes) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(
                            (initial ?: CustomerEntity()).copy(
                                name = trimmed,
                                phone = phone.trim(),
                                address = address.trim(),
                                openingBalance = opening.toDoubleOrNull() ?: 0.0,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("customer_save_button")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentEditorDialog(
    customers: List<CustomerEntity>,
    preselected: CustomerEntity?,
    initialType: String,
    onSave: (PaymentEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var selectedCustomer by remember { mutableStateOf(preselected ?: customers.firstOrNull()) }
    var customName by remember { mutableStateOf(preselected?.name ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(initialType) }
    var mode by remember { mutableStateOf("CASH") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (type == "RECEIVED") s.receivePayment else s.givePayment) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = type == "RECEIVED",
                        onClick = { type = "RECEIVED" },
                        label = { Text(s.receivePayment) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = type == "GIVEN",
                        onClick = { type = "GIVEN" },
                        label = { Text(s.givePayment) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (customers.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedCustomer?.name ?: s.selectCustomer,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(s.selectCustomer) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            customers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} ${if (c.phone.isNotBlank()) "(${c.phone})" else ""}") },
                                    onClick = {
                                        selectedCustomer = c
                                        customName = c.name
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(s.name) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("${s.amount} *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("CASH", "UPI", "BANK", "CHEQUE").forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.notes) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            val cName = selectedCustomer?.name ?: customName.trim()
            Button(
                onClick = {
                    if (amt > 0.0 && cName.isNotEmpty()) {
                        onSave(
                            PaymentEntity(
                                customerId = selectedCustomer?.id ?: "walkin",
                                customerName = cName,
                                amount = amt,
                                type = type,
                                mode = mode,
                                dateMillis = System.currentTimeMillis(),
                                note = note.trim()
                            )
                        )
                    }
                },
                enabled = amt > 0.0 && cName.isNotEmpty(),
                modifier = Modifier.testTag("payment_save_button")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
