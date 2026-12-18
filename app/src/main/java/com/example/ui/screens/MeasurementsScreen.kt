package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
import com.example.data.local.MeasurementEntity
import com.example.data.repository.UserRole
import com.example.localization.LocalAppStrings
import com.example.ui.components.AluminiumWindowDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SteelMeasurementDialog
import com.example.ui.theme.*
import com.example.util.MeasurementMetadata
import com.example.util.PdfGenerator
import com.example.util.WindowBillMetadata
import com.example.util.formatDate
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

    val isWindowScreen = initialTab == 1
    val filteredMeasurements = remember(measurements, isWindowScreen) {
        if (isWindowScreen) {
            measurements.filter { it.category == "ALUMINIUM_GLASS_BALCONY" }
        } else {
            measurements.filter { it.category != "ALUMINIUM_GLASS_BALCONY" }
        }
    }

    var editingMeasurement by remember { mutableStateOf<MeasurementEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MeasurementEntity?>(null) }

    Box(modifier = Modifier.fillMaxSize().testTag("measurements_screen")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredMeasurements.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = if (isWindowScreen) Icons.Filled.Window else Icons.Filled.Straighten,
                        message = s.noRecordsYet,
                        actionLabel = s.addMeasurement,
                        onAction = { editingMeasurement = null; showDialog = true }
                    )
                }
            } else {
                items(filteredMeasurements, key = { it.id }) { m ->
                    val isWinBill = WindowBillMetadata.isWindowBill(m) || m.category == "ALUMINIUM_GLASS_BALCONY"
                    val unitLabel: String
                    val dimensionLine: String
                    if (isWinBill) {
                        val winParsed = remember(m.id, m.notes, m.siteLocation, m.extraCharges) {
                            WindowBillMetadata.parse(m)
                        }
                        unitLabel = "Sq.Ft"
                        dimensionLine = WindowBillMetadata.formatDimensionLine(m, winParsed)
                    } else {
                        val parsed = remember(m.id, m.notes, m.category, m.siteLocation, m.extraCharges) {
                            MeasurementMetadata.parse(m)
                        }
                        unitLabel = parsed.unitMode.unitLabel
                        dimensionLine = MeasurementMetadata.formatDimensionLine(m, parsed)
                    }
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
                                        dimensionLine,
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
                                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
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

        ExtendedFloatingActionButton(
            onClick = { editingMeasurement = null; showDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addMeasurement) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_measurement_fab")
        )
    }

    if (showDialog) {
        if (isWindowScreen) {
            AluminiumWindowDialog(
                initial = editingMeasurement,
                onSave = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                },
                onCreatePdf = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                    PdfGenerator.shareMeasurementPdf(context, saved, shop)
                },
                onShareWhatsApp = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                    PdfGenerator.shareMeasurementWhatsAppPdf(context, saved, shop)
                },
                onDismiss = { showDialog = false }
            )
        } else {
            SteelMeasurementDialog(
                initial = editingMeasurement,
                defaultCategoryTab = initialTab,
                onSave = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                },
                onCreatePdf = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                    PdfGenerator.shareMeasurementPdf(context, saved, shop)
                },
                onShareWhatsApp = { saved ->
                    viewModel.saveMeasurement(saved)
                    showDialog = false
                    PdfGenerator.shareMeasurementWhatsAppPdf(context, saved, shop)
                },
                onDismiss = { showDialog = false }
            )
        }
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

