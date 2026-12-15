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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MeasurementEntity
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
fun MeasurementsScreen(
    viewModel: ShopViewModel,
    initialTab: Int = 0
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(initialTab) } // 0 = Steel Railing (F12), 1 = Aluminium Glass Balcony (F13)
    var editingMeasurement by remember { mutableStateOf<MeasurementEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MeasurementEntity?>(null) }

    val activeCategory = if (selectedTab == 0) "STEEL_RAILING" else "ALUMINIUM_GLASS_BALCONY"
    val filtered = remember(measurements, activeCategory) {
        measurements.filter { it.category == activeCategory }
    }

    Box(modifier = Modifier.fillMaxSize().testTag("measurements_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.steelRailing, maxLines = 1) }, modifier = Modifier.testTag("tab_steel_railing"))
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.aluminiumBalcony, maxLines = 1) }, modifier = Modifier.testTag("tab_alu_balcony"))
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Straighten,
                            message = s.noRecordsYet,
                            actionLabel = s.addMeasurement,
                            onAction = { editingMeasurement = null; showDialog = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { m ->
                        val isRailing = m.category == "STEEL_RAILING"
                        val unitLabel = if (isRailing) "Rft" else "Sq.Ft"
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(m.materialSpec, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            "${formatNumber(m.lengthFt)}ft × ${formatNumber(m.heightFt)}ft (Qty ${m.quantity}) = ${formatNumber(m.totalAreaOrRft)} $unitLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${formatDate(m.dateMillis)}${if (m.siteLocation.isNotBlank()) " • ${m.siteLocation}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(formatRupees(m.totalAmount), style = MonoMetricLarge, fontWeight = FontWeight.Bold)
                                        Text("@ ${formatRupees(m.rate)}/$unitLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(
                                        onClick = { viewModel.convertMeasurementToSale(m) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.convertToBill, maxLines = 1)
                                    }
                                    OutlinedButton(onClick = { PdfGenerator.shareMeasurementPdf(context, m, shop) }) {
                                        Icon(Icons.Filled.Share, contentDescription = s.sharePdf, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { editingMeasurement = m; showDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = s.edit)
                                    }
                                    if (role == UserRole.OWNER) {
                                        IconButton(onClick = { deleteTarget = m }) {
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
            onClick = { editingMeasurement = null; showDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addMeasurement) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_measurement_fab")
        )
    }

    if (showDialog) {
        MeasurementEditorDialog(
            category = editingMeasurement?.category ?: activeCategory,
            initial = editingMeasurement,
            onSave = { viewModel.saveMeasurement(it); showDialog = false },
            onDismiss = { showDialog = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${target.customerName} — ${s.confirmDeleteMessage}",
            onConfirm = { viewModel.deleteMeasurement(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun MeasurementEditorDialog(
    category: String,
    initial: MeasurementEntity?,
    onSave: (MeasurementEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val isRailing = category == "STEEL_RAILING"
    val presetSpecs = if (isRailing) {
        listOf("SS 304 Round Pipe + 12mm Glass", "SS 304 Square Pipe", "SS 202 Baluster Railing")
    } else {
        listOf("Powder Coat Black + 12mm Toughened Glass", "Champagne Aluminium + 10mm Glass", "Slim Profile Clear Balcony Glass")
    }

    var customerName by remember { mutableStateOf(initial?.customerName ?: "") }
    var customerPhone by remember { mutableStateOf(initial?.customerPhone ?: "") }
    var siteLocation by remember { mutableStateOf(initial?.siteLocation ?: "Modasa") }
    var materialSpec by remember { mutableStateOf(initial?.materialSpec ?: presetSpecs.first()) }
    var lengthText by remember { mutableStateOf(if ((initial?.lengthFt ?: 0.0) == 0.0) "" else formatNumber(initial!!.lengthFt)) }
    var heightText by remember { mutableStateOf(formatNumber(initial?.heightFt ?: if (isRailing) 3.0 else 4.0)) }
    var qtyText by remember { mutableStateOf((initial?.quantity ?: 1).toString()) }
    var rateText by remember { mutableStateOf(formatNumber(initial?.rate ?: if (isRailing) 950.0 else 580.0)) }
    var extraText by remember { mutableStateOf(if ((initial?.extraCharges ?: 0.0) == 0.0) "" else formatNumber(initial!!.extraCharges)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val length = lengthText.toDoubleOrNull() ?: 0.0
    val height = heightText.toDoubleOrNull() ?: 0.0
    val qty = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val rate = rateText.toDoubleOrNull() ?: 0.0
    val extra = extraText.toDoubleOrNull() ?: 0.0
    val totalAreaOrRft = if (isRailing) length * qty else length * height * qty
    val totalAmt = (totalAreaOrRft * rate) + extra

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRailing) s.steelRailing else s.aluminiumBalcony) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("${s.name} *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = customerPhone, onValueChange = { customerPhone = it }, label = { Text(s.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = siteLocation, onValueChange = { siteLocation = it }, label = { Text(s.siteLocation) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = materialSpec, onValueChange = { materialSpec = it }, label = { Text(s.materialSpec) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presetSpecs.take(2).forEach { spec ->
                        AssistChip(onClick = { materialSpec = spec }, label = { Text(spec.take(18), style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = lengthText, onValueChange = { lengthText = it }, label = { Text(s.lengthFt) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = heightText, onValueChange = { heightText = it }, label = { Text(s.heightFt) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text(s.qty) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text(s.rate) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = extraText, onValueChange = { extraText = it }, label = { Text(s.extraCharges) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, modifier = Modifier.fillMaxWidth())
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            "${if (isRailing) s.totalRft else s.totalSqft}: ${formatNumber(totalAreaOrRft)} ${if (isRailing) "Rft" else "Sq.Ft"}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text("${s.total}: ${formatRupees(totalAmt)}", style = MonoMetricLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customerName.trim().isNotEmpty() && length > 0.0) {
                        onSave(
                            (initial ?: MeasurementEntity()).copy(
                                category = category,
                                customerName = customerName.trim(),
                                customerPhone = customerPhone.trim(),
                                siteLocation = siteLocation.trim(),
                                materialSpec = materialSpec.trim().ifBlank { presetSpecs.first() },
                                lengthFt = length,
                                heightFt = height,
                                quantity = qty,
                                totalAreaOrRft = totalAreaOrRft,
                                rate = rate,
                                extraCharges = extra,
                                totalAmount = totalAmt,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = customerName.trim().isNotEmpty() && length > 0.0
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
