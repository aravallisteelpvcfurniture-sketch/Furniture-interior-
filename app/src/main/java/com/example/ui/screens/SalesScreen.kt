package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CatalogItemEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleLineItem
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.PdfGenerator
import com.example.util.formatDate
import com.example.util.formatNumber
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel

@Composable
fun SalesScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val catalog by viewModel.catalogItems.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, PAID, DUE
    var editingSale by remember { mutableStateOf<SaleEntity?>(null) }
    var showBillDialog by remember { mutableStateOf(false) }
    var deleteSaleTarget by remember { mutableStateOf<SaleEntity?>(null) }
    var pendingDownloadSale by remember { mutableStateOf<SaleEntity?>(null) }

    // SAF zero-permission PDF download launcher (Google Play compliant)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val saleToSave = pendingDownloadSale
        if (uri != null && saleToSave != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfGenerator.writeSaleInvoicePdf(out, saleToSave, shop, context)
                }
                viewModel.emitMessage("PDF saved: ${saleToSave.invoiceNumber}")
            } catch (e: Exception) {
                viewModel.emitMessage("PDF error: ${e.localizedMessage}")
            }
        }
        pendingDownloadSale = null
    }

    val filteredSales = remember(sales, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        sales.filter { sale ->
            val matchQuery = q.isEmpty() ||
                sale.invoiceNumber.lowercase().contains(q) ||
                sale.customerName.lowercase().contains(q) ||
                sale.customerPhone.lowercase().contains(q)
            val matchFilter = when (filterMode) {
                "PAID" -> sale.dueAmount <= 0.0
                "DUE" -> sale.dueAmount > 0.0
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    Box(modifier = Modifier.fillMaxSize().testTag("sales_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("sales_search_input")
            )

            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterMode == "ALL", onClick = { filterMode = "ALL" }, label = { Text("${s.total} (${sales.size})") })
                FilterChip(selected = filterMode == "DUE", onClick = { filterMode = "DUE" }, label = { Text(s.udharDue) })
                FilterChip(selected = filterMode == "PAID", onClick = { filterMode = "PAID" }, label = { Text(s.settled) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredSales.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ReceiptLong,
                            message = s.noRecordsYet,
                            actionLabel = s.newBill,
                            onAction = { editingSale = null; showBillDialog = true }
                        )
                    }
                } else {
                    items(filteredSales, key = { it.id }) { sale ->
                        SaleInvoiceCard(
                            sale = sale,
                            canDelete = role == UserRole.OWNER,
                            onSharePdf = { PdfGenerator.shareSaleInvoicePdf(context, sale, shop) },
                            onDownloadPdf = {
                                pendingDownloadSale = sale
                                val safeName = sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
                                savePdfLauncher.launch("Invoice_${safeName}.pdf")
                            },
                            onEdit = { editingSale = sale; showBillDialog = true },
                            onDelete = { deleteSaleTarget = sale }
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editingSale = null; showBillDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.newBill) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_sale_fab")
        )
    }

    if (showBillDialog) {
        SaleBillEditorDialog(
            initial = editingSale,
            defaultInvoiceNumber = editingSale?.invoiceNumber ?: viewModel.nextInvoiceNumber(),
            customers = customers,
            catalogItems = catalog,
            onSave = { sale ->
                viewModel.saveSale(sale)
                showBillDialog = false
            },
            onDismiss = { showBillDialog = false }
        )
    }

    deleteSaleTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.invoiceNumber} (${target.customerName}) — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteSale(target); deleteSaleTarget = null },
            onDismiss = { deleteSaleTarget = null }
        )
    }
}

