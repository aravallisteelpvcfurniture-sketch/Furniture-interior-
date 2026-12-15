package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import com.example.data.local.EstimateLineItem
import com.example.data.local.InteriorEstimateEntity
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
fun InteriorEstimateScreen(
    viewModel: ShopViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val estimates by viewModel.interiorEstimates.collectAsStateWithLifecycle()
    val shop by viewModel.shopSettings.collectAsStateWithLifecycle()
    val role by viewModel.activeRole.collectAsStateWithLifecycle()

    var filterType by remember { mutableStateOf("ALL") }
    var editingEstimate by remember { mutableStateOf<InteriorEstimateEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingEstimate by remember { mutableStateOf<InteriorEstimateEntity?>(null) }
    var pendingDownloadEstimate by remember { mutableStateOf<InteriorEstimateEntity?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val est = pendingDownloadEstimate
        if (uri != null && est != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfGenerator.writeEstimatePdf(out, est, shop)
                }
            }.onSuccess {
                viewModel.emitMessage("Estimate PDF saved")
            }.onFailure {
                viewModel.emitMessage("Failed to save PDF: ${it.localizedMessage}")
            }
        }
        pendingDownloadEstimate = null
    }

    val filtered = remember(estimates, filterType) {
        if (filterType == "ALL") estimates else estimates.filter { it.projectType == filterType }
    }

    Box(modifier = Modifier.fillMaxSize().testTag("interior_estimate_screen")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val totalQuoted = filtered.sumOf { it.totalAmount }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                s.interiorEstimate,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${filtered.size} Quotations",
                                style = MaterialTheme.typography.labelMedium,
                                color = CopperBrassLight
                            )
                        }
                        Text(
                            formatRupees(totalQuoted),
                            style = MonoMetricLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All",
                        "MODULAR_KITCHEN" to s.modularKitchen,
                        "WARDROBE_TV" to s.wardrobeTv,
                        "FULL_INTERIOR" to s.fullInterior
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filterType == key,
                            onClick = { filterType = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Kitchen,
                        message = s.noRecordsYet,
                        actionLabel = s.newEstimate,
                        onAction = { editingEstimate = null; showFormDialog = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { est ->
                    EstimateCard(
                        estimate = est,
                        canDelete = role == UserRole.OWNER,
                        onEdit = { editingEstimate = est; showFormDialog = true },
                        onDelete = { deletingEstimate = est },
                        onSharePdf = { PdfGenerator.shareEstimatePdf(context, est, shop) },
                        onDownloadPdf = {
                            pendingDownloadEstimate = est
                            savePdfLauncher.launch("Estimate_${est.estimateNumber}.pdf")
                        },
                        onConvertToBill = { viewModel.convertEstimateToSale(est) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editingEstimate = null; showFormDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = s.newEstimate) },
            text = { Text(s.newEstimate) },
            containerColor = CopperBrass,
            contentColor = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_estimate_fab")
        )
    }

    if (showFormDialog) {
        InteriorEstimateFormDialog(
            existing = editingEstimate,
            defaultNumber = viewModel.nextEstimateNumber(),
            onDismiss = { showFormDialog = false },
            onSave = {
                viewModel.saveEstimate(it)
                showFormDialog = false
            }
        )
    }

    deletingEstimate?.let { est ->
        ConfirmDeleteDialog(
            title = s.confirmDelete,
            message = "${est.estimateNumber} (${est.customerName}) — ${s.confirmDeleteMessage}",
            onConfirm = {
                viewModel.deleteEstimate(est)
                deletingEstimate = null
            },
            onDismiss = { deletingEstimate = null }
        )
    }
}

@Composable
private fun EstimateCard(
    estimate: InteriorEstimateEntity,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSharePdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onConvertToBill: () -> Unit
) {
    val s = LocalAppStrings.current
    val (statusBg, statusFg) = when (estimate.status) {
        "CONVERTED" -> CreditGreenBg to CreditGreen
        "APPROVED" -> SyncOnlineBg to SyncOnlineTeal
        else -> CopperContainer to OnCopperContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("estimate_card_${estimate.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(estimate.estimateNumber, style = MaterialTheme.typography.labelMedium, color = CopperBrass, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                estimate.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(estimate.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${estimate.projectType.replace("_", " ")} • ${estimate.layoutType} • ${formatDate(estimate.dateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        estimate.materialGrade,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(formatRupees(estimate.totalAmount), style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
            }

            if (estimate.items.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        estimate.items.forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${item.name} (${formatNumber(item.areaSqft)} Sq.Ft × ${formatRupees(item.rate)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(formatRupees(item.total), style = MonoMetricMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(onClick = onSharePdf, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Filled.Share, contentDescription = s.sharePdf, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.sharePdf, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onDownloadPdf, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Filled.Download, contentDescription = s.downloadPdf, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.downloadPdf, style = MaterialTheme.typography.labelSmall)
                }
                if (estimate.status != "CONVERTED") {
                    Button(
                        onClick = onConvertToBill,
                        colors = ButtonDefaults.buttonColors(containerColor = CreditGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = s.convertToBill, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.convertToBill, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.primary)
                }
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
private fun InteriorEstimateFormDialog(
    existing: InteriorEstimateEntity?,
    defaultNumber: String,
    onDismiss: () -> Unit,
    onSave: (InteriorEstimateEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var estNumber by remember { mutableStateOf(existing?.estimateNumber ?: defaultNumber) }
    var customerName by remember { mutableStateOf(existing?.customerName ?: "") }
    var customerPhone by remember { mutableStateOf(existing?.customerPhone ?: "") }
    var projectType by remember { mutableStateOf(existing?.projectType ?: "MODULAR_KITCHEN") }
    var layoutType by remember { mutableStateOf(existing?.layoutType ?: "L-Shape") }
    var materialGrade by remember { mutableStateOf(existing?.materialGrade ?: "18mm Waterproof PVC Foam Board") }
    var discountStr by remember { mutableStateOf(if ((existing?.discount ?: 0.0) > 0) existing!!.discount.toString() else "") }
    var gstStr by remember { mutableStateOf((existing?.gstPercent ?: 18.0).toString()) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    val lineItems = remember {
        mutableStateListOf<EstimateLineItem>().apply {
            if (existing != null && existing.items.isNotEmpty()) {
                addAll(existing.items)
            } else {
                add(EstimateLineItem("Base Cabinets (PVC Waterproof)", 38.0, 980.0, 38.0 * 980.0))
                add(EstimateLineItem("Wall / Overhead Units", 26.0, 880.0, 26.0 * 880.0))
                add(EstimateLineItem("SS 304 Tandem Baskets & Hardware", 1.0, 14500.0, 14500.0))
            }
        }
    }

    var newItemName by remember { mutableStateOf("") }
    var newItemArea by remember { mutableStateOf("") }
    var newItemRate by remember { mutableStateOf("") }

    val subtotal = lineItems.sumOf { it.total }
    val discount = discountStr.toDoubleOrNull() ?: 0.0
    val gstPct = gstStr.toDoubleOrNull() ?: 0.0
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val gstAmt = taxable * gstPct / 100.0
    val grandTotal = taxable + gstAmt

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.newEstimate else s.edit) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = estNumber,
                    onValueChange = { estNumber = it },
                    label = { Text("Estimate #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("${s.name} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("estimate_customer_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(s.phone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(s.category, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "MODULAR_KITCHEN" to s.modularKitchen,
                        "WARDROBE_TV" to s.wardrobeTv,
                        "FULL_INTERIOR" to s.fullInterior
                    ).forEach { (key, label) ->
                        FilterChip(selected = projectType == key, onClick = { projectType = key }, label = { Text(label) })
                    }
                }

                Text(s.layoutType, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("L-Shape", "U-Shape", "Parallel", "Straight", "2BHK Full", "3BHK Full").forEach { layout ->
                        FilterChip(selected = layoutType == layout, onClick = { layoutType = layout }, label = { Text(layout) })
                    }
                }

                OutlinedTextField(
                    value = materialGrade,
                    onValueChange = { materialGrade = it },
                    label = { Text(s.materialGrade) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Work Modules (${lineItems.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                lineItems.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${formatNumber(item.areaSqft)} Sq.Ft × ${formatRupees(item.rate)} = ${formatRupees(item.total)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { lineItems.removeAt(idx) }) {
                                Icon(Icons.Filled.Close, contentDescription = s.delete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Add module row
                OutlinedTextField(
                    value = newItemName,
                    onValueChange = { newItemName = it },
                    label = { Text(s.itemName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newItemArea,
                        onValueChange = { newItemArea = it },
                        label = { Text("Sq.Ft / Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newItemRate,
                        onValueChange = { newItemRate = it },
                        label = { Text(s.rate) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val area = newItemArea.toDoubleOrNull() ?: 0.0
                        val rate = newItemRate.toDoubleOrNull() ?: 0.0
                        if (newItemName.isNotBlank() && area > 0 && rate > 0) {
                            lineItems.add(EstimateLineItem(newItemName.trim(), area, rate, area * rate))
                            newItemName = ""; newItemArea = ""; newItemRate = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.addItem)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountStr,
                        onValueChange = { discountStr = it },
                        label = { Text(s.discount) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstStr,
                        onValueChange = { gstStr = it },
                        label = { Text(s.gstPercent) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.notes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.total, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(formatRupees(grandTotal), style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customerName.isNotBlank() && lineItems.isNotEmpty()) {
                        onSave(
                            (existing ?: InteriorEstimateEntity()).copy(
                                estimateNumber = estNumber.ifBlank { defaultNumber },
                                customerName = customerName.trim(),
                                customerPhone = customerPhone.trim(),
                                projectType = projectType,
                                layoutType = layoutType,
                                materialGrade = materialGrade.trim(),
                                items = lineItems.toList(),
                                subtotal = subtotal,
                                discount = discount,
                                gstPercent = gstPct,
                                totalAmount = grandTotal,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = customerName.isNotBlank() && lineItems.isNotEmpty(),
                modifier = Modifier.testTag("save_estimate_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
