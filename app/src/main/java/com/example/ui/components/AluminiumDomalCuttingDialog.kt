package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ShopSettingsEntity
import com.example.ui.theme.*
import com.example.util.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AluminiumDomalCuttingDialog(
    shop: ShopSettingsEntity?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    // Series toggle: Regular (navy #0A2647) / Domal (amber #b45309)
    var selectedSeries by remember { mutableStateOf(AluminiumSeries.REGULAR) }

    // Blank inputs initially and after Add/Reset
    var selectedType by remember { mutableStateOf<AluminiumWindowType?>(null) }
    var typeExpanded by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    // Multi-window entries
    val windows = remember { mutableStateListOf<AluminiumWindowEntry>() }
    var nextWindowSeq by remember { mutableIntStateOf(1) }

    // Toggleable ₹ Cost Estimate panel with blank rates initially & after Reset
    var showCostPanel by remember { mutableStateOf(false) }
    var pipeRateText by remember { mutableStateOf("") }
    var glassRateText by remember { mutableStateOf("") }
    var rollerRateText by remember { mutableStateOf("") }
    var lockRateText by remember { mutableStateOf("") }
    var rubberRateText by remember { mutableStateOf("") }
    var woolRateText by remember { mutableStateOf("") }

    val summary = remember(windows.toList()) {
        AluminiumDomalCalculator.calculate(windows.toList())
    }

    val rates = remember(
        pipeRateText,
        glassRateText,
        rollerRateText,
        lockRateText,
        rubberRateText,
        woolRateText
    ) {
        AluminiumRatesInput(
            pipeRatePerKg = pipeRateText.toDoubleOrNull() ?: 0.0,
            glassRatePerSqFt = glassRateText.toDoubleOrNull() ?: 0.0,
            rollerRatePerPc = rollerRateText.toDoubleOrNull() ?: 0.0,
            lockRatePerPc = lockRateText.toDoubleOrNull() ?: 0.0,
            rubberRatePerFt = rubberRateText.toDoubleOrNull() ?: 0.0,
            woolRatePerFt = woolRateText.toDoubleOrNull() ?: 0.0
        )
    }

    val costBreakdown = remember(summary, rates) {
        AluminiumDomalCalculator.calculateCosts(summary, rates)
    }

    fun clearEntryInputs() {
        selectedType = null
        qtyText = ""
        widthText = ""
        heightText = ""
        validationMessage = null
    }

    fun resetAll() {
        windows.clear()
        clearEntryInputs()
        pipeRateText = ""
        glassRateText = ""
        rollerRateText = ""
        lockRateText = ""
        rubberRateText = ""
        woolRateText = ""
        showCostPanel = false
    }

    fun addWindowEntry() {
        val type = selectedType
        if (type == null) {
            validationMessage = "Select window type first"
            return
        }
        val w = widthText.toDoubleOrNull()
        val h = heightText.toDoubleOrNull()
        if (w == null || w <= 0.0 || h == null || h <= 0.0) {
            validationMessage = "Enter valid Width & Height (Inch)"
            return
        }
        val q = qtyText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 1
        windows.add(
            AluminiumWindowEntry(
                id = "win_${nextWindowSeq++}",
                series = selectedSeries,
                type = type,
                qty = q,
                widthIn = w,
                heightIn = h
            )
        )
        clearEntryInputs()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 700.dp)
                .testTag("aluminium_domal_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Navy Blue #0A2647 Header Bar + Close (X)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MeasurementHeaderNavy)
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Aluminium & Domal List",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("aluminium_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }

                // Scrollable Body (NO customer/party fields)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 2. Series Buttons: Regular (navy) & Domal (amber #b45309)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val regSelected = selectedSeries == AluminiumSeries.REGULAR
                        Surface(
                            onClick = { selectedSeries = AluminiumSeries.REGULAR },
                            shape = RoundedCornerShape(10.dp),
                            color = if (regSelected) MeasurementHeaderNavy else AppleSurfaceMuted,
                            border = BorderStroke(1.dp, if (regSelected) MeasurementHeaderNavy else AppleBorderLight),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("series_regular_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Regular",
                                    color = if (regSelected) Color.White else MeasurementHeaderNavy,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val domSelected = selectedSeries == AluminiumSeries.DOMAL
                        Surface(
                            onClick = { selectedSeries = AluminiumSeries.DOMAL },
                            shape = RoundedCornerShape(10.dp),
                            color = if (domSelected) ExpenseAmber else AppleSurfaceMuted,
                            border = BorderStroke(1.dp, if (domSelected) ExpenseAmber else AppleBorderLight),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("series_domal_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Domal",
                                    color = if (domSelected) Color.White else ExpenseAmber,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 3. Blank Inputs: Type dropdown, Qty, Width (Inch), Height (Inch)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = typeExpanded,
                            onExpandedChange = { typeExpanded = !typeExpanded },
                            modifier = Modifier.weight(2.1f)
                        ) {
                            OutlinedTextField(
                                value = selectedType?.displayName ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Window Type") },
                                placeholder = { Text("Select Type", color = AppleTextMuted) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MeasurementHeaderNavy,
                                    unfocusedBorderColor = AppleBorderLight,
                                    focusedTextColor = AppleDarkInk,
                                    unfocusedTextColor = AppleDarkInk
                                ),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("window_type_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = typeExpanded,
                                onDismissRequest = { typeExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                AluminiumWindowType.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.displayName, color = AppleDarkInk) },
                                        onClick = {
                                            selectedType = option
                                            validationMessage = null
                                            typeExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = {
                                qtyText = it.filter { ch -> ch.isDigit() }
                            },
                            label = { Text("Qty") },
                            placeholder = { Text("1", color = AppleTextMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MeasurementHeaderNavy,
                                unfocusedBorderColor = AppleBorderLight
                            ),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("window_qty_input")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = {
                                widthText = it
                                validationMessage = null
                            },
                            label = { Text("Width (Inch)") },
                            placeholder = { Text("e.g. 48", color = AppleTextMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MeasurementHeaderNavy,
                                unfocusedBorderColor = AppleBorderLight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("window_width_input")
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = {
                                heightText = it
                                validationMessage = null
                            },
                            label = { Text("Height (Inch)") },
                            placeholder = { Text("e.g. 48", color = AppleTextMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MeasurementHeaderNavy,
                                unfocusedBorderColor = AppleBorderLight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("window_height_input")
                        )
                    }

                    // Live Sq.Ft preview as soon as Width & Height are entered
                    val liveWidthIn = widthText.toDoubleOrNull()
                    val liveHeightIn = heightText.toDoubleOrNull()
                    val liveQty = qtyText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 1
                    if (liveWidthIn != null && liveWidthIn > 0.0 && liveHeightIn != null && liveHeightIn > 0.0) {
                        val singleSqFt = (liveWidthIn * liveHeightIn) / 144.0
                        val totalLiveSqFt = singleSqFt * liveQty
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AravalliNavyContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MeasurementHeaderNavy.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_window_sqft_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (liveQty > 1) "Size Sq.Ft (× $liveQty Qty)" else "Window Area",
                                    color = MeasurementHeaderNavy,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (liveQty > 1) {
                                        "${String.format(Locale.US, "%.2f", singleSqFt)} × $liveQty = ${String.format(Locale.US, "%.2f", totalLiveSqFt)} Sq.Ft"
                                    } else {
                                        "${String.format(Locale.US, "%.2f", singleSqFt)} Sq.Ft"
                                    },
                                    color = ParchiRed,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    validationMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = ParchiRed,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // + Add Window & Reset Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { addWindowEntry() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeasurementHeaderNavy,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.5f)
                                .heightIn(min = 48.dp)
                                .testTag("add_window_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Add Window", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { resetAll() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AppleBorderLight),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleDarkInk),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("reset_aluminium_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Added Window List
                    if (windows.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Windows List (${windows.sumOf { it.qty }} pcs)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AppleDarkInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total: ${String.format(Locale.US, "%.2f", summary.totalWindowSqFt)} Sq.Ft",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ParchiRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            windows.forEachIndexed { idx, win ->
                                val seriesTint = if (win.series == AluminiumSeries.DOMAL) ExpenseAmber else MeasurementHeaderNavy
                                val seriesBg = if (win.series == AluminiumSeries.DOMAL) ExpenseAmberBg else AravalliNavyContainer
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AppleSurfaceMuted,
                                    border = BorderStroke(1.dp, AppleBorderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = seriesBg
                                        ) {
                                            Text(
                                                text = win.series.displayName,
                                                color = seriesTint,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${idx + 1}. ${win.type.displayName}",
                                                color = AppleDarkInk,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${AluminiumDomalCalculator.formatDim(win.widthIn)}\" × ${AluminiumDomalCalculator.formatDim(win.heightIn)}\" • Qty ${win.qty} • ${String.format(Locale.US, "%.2f", win.totalSqFt)} Sq.Ft",
                                                color = AppleTextMuted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        IconButton(
                                            onClick = { windows.removeAll { it.id == win.id } },
                                            modifier = Modifier.testTag("remove_window_${win.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove Window",
                                                tint = ParchiRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Total Mal Ki Parchi (Red #dc2626 Bold Counts + Auto 12 Ft / 16 Ft Pipe + Wastage)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ReportCanvasCream,
                            border = BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("total_mal_ki_parchi_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total Mal Ki Parchi",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MeasurementHeaderNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", summary.grandPipeWeightKg)} Kg",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ParchiRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                HorizontalDivider(color = AppleBorderLight)

                                summary.seriesSummaries.forEach { sSummary ->
                                    val sColor = if (sSummary.series == AluminiumSeries.DOMAL) ExpenseAmber else MeasurementHeaderNavy
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${sSummary.series.displayName} Series (~${sSummary.series.kgPerFt} kg/ft)",
                                                color = sColor,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.2f", sSummary.totalWeightKg)} Kg",
                                                color = AppleDarkInk,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        sSummary.outerFramePlan?.let { plan ->
                                            ParchiLineRow(
                                                title = "Outer Frame",
                                                redValue = plan.redSummary,
                                                subNote = "Waste ${String.format(Locale.US, "%.1f", plan.wasteFt)} Ft"
                                            )
                                        }
                                        sSummary.shutterPipePlan?.let { plan ->
                                            ParchiLineRow(
                                                title = "Shutter Pipe",
                                                redValue = plan.redSummary,
                                                subNote = "Waste ${String.format(Locale.US, "%.1f", plan.wasteFt)} Ft"
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Total Pipe Wastage",
                                        color = AppleTextMuted,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", summary.grandWasteFt)} Ft (${String.format(Locale.US, "%.2f", summary.grandWasteWeightKg)} Kg)",
                                        color = ParchiRed,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                HorizontalDivider(color = AppleBorderLight)

                                // Glass Cutting Sizes + SqFt + pcs
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Glass Total",
                                        color = AppleDarkInk,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", summary.totalGlassSqFt)} SqFt (${summary.totalGlassPcs} pcs)",
                                        color = ParchiRed,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                summary.glassCuts.forEach { g ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "• ${g.windowLabel}",
                                            color = AppleTextMuted,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${AluminiumDomalCalculator.formatDim(g.widthIn)}\"×${AluminiumDomalCalculator.formatDim(g.heightIn)}\" (${g.pieceCount} pcs)",
                                            color = ParchiRed,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                HorizontalDivider(color = AppleBorderLight)

                                // Accessories: Rubber, Wool Pile, Rollers, Locks
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AccessoryStatCell(
                                        label = "Rubber",
                                        value = "${summary.totalRubberFt.toInt()} Ft",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AccessoryStatCell(
                                        label = "Wool Pile",
                                        value = "${summary.totalWoolFt.toInt()} Ft",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AccessoryStatCell(
                                        label = "Rollers",
                                        value = "${summary.totalRollers} pcs",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AccessoryStatCell(
                                        label = "Locks",
                                        value = "${summary.totalLocks} pcs",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // 6. Toggleable ₹ Cost Estimate Button & Panel
                        OutlinedButton(
                            onClick = { showCostPanel = !showCostPanel },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (showCostPanel) MeasurementHeaderNavy else AppleBorderLight),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (showCostPanel) AravalliNavyContainer.copy(alpha = 0.35f) else SurfaceWhite,
                                contentColor = MeasurementHeaderNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("toggle_cost_estimate_button")
                        ) {
                            Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showCostPanel) "Hide ₹ Cost Estimate" else "₹ Cost Estimate",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        AnimatedVisibility(visible = showCostPanel) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AppleSurfaceMuted,
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cost_estimate_panel")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RateField("Pipe (₹/Kg)", pipeRateText, { pipeRateText = it }, Modifier.weight(1f).testTag("rate_pipe_kg"))
                                        RateField("Glass (₹/SqFt)", glassRateText, { glassRateText = it }, Modifier.weight(1f).testTag("rate_glass_sqft"))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RateField("Roller (₹/Pc)", rollerRateText, { rollerRateText = it }, Modifier.weight(1f).testTag("rate_roller_pc"))
                                        RateField("Lock (₹/Pc)", lockRateText, { lockRateText = it }, Modifier.weight(1f).testTag("rate_lock_pc"))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RateField("Rubber (₹/Ft)", rubberRateText, { rubberRateText = it }, Modifier.weight(1f).testTag("rate_rubber_ft"))
                                        RateField("Wool (₹/Ft)", woolRateText, { woolRateText = it }, Modifier.weight(1f).testTag("rate_wool_ft"))
                                    }

                                    HorizontalDivider(color = AppleBorderLight)

                                    CostSummaryRow("Pipe Cost", costBreakdown.pipeCost)
                                    CostSummaryRow("Waste Value (in pipe)", costBreakdown.wasteCost, valueColor = ParchiRed)
                                    CostSummaryRow("Glass Cost", costBreakdown.glassCost)
                                    CostSummaryRow("Rollers Cost", costBreakdown.rollersCost)
                                    CostSummaryRow("Locks Cost", costBreakdown.locksCost)
                                    CostSummaryRow("Rubber Cost", costBreakdown.rubberCost)
                                    CostSummaryRow("Wool Cost", costBreakdown.woolCost)

                                    HorizontalDivider(color = AppleBorderLight)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Total Estimate",
                                            color = MeasurementHeaderNavy,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = formatRupees(costBreakdown.totalEstimate),
                                            color = MeasurementHeaderNavy,
                                            style = MonoMetricLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Bottom Footer: PDF Bill & WhatsApp Share
                HorizontalDivider(color = AppleBorderLight)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceWhite)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            PdfGenerator.printOrShareAluminiumCuttingPdf(
                                context = context,
                                summary = summary,
                                costs = costBreakdown,
                                showCostSection = showCostPanel || costBreakdown.totalEstimate > 0.0,
                                shop = shop
                            )
                        },
                        enabled = windows.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeasurementHeaderNavy,
                            contentColor = Color.White,
                            disabledContainerColor = AppleSurfacePill,
                            disabledContentColor = AppleTextMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("aluminium_pdf_bill_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF Bill", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            PdfGenerator.shareAluminiumCuttingWhatsApp(
                                context = context,
                                summary = summary,
                                costs = costBreakdown,
                                showCostSection = showCostPanel || costBreakdown.totalEstimate > 0.0,
                                shop = shop
                            )
                        },
                        enabled = windows.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CreditGreen,
                            contentColor = Color.White,
                            disabledContainerColor = AppleSurfacePill,
                            disabledContentColor = AppleTextMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("aluminium_whatsapp_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ParchiLineRow(
    title: String,
    redValue: String,
    subNote: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = AppleDarkInk,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = redValue,
            color = ParchiRed,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = subNote,
            color = AppleTextMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun AccessoryStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = AppleTextMuted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
        Text(
            text = value,
            color = ParchiRed,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun RateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("0", color = AppleTextMuted) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceWhite,
            unfocusedContainerColor = SurfaceWhite,
            focusedBorderColor = MeasurementHeaderNavy,
            unfocusedBorderColor = AppleBorderLight
        ),
        modifier = modifier
    )
}

@Composable
private fun CostSummaryRow(
    label: String,
    amount: Double,
    valueColor: Color = AppleDarkInk
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = AppleTextMuted,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = formatRupees(amount),
            color = valueColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