@Composable
private fun SaleInvoiceCard(
    sale: SaleEntity,
    canDelete: Boolean,
    onSharePdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val isPaid = sale.dueAmount <= 0.0
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                sale.invoiceNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isPaid) CreditGreenBg else UdharRedBg
                        ) {
                            Text(
                                if (isPaid) s.settled else "${s.due}: ${formatRupees(sale.dueAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPaid) CreditGreen else UdharRed,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(sale.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${formatDate(sale.saleDateMillis)} • ${sale.paymentMode} • ${sale.items.size} items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatRupees(sale.totalAmount), style = MonoMetricLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${s.paid}: ${formatRupees(sale.paidAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CreditGreen
                    )
                }
            }

            if (sale.items.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    sale.items.joinToString(" • ") { "${it.name} (${formatNumber(it.qty)} ${it.unit})" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(onClick = onSharePdf, modifier = Modifier.weight(1f).testTag("share_pdf_${sale.invoiceNumber}")) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.sharePdf, maxLines = 1)
                }
                OutlinedButton(onClick = onDownloadPdf, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.downloadPdf, maxLines = 1)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleBillEditorDialog(
    initial: SaleEntity?,
    defaultInvoiceNumber: String,
    customers: List<CustomerEntity>,
    catalogItems: List<CatalogItemEntity>,
    onSave: (SaleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var invoiceNo by remember { mutableStateOf(initial?.invoiceNumber ?: defaultInvoiceNumber) }
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull { it.id == initial?.customerId }) }
    var customerName by remember { mutableStateOf(initial?.customerName ?: "") }
    var customerPhone by remember { mutableStateOf(initial?.customerPhone ?: "") }
    var customerDropdown by remember { mutableStateOf(false) }
    var catalogPickerOpen by remember { mutableStateOf(false) }

    val lineItems = remember {
        mutableStateListOf<SaleLineItem>().apply {
            if (initial != null && initial.items.isNotEmpty()) addAll(initial.items)
            else add(SaleLineItem(name = "", qty = 1.0, unit = "Sq.Ft", rate = 0.0, total = 0.0))
        }
    }
    var discountText by remember { mutableStateOf(if ((initial?.discount ?: 0.0) == 0.0) "" else initial!!.discount.toString()) }
    var gstText by remember { mutableStateOf(if ((initial?.gstPercent ?: 0.0) == 0.0) "0" else initial!!.gstPercent.toString()) }
    var paidText by remember { mutableStateOf(if ((initial?.paidAmount ?: 0.0) == 0.0) "" else initial!!.paidAmount.toString()) }
    var paymentMode by remember { mutableStateOf(initial?.paymentMode ?: "CASH") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val subtotal = lineItems.sumOf { it.qty * it.rate }
    val discount = discountText.toDoubleOrNull() ?: 0.0
    val gstPct = (gstText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val gstAmt = taxable * (gstPct / 100.0)
    val grandTotal = taxable + gstAmt
    val paid = paidText.toDoubleOrNull() ?: 0.0
    val due = (grandTotal - paid).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.newBill else s.editBill) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = invoiceNo,
                    onValueChange = { invoiceNo = it },
                    label = { Text(s.invoiceNo) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (customers.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = customerDropdown, onExpandedChange = { customerDropdown = !customerDropdown }) {
                        OutlinedTextField(
                            value = selectedCustomer?.name ?: s.selectCustomer,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(s.selectCustomer) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdown) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = customerDropdown, onDismissRequest = { customerDropdown = false }) {
                            customers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} (${c.phone})") },
                                    onClick = {
                                        selectedCustomer = c
                                        customerName = c.name
                                        customerPhone = c.phone
                                        customerDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("${s.name} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sale_customer_name_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(s.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.addItem, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (catalogItems.isNotEmpty()) {
                            TextButton(onClick = { catalogPickerOpen = true }) {
                                Text(s.pickFromCatalog, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        TextButton(onClick = {
                            lineItems.add(SaleLineItem(name = "", qty = 1.0, unit = "Sq.Ft", rate = 0.0, total = 0.0))
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(s.add, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                lineItems.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = { v -> lineItems[idx] = item.copy(name = v) },
                                    label = { Text(s.itemName) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (lineItems.size > 1) {
                                    IconButton(onClick = { lineItems.removeAt(idx) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = if (item.qty == 0.0) "" else formatNumber(item.qty),
                                    onValueChange = { v ->
                                        val q = v.toDoubleOrNull() ?: 0.0
                                        lineItems[idx] = item.copy(qty = q, total = q * item.rate)
                                    },
                                    label = { Text(s.qty) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = item.unit,
                                    onValueChange = { v -> lineItems[idx] = item.copy(unit = v) },
                                    label = { Text(s.unit) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = if (item.rate == 0.0) "" else formatNumber(item.rate),
                                    onValueChange = { v ->
                                        val r = v.toDoubleOrNull() ?: 0.0
                                        lineItems[idx] = item.copy(rate = r, total = item.qty * r)
                                    },
                                    label = { Text(s.rate) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text(s.discount) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it },
                        label = { Text(s.gstPercent) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text(s.paidNow) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "UPI", "BANK", "CREDIT").forEach { m ->
                        FilterChip(
                            selected = paymentMode == m,
                            onClick = { paymentMode = m },
                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.notes) },
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.total, fontWeight = FontWeight.Bold)
                            Text(formatRupees(grandTotal), style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.due, color = if (due > 0) UdharRed else CreditGreen)
                            Text(formatRupees(due), style = MonoMetricMedium, color = if (due > 0) UdharRed else CreditGreen)
                        }
                    }
                }
            }
        },
        confirmButton = {
            val validItems = lineItems.filter { it.name.isNotBlank() && it.rate > 0.0 }
            Button(
                onClick = {
                    if (customerName.trim().isNotEmpty() && validItems.isNotEmpty()) {
                        onSave(
                            (initial ?: SaleEntity()).copy(
                                invoiceNumber = invoiceNo.trim().ifBlank { defaultInvoiceNumber },
                                customerId = selectedCustomer?.id ?: initial?.customerId ?: "",
                                customerName = customerName.trim(),
                                customerPhone = customerPhone.trim(),
                                items = validItems.map { it.copy(total = it.qty * it.rate) },
                                subtotal = subtotal,
                                discount = discount,
                                gstPercent = gstPct,
                                gstAmount = gstAmt,
                                totalAmount = grandTotal,
                                paidAmount = paid,
                                dueAmount = due,
                                paymentMode = paymentMode,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = customerName.trim().isNotEmpty() && validItems.isNotEmpty(),
                modifier = Modifier.testTag("sale_save_button")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )

    if (catalogPickerOpen) {
        AlertDialog(
            onDismissRequest = { catalogPickerOpen = false },
            title = { Text(s.pickFromCatalog) },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    catalogItems.forEach { cat ->
                        ListItem(
                            headlineContent = { Text(cat.name) },
                            supportingContent = { Text("${cat.category} • ${formatRupees(cat.pricePerUnit)}/${cat.unit}") },
                            modifier = Modifier.fillMaxWidth(),
                            trailingContent = {
                                TextButton(onClick = {
                                    if (lineItems.size == 1 && lineItems[0].name.isBlank()) lineItems.clear()
                                    lineItems.add(
                                        SaleLineItem(
                                            name = cat.name,
                                            qty = 1.0,
                                            unit = cat.unit,
                                            rate = cat.pricePerUnit,
                                            total = cat.pricePerUnit
                                        )
                                    )
                                    catalogPickerOpen = false
                                }) { Text(s.add) }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { catalogPickerOpen = false }) { Text(s.cancel) } }
        )
    }
}
