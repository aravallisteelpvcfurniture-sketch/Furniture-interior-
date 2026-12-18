package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MeasurementEntity
import com.example.localization.LocalAppStrings
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.CopperBrass
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.MeasurementHeaderNavy
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextPrimaryInk
import com.example.ui.theme.TextSecondaryInk
import com.example.ui.theme.UdharRed
import com.example.util.MeasurementMetadata
import com.example.util.WindowBillItem
import com.example.util.WindowBillMetadata
import com.example.util.WindowDoorTypeOption
import com.example.util.formatRupees
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AluminiumWindowDialog(
    initial: MeasurementEntity?,
    onSave: (MeasurementEntity) -> Unit,
    onCreatePdf: (MeasurementEntity) -> Unit,
    onShareWhatsApp: (MeasurementEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val initialParsed = remember(initial) { initial?.let { WindowBillMetadata.parse(it) } }

    var step by remember { mutableIntStateOf(1) }

    // Step 1: Customer & Window/Door Type
    var partyName by remember { mutableStateOf(initial?.customerName ?: "") }
    var mobileNumber by remember { mutableStateOf(initial?.customerPhone ?: "") }
    var address by remember { mutableStateOf(initialParsed?.address ?: "") }
    var areaOrCity by remember { mutableStateOf(initialParsed?.areaOrCity ?: "") }
    var selectedType by remember {
        mutableStateOf(initialParsed?.primaryType ?: WindowDoorTypeOption.SLIDING_WINDOW)
    }
    var customType by remember { mutableStateOf(initialParsed?.customType ?: "") }
    var typeDropdownExpanded by remember { mutableStateOf(false) }
    var step2TypeExpanded by remember { mutableStateOf(false) }
    var partyError by remember { mutableStateOf(false) }

    // Step 2: Window Bill Items & Charges
    val billItems = remember(initial) {
        mutableStateListOf<WindowBillItem>().apply {
            if (initialParsed != null && initialParsed.items.size > 1) {
                addAll(initialParsed.items)
            }
        }
    }

    val singleInitialItem = remember(initialParsed) {
        if (initialParsed != null && initialParsed.items.size == 1) initialParsed.items.first() else null
    }

    fun editNum(value: Double?): String {
        if (value == null || value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    var widthInchText by remember { mutableStateOf(editNum(singleInitialItem?.widthInch)) }
    var heightInchText by remember { mutableStateOf(editNum(singleInitialItem?.heightInch)) }
    var qtyText by remember { mutableStateOf((singleInitialItem?.qty ?: 1).toString()) }
    var rateText by remember { mutableStateOf(editNum(singleInitialItem?.ratePerSqFt)) }

    var fittingText by remember { mutableStateOf(editNum(initialParsed?.fittingCharge)) }
    var labourText by remember { mutableStateOf(editNum(initialParsed?.labourCharge)) }
    var transportText by remember { mutableStateOf(editNum(initialParsed?.transportCharge)) }
    var otherText by remember { mutableStateOf(editNum(initialParsed?.otherCharge)) }
    var measurementError by remember { mutableStateOf(false) }

    fun resetDraftFields() {
        widthInchText = ""
        heightInchText = ""
        qtyText = "1"
        rateText = ""
        measurementError = false
    }

    fun resetAllToStep1() {
        partyName = ""
        mobileNumber = ""
        address = ""
        areaOrCity = ""
        partyError = false
        selectedType = WindowDoorTypeOption.SLIDING_WINDOW
        customType = ""
        typeDropdownExpanded = false
        step2TypeExpanded = false
        billItems.clear()
        resetDraftFields()
        fittingText = ""
        labourText = ""
        transportText = ""
        otherText = ""
        step = 1
    }

    val windowLabel = customType.trim().ifBlank { selectedType.displayName }

    val widthInch = widthInchText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val heightInch = heightInchText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val qtyVal = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val rateVal = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val singleSqFt = (widthInch / 12.0) * (heightInch / 12.0)
    val draftTotalSqFt = singleSqFt * qtyVal

    val draftItem: WindowBillItem? = if (widthInch > 0.0 && heightInch > 0.0) {
        WindowBillItem(
            typeOption = selectedType,
            windowLabel = windowLabel,
            widthInch = widthInch,
            heightInch = heightInch,
            qty = qtyVal,
            ratePerSqFt = rateVal
        )
    } else null

    val effectiveItems: List<WindowBillItem> = remember(billItems.toList(), draftItem) {
        if (draftItem != null) billItems.toList() + draftItem else billItems.toList()
    }

    val fitting = fittingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val labour = labourText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val transport = transportText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val other = otherText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val itemsTotal = effectiveItems.sumOf { it.totalAmount }
    val chargesTotal = fitting + labour + transport + other
    val grandTotal = itemsTotal + chargesTotal

    fun buildEntityOrNull(): MeasurementEntity? {
        if (partyName.trim().isEmpty()) {
            partyError = true
            step = 1
            return null
        }
        if (effectiveItems.isEmpty()) {
            measurementError = true
            return null
        }

        val first = effectiveItems.first()
        val combinedSqFt = effectiveItems.sumOf { it.totalSqFt }
        val storedQty = if (effectiveItems.size == 1) {
            first.qty.coerceIn(1, 10000)
        } else {
            effectiveItems.sumOf { it.qty }.coerceIn(1, 10000)
        }
        val weightedRate = if (effectiveItems.size == 1) {
            first.ratePerSqFt
        } else if (combinedSqFt > 0.0) {
            itemsTotal / combinedSqFt
        } else 0.0

        val combinedLocation = MeasurementMetadata.combineSiteLocation(address, areaOrCity)
        val spec = WindowBillMetadata.buildMaterialSpec(effectiveItems)
        val encodedNotes = WindowBillMetadata.encodeNotes(
            customType = customType.trim(),
            fitting = fitting,
            labour = labour,
            transport = transport,
            other = other,
            items = effectiveItems
        )

        return (initial ?: MeasurementEntity()).copy(
            category = "ALUMINIUM_GLASS_BALCONY",
            customerName = partyName.trim().take(120),
            customerPhone = mobileNumber.trim().take(30),
            siteLocation = combinedLocation,
            materialSpec = spec,
            lengthFt = first.widthInch / 12.0,
            heightFt = first.heightInch / 12.0,
            quantity = storedQty,
            totalAreaOrRft = combinedSqFt,
            rate = weightedRate,
            extraCharges = chargesTotal,
            totalAmount = grandTotal,
            notes = encodedNotes
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 650.dp)
                .testTag("aluminium_window_popup"),
            shape = RoundedCornerShape(12.dp),
            color = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Navy Blue (#0A2647) Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MeasurementHeaderNavy)
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aluminium Windows",
                        color = SurfaceWhite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("window_popup_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = s.cancel,
                            tint = SurfaceWhite
                        )
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step == 1) {
                        WindowSectionLabel("Customer Details")

                        OutlinedTextField(
                            value = partyName,
                            onValueChange = { partyName = it; if (it.isNotBlank()) partyError = false },
                            label = { Text("Party Name *") },
                            placeholder = { Text("Enter Party Name") },
                            isError = partyError,
                            supportingText = if (partyError) {
                                { Text("Please enter Party Name", color = UdharRed) }
                            } else null,
                            singleLine = true,
                            colors = windowPopupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("window_party_name")
                        )

                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { mobileNumber = it },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("10-digit Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = windowPopupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("window_mobile")
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            placeholder = { Text("Address") },
                            singleLine = true,
                            colors = windowPopupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("window_address")
                        )

                        OutlinedTextField(
                            value = areaOrCity,
                            onValueChange = { areaOrCity = it },
                            label = { Text("Area or City") },
                            placeholder = { Text("Area or City") },
                            singleLine = true,
                            colors = windowPopupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("window_city")
                        )

                        Spacer(Modifier.height(2.dp))
                        WindowSectionLabel("Window / Door Type")

                        ExposedDropdownMenuBox(
                            expanded = typeDropdownExpanded,
                            onExpandedChange = { typeDropdownExpanded = !typeDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedType.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Window / Door Type") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdownExpanded) },
                                colors = windowPopupFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("window_type_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = typeDropdownExpanded,
                                onDismissRequest = { typeDropdownExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                WindowDoorTypeOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.displayName, color = TextPrimaryInk) },
                                        onClick = {
                                            selectedType = option
                                            typeDropdownExpanded = false
                                        },
                                        modifier = Modifier.testTag("win_type_${option.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customType,
                            onValueChange = { customType = it },
                            label = { Text("Or Write Custom Type") },
                            placeholder = { Text("Enter custom window / door name") },
                            singleLine = true,
                            colors = windowPopupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("window_custom_type")
                        )
                    } else {
                        // Step 2: Multi-Item Window & Door Measurements
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = { step = 1 },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("window_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MeasurementHeaderNavy,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Back", color = MeasurementHeaderNavy, fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                Text(
                                    text = partyName.trim(),
                                    color = MeasurementHeaderNavy,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (areaOrCity.isNotBlank()) {
                                    Text(
                                        text = areaOrCity.trim(),
                                        color = TextSecondaryInk,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Compact Type Switcher on Step 2 so multiple types fit in one bill
                        ExposedDropdownMenuBox(
                            expanded = step2TypeExpanded,
                            onExpandedChange = { step2TypeExpanded = !step2TypeExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = windowLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Window / Door Type") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = step2TypeExpanded) },
                                colors = windowPopupFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("window_step2_type_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = step2TypeExpanded,
                                onDismissRequest = { step2TypeExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                WindowDoorTypeOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.displayName, color = TextPrimaryInk) },
                                        onClick = {
                                            selectedType = option
                                            customType = ""
                                            step2TypeExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = widthInchText,
                                onValueChange = { widthInchText = it; measurementError = false },
                                label = { Text("Width (Inch) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_width_inch")
                            )
                            OutlinedTextField(
                                value = heightInchText,
                                onValueChange = { heightInchText = it; measurementError = false },
                                label = { Text("Height (Inch) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_height_inch")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = qtyText,
                                onValueChange = { qtyText = it },
                                label = { Text("Qty (Nos) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(0.8f).testTag("window_qty")
                            )
                            OutlinedTextField(
                                value = rateText,
                                onValueChange = { rateText = it },
                                label = { Text("Rate / Sq Ft (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1.2f).testTag("window_rate")
                            )
                        }

                        // Read-only Single Sq Ft and Total Sq Ft
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = "${formatWin2(singleSqFt)} Sq.Ft",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Single Sq Ft") },
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_single_sqft")
                            )
                            OutlinedTextField(
                                value = "${formatWin2(draftTotalSqFt)} Sq.Ft",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Total Sq Ft") },
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_total_sqft")
                            )
                        }

                        if (measurementError) {
                            Text(
                                text = "Please enter Width and Height (> 0)",
                                color = UdharRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (draftItem == null) {
                                    measurementError = true
                                } else {
                                    billItems.add(draftItem)
                                    resetDraftFields()
                                }
                            },
                            border = BorderStroke(1.dp, MeasurementHeaderNavy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("window_add_item_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MeasurementHeaderNavy,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "+ Add Item to Bill",
                                color = MeasurementHeaderNavy,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        if (billItems.isNotEmpty()) {
                            WindowSectionLabel("Bill Items (${billItems.size})")
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                billItems.forEachIndexed { index, item ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AlabasterCanvas,
                                        border = BorderStroke(1.dp, OutlineSubtle),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${index + 1}. ${item.windowLabel}",
                                                    color = TextPrimaryInk,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${WindowBillMetadata.formatItemSummary(item)} × ${formatRupees(item.ratePerSqFt)} = ${formatRupees(item.totalAmount)}",
                                                    color = TextSecondaryInk,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { billItems.removeAt(index) },
                                                modifier = Modifier.testTag("remove_window_item_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remove item",
                                                    tint = UdharRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        WindowSectionLabel("Charges (₹)")

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = fittingText,
                                onValueChange = { fittingText = it },
                                label = { Text("Fitting") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_fitting")
                            )
                            OutlinedTextField(
                                value = labourText,
                                onValueChange = { labourText = it },
                                label = { Text("Labour") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_labour")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = transportText,
                                onValueChange = { transportText = it },
                                label = { Text("Transport") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_transport")
                            )
                            OutlinedTextField(
                                value = otherText,
                                onValueChange = { otherText = it },
                                label = { Text("Other Charges") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = windowPopupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("window_other_charges")
                            )
                        }

                        // Auto Windows/Items Total & Total Amount
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AlabasterCanvas,
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "Windows / Items Total (${effectiveItems.size})",
                                        color = TextSecondaryInk,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        formatRupees(itemsTotal),
                                        color = TextPrimaryInk,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.testTag("window_items_total")
                                    )
                                }
                                if (fitting > 0.0) WindowChargeRow("Fitting", fitting)
                                if (labour > 0.0) WindowChargeRow("Labour", labour)
                                if (transport > 0.0) WindowChargeRow("Transport", transport)
                                if (other > 0.0) WindowChargeRow("Other Charges", other)
                                HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(vertical = 2.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "Total Amount",
                                        color = MeasurementHeaderNavy,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        formatRupees(grandTotal),
                                        color = MeasurementHeaderNavy,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("window_total_amount")
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Action Buttons
                HorizontalDivider(color = OutlineSubtle)
                if (step == 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceWhite)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { resetAllToStep1() },
                            border = BorderStroke(1.dp, OutlineSubtle),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("window_reset_button")
                        ) {
                            Text("Reset", color = TextPrimaryInk, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                if (partyName.trim().isEmpty()) {
                                    partyError = true
                                } else {
                                    partyError = false
                                    step = 2
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeasurementHeaderNavy,
                                contentColor = SurfaceWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("window_next_button")
                        ) {
                            Text("Next", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceWhite)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { resetAllToStep1() },
                                border = BorderStroke(1.dp, OutlineSubtle),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("window_step2_reset_button")
                            ) {
                                Text("Reset", color = TextPrimaryInk, maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = { buildEntityOrNull()?.let { onSave(it) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeasurementHeaderNavy,
                                    contentColor = SurfaceWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("window_save_button")
                            ) {
                                Text("Save", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { buildEntityOrNull()?.let { onCreatePdf(it) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CopperBrass,
                                    contentColor = SurfaceWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("window_pdf_button")
                            ) {
                                Text("Create PDF", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = { buildEntityOrNull()?.let { onShareWhatsApp(it) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CreditGreen,
                                    contentColor = SurfaceWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("window_whatsapp_button")
                            ) {
                                Text("WhatsApp", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowChargeRow(label: String, amount: Double) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondaryInk, style = MaterialTheme.typography.bodySmall)
        Text(formatRupees(amount), color = TextPrimaryInk, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WindowSectionLabel(text: String) {
    Text(
        text = text,
        color = MeasurementHeaderNavy,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun windowPopupFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimaryInk,
    unfocusedTextColor = TextPrimaryInk,
    focusedBorderColor = MeasurementHeaderNavy,
    unfocusedBorderColor = OutlineSubtle,
    focusedLabelColor = MeasurementHeaderNavy,
    unfocusedLabelColor = TextSecondaryInk,
    cursorColor = MeasurementHeaderNavy
)

private fun formatWin2(value: Double): String = String.format(Locale.US, "%.2f", value)
