package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExpenseEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.formatDate
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel

private val expenseCategories = listOf(
    "PVC Sheet", "SS 304 Pipe", "Aluminium", "Glass", "Hardware", "Transport", "Electricity", "Rent", "Other"
)

@Composable
fun ExpensesScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var filterType by remember { mutableStateOf("ALL") } // ALL, PURCHASE, EXPENSE
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filtered = remember(expenses, filterType) {
        if (filterType == "ALL") expenses else expenses.filter { it.entryType == filterType }
    }
    val totalPurchases = remember(expenses) { expenses.filter { it.entryType == "PURCHASE" }.sumOf { it.amount } }
    val totalOperating = remember(expenses) { expenses.filter { it.entryType == "EXPENSE" }.sumOf { it.amount } }

    Box(modifier = Modifier.fillMaxSize().testTag("expenses_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = MaterialTheme.shapes.medium, color = AravalliNavyContainer, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(s.purchase, style = MaterialTheme.typography.labelSmall, color = AravalliNavy)
                        Text(formatRupees(totalPurchases), style = MonoMetricMedium, color = AravalliNavy, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = MaterialTheme.shapes.medium, color = ExpenseAmberBg, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(s.expense, style = MaterialTheme.typography.labelSmall, color = ExpenseAmber)
                        Text(formatRupees(totalOperating), style = MonoMetricMedium, color = ExpenseAmber, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filterType == "ALL", onClick = { filterType = "ALL" }, label = { Text(s.total) })
                FilterChip(selected = filterType == "PURCHASE", onClick = { filterType = "PURCHASE" }, label = { Text(s.purchase) })
                FilterChip(selected = filterType == "EXPENSE", onClick = { filterType = "EXPENSE" }, label = { Text(s.expense) })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ShoppingBag,
                            message = s.noRecordsYet,
                            actionLabel = s.addExpense,
                            onAction = { editingExpense = null; showDialog = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { exp ->
                        val isPurchase = exp.entryType == "PURCHASE"
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isPurchase) AravalliNavyContainer else ExpenseAmberBg
                                        ) {
                                            Text(
                                                if (isPurchase) s.purchase else s.expense,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPurchase) AravalliNavy else ExpenseAmber,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(exp.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${formatDate(exp.dateMillis)} • ${exp.paymentMode}${if (exp.vendorName.isNotBlank()) " • ${exp.vendorName}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatRupees(exp.amount), style = MonoMetricMedium, color = ExpenseAmber, fontWeight = FontWeight.Bold)
                                    Row {
                                        IconButton(onClick = { editingExpense = exp; showDialog = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                                        }
                                        if (role == UserRole.OWNER) {
                                            IconButton(onClick = { deleteTarget = exp }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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

        ExtendedFloatingActionButton(
            onClick = { editingExpense = null; showDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addExpense) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_expense_fab")
        )
    }

    if (showDialog) {
        ExpenseEditorDialog(
            initial = editingExpense,
            onSave = { viewModel.saveExpense(it); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.title} (${formatRupees(target.amount)}) — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteExpense(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseEditorDialog(
    initial: ExpenseEntity?,
    onSave: (ExpenseEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var entryType by remember { mutableStateOf(initial?.entryType ?: "PURCHASE") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "PVC Sheet") }
    var catExpanded by remember { mutableStateOf(false) }
    var vendor by remember { mutableStateOf(initial?.vendorName ?: "") }
    var amountText by remember { mutableStateOf(if ((initial?.amount ?: 0.0) == 0.0) "" else initial!!.amount.toString()) }
    var paymentMode by remember { mutableStateOf(initial?.paymentMode ?: "CASH") }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addExpense) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = entryType == "PURCHASE", onClick = { entryType = "PURCHASE" }, label = { Text(s.purchase) })
                    FilterChip(selected = entryType == "EXPENSE", onClick = { entryType = "EXPENSE" }, label = { Text(s.expense) })
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("${s.itemName} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.category) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        expenseCategories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; catExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("${s.amount} *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text(s.vendorName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "UPI", "BANK", "CREDIT").forEach { m ->
                        FilterChip(selected = paymentMode == m, onClick = { paymentMode = m }, label = { Text(m, style = MaterialTheme.typography.labelSmall) })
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
            Button(
                onClick = {
                    if (title.trim().isNotEmpty() && amt > 0.0) {
                        onSave(
                            (initial ?: ExpenseEntity()).copy(
                                entryType = entryType,
                                title = title.trim(),
                                category = category,
                                vendorName = vendor.trim(),
                                amount = amt,
                                paymentMode = paymentMode,
                                note = note.trim()
                            )
                        )
                    }
                },
                enabled = title.trim().isNotEmpty() && amt > 0.0,
                modifier = Modifier.testTag("expense_save_button")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
