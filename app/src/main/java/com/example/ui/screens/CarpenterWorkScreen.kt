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
import com.example.data.local.CarpenterWorkEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.util.formatDate
import com.example.util.formatNumber
import com.example.util.formatRupees
import com.example.viewmodel.ShopViewModel

@Composable
fun CarpenterWorkScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val works by viewModel.carpenterWorks.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var editingWork by remember { mutableStateOf<CarpenterWorkEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var payoutWork by remember { mutableStateOf<CarpenterWorkEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<CarpenterWorkEntity?>(null) }

    val totalWorkVal = remember(works) { works.sumOf { it.totalAmount } }
    val totalPending = remember(works) { works.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) } }

    Box(modifier = Modifier.fillMaxSize().testTag("carpenter_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = MaterialTheme.shapes.medium, color = AravalliNavyContainer, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(s.total, style = MaterialTheme.typography.labelSmall, color = AravalliNavy)
                        Text(formatRupees(totalWorkVal), style = MonoMetricMedium, color = AravalliNavy, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = MaterialTheme.shapes.medium, color = UdharRedBg, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(s.due, style = MaterialTheme.typography.labelSmall, color = UdharRed)
                        Text(formatRupees(totalPending), style = MonoMetricMedium, color = UdharRed, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (works.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Carpenter,
                            message = s.noRecordsYet,
                            actionLabel = s.addCarpenterWork,
                            onAction = { editingWork = null; showDialog = true }
                        )
                    }
                } else {
                    items(works, key = { it.id }) { work ->
                        val pending = (work.totalAmount - work.paidAmount).coerceAtLeast(0.0)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (work.status == "COMPLETED") CreditGreenBg else CopperContainer
                                            ) {
                                                Text(
                                                    work.status.replace("_", " "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (work.status == "COMPLETED") CreditGreen else OnCopperContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(work.workType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(work.carpenterName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(work.workDescription, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${formatDate(work.dateMillis)}${if (work.customerName.isNotBlank()) " • Site: ${work.customerName}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (work.workType != "FIXED") {
                                            Text(
                                                "${formatNumber(work.quantityOrSqft)} × ${formatRupees(work.rate)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(formatRupees(work.totalAmount), style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                                        Text("${s.paid}: ${formatRupees(work.paidAmount)}", style = MaterialTheme.typography.labelSmall, color = CreditGreen)
                                        Text("${s.due}: ${formatRupees(pending)}", style = MaterialTheme.typography.labelSmall, color = if (pending > 0) UdharRed else CreditGreen)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(onClick = { payoutWork = work }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.addPayout)
                                    }
                                    IconButton(onClick = { editingWork = work; showDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = s.edit)
                                    }
                                    if (role == UserRole.OWNER) {
                                        IconButton(onClick = { deleteTarget = work }) {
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

        ExtendedFloatingActionButton(
            onClick = { editingWork = null; showDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addCarpenterWork) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_carpenter_fab")
        )
    }

    if (showDialog) {
        CarpenterWorkDialog(
            initial = editingWork,
            onSave = { viewModel.saveCarpenterWork(it); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }

    payoutWork?.let { work ->
        var amountText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payoutWork = null },
            title = { Text("${s.addPayout} • ${work.carpenterName}") },
            text = {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(s.amount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = { viewModel.addCarpenterPayout(work, amt); payoutWork = null },
                    enabled = amt > 0.0
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { payoutWork = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.carpenterName} — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteCarpenterWork(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun CarpenterWorkDialog(
    initial: CarpenterWorkEntity?,
    onSave: (CarpenterWorkEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var carpenterName by remember { mutableStateOf(initial?.carpenterName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var customerName by remember { mutableStateOf(initial?.customerName ?: "") }
    var desc by remember { mutableStateOf(initial?.workDescription ?: "") }
    var workType by remember { mutableStateOf(initial?.workType ?: "SQFT") }
    var qtyText by remember { mutableStateOf(if ((initial?.quantityOrSqft ?: 0.0) == 0.0) "" else formatNumber(initial!!.quantityOrSqft)) }
    var rateText by remember { mutableStateOf(if ((initial?.rate ?: 0.0) == 0.0) "" else formatNumber(initial!!.rate)) }
    var fixedTotalText by remember { mutableStateOf(if ((initial?.totalAmount ?: 0.0) == 0.0) "" else formatNumber(initial!!.totalAmount)) }
    var paidText by remember { mutableStateOf(if ((initial?.paidAmount ?: 0.0) == 0.0) "" else formatNumber(initial!!.paidAmount)) }
    var status by remember { mutableStateOf(initial?.status ?: "IN_PROGRESS") }

    val computedTotal = if (workType == "FIXED") {
        fixedTotalText.toDoubleOrNull() ?: 0.0
    } else {
        (qtyText.toDoubleOrNull() ?: 0.0) * (rateText.toDoubleOrNull() ?: 0.0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addCarpenterWork) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = carpenterName, onValueChange = { carpenterName = it }, label = { Text("${s.carpenterName} *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Customer / Site") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("${s.workDescription} *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SQFT", "FIXED", "DAILY").forEach { wt ->
                        FilterChip(selected = workType == wt, onClick = { workType = wt }, label = { Text(wt) })
                    }
                }
                if (workType == "FIXED") {
                    OutlinedTextField(value = fixedTotalText, onValueChange = { fixedTotalText = it }, label = { Text("${s.total} (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text(if (workType == "SQFT") "Sq.Ft" else "Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text(s.rate) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = paidText, onValueChange = { paidText = it }, label = { Text("${s.paid} (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = status == "IN_PROGRESS", onClick = { status = "IN_PROGRESS" }, label = { Text("In Progress") })
                    FilterChip(selected = status == "COMPLETED", onClick = { status = "COMPLETED" }, label = { Text("Completed") })
                }
                Text("${s.total}: ${formatRupees(computedTotal)}", style = MonoMetricMedium, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (carpenterName.trim().isNotEmpty() && desc.trim().isNotEmpty()) {
                        onSave(
                            (initial ?: CarpenterWorkEntity()).copy(
                                carpenterName = carpenterName.trim(),
                                phone = phone.trim(),
                                customerName = customerName.trim(),
                                workDescription = desc.trim(),
                                workType = workType,
                                quantityOrSqft = qtyText.toDoubleOrNull() ?: 0.0,
                                rate = rateText.toDoubleOrNull() ?: 0.0,
                                totalAmount = computedTotal,
                                paidAmount = paidText.toDoubleOrNull() ?: 0.0,
                                status = status
                            )
                        )
                    }
                },
                enabled = carpenterName.trim().isNotEmpty() && desc.trim().isNotEmpty()
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
