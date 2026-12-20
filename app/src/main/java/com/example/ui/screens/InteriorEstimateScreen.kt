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
import com.example.data.local.InteriorEstimateEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PvcMeasurementDialog
import com.example.ui.theme.*
import com.example.util.PdfGenerator
import com.example.util.PvcEstimateCodec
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
                    PdfGenerator.writeEstimatePdf(out, est, shop, context)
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
        PvcMeasurementDialog(
            initial = editingEstimate,
            defaultEstimateNumber = viewModel.nextEstimateNumber(),
            onSave = { saved ->
                viewModel.saveEstimate(saved)
                showFormDialog = false
            },
            onPrintPdf = { saved, _ ->
                viewModel.saveEstimate(saved)
                showFormDialog = false
                PdfGenerator.printPvcEstimateBill(context, saved, shop)
            },
            onShareWhatsApp = { saved, _, waText ->
                viewModel.saveEstimate(saved)
                showFormDialog = false
                PdfGenerator.sharePvcWhatsAppBill(context, saved.customerPhone, waText)
            },
            onDismiss = { showFormDialog = false }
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
                            val isNag = item.name.contains("[Nag]")
                            val qtyUnitLabel = if (isNag) "${formatNumber(item.areaSqft)} Nag" else "${formatNumber(item.areaSqft)} Sq.Ft"
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${item.name} ($qtyUnitLabel × ${formatRupees(item.rate)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(formatRupees(item.total), style = MonoMetricMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            val context = LocalContext.current
            val parsedPvc = remember(estimate) { PvcEstimateCodec.parseEstimate(estimate) }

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
                if (parsedPvc.isPvcPop && parsedPvc.items.isNotEmpty()) {
                    Button(
                        onClick = {
                            val waText = PvcEstimateCodec.formatWhatsAppBillText(
                                partyName = parsedPvc.partyName,
                                partyPhone = parsedPvc.partyPhone,
                                partyAddress = parsedPvc.partyAddress,
                                items = parsedPvc.items,
                                dateMillis = estimate.dateMillis
                            )
                            PdfGenerator.sharePvcWhatsAppBill(context, parsedPvc.partyPhone, waText)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CreditGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (estimate.status != "CONVERTED") {
                    Button(
                        onClick = onConvertToBill,
                        colors = ButtonDefaults.buttonColors(containerColor = CopperBrass),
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
