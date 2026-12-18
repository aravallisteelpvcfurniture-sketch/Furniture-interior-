package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.example.util.MeasurementBillItem
import com.example.util.MeasurementCategoryOption
import com.example.util.MeasurementMetadata
import com.example.util.MeasurementUnitMode
import com.example.util.availableUnitsFor
import com.example.util.formatRupees
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SteelMeasurementDialog(
    initial: MeasurementEntity?,
    defaultCategoryTab: Int = 0,
    onSave: (MeasurementEntity) -> Unit,
    onCreatePdf: (MeasurementEntity) -> Unit,
    onShareWhatsApp: (MeasurementEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val initialParsed = remember(initial) { initial?.let { MeasurementMetadata.parse(it) } }
    val defaultCategory = remember(initialParsed, defaultCategoryTab) {
        initialParsed?.subCategory ?: MeasurementCategoryOption.STEEL_RAILING
    }

    var step by remember { mutableIntStateOf(1) }

    // Step 1: Customer & Category
    var partyName by remember { mutableStateOf(initial?.customerName ?: "") }
    var mobileNumber by remember { mutableStateOf(initial?.customerPhone ?: "") }
    var address by remember { mutableStateOf(initialParsed?.address ?: "") }
    var areaOrCity by remember { mutableStateOf(initialParsed?.cityArea ?: "") }
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var customCategory by remember { mutableStateOf(initialParsed?.customCategory ?: "") }
    var categoryExpanded by remember { mutableStateOf(false) }
    var step2CategoryExpanded by remember { mutableStateOf(false) }
    var partyError by remember { mutableStateOf(false) }

    // Step 2: Bill Items & Charges
    val billItems = remember(initial) {
        mutableStateListOf<MeasurementBillItem>().apply {
            if (initialParsed != null && initialParsed.items.size > 1) {
                addAll(initialParsed.items)
            }
        }
    }

    val singleInitialItem = remember(initialParsed) {
        if (initialParsed != null && initialParsed.items.size == 1) initialParsed.items.first() else null
    }

    var selectedUnit by remember {
        mutableStateOf(
            singleInitialItem?.unitMode
                ?: initialParsed?.unitMode
                ?: availableUnitsFor(defaultCategory).first()
        )
    }

    fun editNum(value: Double?): String {
        if (value == null || value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    var primaryText by remember {
        mutableStateOf(
            if (singleInitialItem != null) {
                when {
                    singleInitialItem.categoryOption == MeasurementCategoryOption.GRILL_GARRILL ->
                        editNum(singleInitialItem.primaryInput)
                    singleInitialItem.unitMode == MeasurementUnitMode.QTY ->
                        editNum(singleInitialItem.measuredQty)
                    else -> editNum(singleInitialItem.measuredQty)
                }
            } else ""
        )
    }
    var heightText by remember {
        mutableStateOf(
            if (singleInitialItem != null &&
                (singleInitialItem.categoryOption == MeasurementCategoryOption.GRILL_GARRILL ||
                    singleInitialItem.categoryOption == MeasurementCategoryOption.STEEL_RAILING)
            ) {
                editNum(singleInitialItem.secondaryInput)
            } else ""
        )
    }
    var rateText by remember { mutableStateOf(editNum(singleInitialItem?.rate)) }

    var fittingText by remember { mutableStateOf(editNum(initialParsed?.fittingCharge)) }
    var labourText by remember { mutableStateOf(editNum(initialParsed?.labourCharge)) }
    var transportText by remember { mutableStateOf(editNum(initialParsed?.transportCharge)) }
    var otherText by remember { mutableStateOf(editNum(initialParsed?.otherCharge)) }
    var measurementError by remember { mutableStateOf(false) }

    fun resetDraftFields() {
        primaryText = ""
        heightText = ""
        rateText = ""
        measurementError = false
    }

    fun resetAllToStep1() {
        partyName = ""
        mobileNumber = ""
        address = ""
        areaOrCity = ""
        partyError = false
        selectedCategory = MeasurementCategoryOption.STEEL_RAILING
        customCategory = ""
        selectedUnit = availableUnitsFor(MeasurementCategoryOption.STEEL_RAILING).first()
        categoryExpanded = false
        step2CategoryExpanded = false
        billItems.clear()
        resetDraftFields()
        fittingText = ""
        labourText = ""
        transportText = ""
        otherText = ""
        step = 1
    }

    val activeCategoryLabel = customCategory.trim().ifBlank { selectedCategory.displayName }

    val primaryVal = primaryText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val heightVal = heightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val grillAutoSqFt = if (selectedCategory == MeasurementCategoryOption.GRILL_GARRILL) {
        (primaryVal / 12.0) * (heightVal / 12.0)
    } else {
        0.0
    }

    val draftMeasuredQty: Double = when {
        selectedCategory == MeasurementCategoryOption.GRILL_GARRILL -> grillAutoSqFt
        else -> primaryVal
    }
    val draftRate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val draftTotal = draftMeasuredQty * draftRate

    val draftItem: MeasurementBillItem? = if (draftMeasuredQty > 0.0) {
        MeasurementBillItem(
            categoryOption = selectedCategory,
            categoryLabel = activeCategoryLabel,
            unitMode = selectedUnit,
            primaryInput = primaryVal,
            secondaryInput = if (selectedCategory == MeasurementCategoryOption.GRILL_GARRILL ||
                selectedCategory == MeasurementCategoryOption.STEEL_RAILING
            ) heightVal else 0.0,
            measuredQty = draftMeasuredQty,
            rate = draftRate,
            total = draftTotal
        )
    } else null

    val effectiveItems: List<MeasurementBillItem> = remember(billItems.toList(), draftItem) {
        if (draftItem != null) billItems.toList() + draftItem else billItems.toList()
    }

    val fitting = fittingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val labour = labourText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val transport = transportText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val other = otherText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val itemsTotal = effectiveItems.sumOf { it.total }
    val chargesTotal = fitting + labour + transport + other
    val grandTotal = itemsTotal + chargesTotal

    fun selectCategory(cat: MeasurementCategoryOption, clearCustom: Boolean = false) {
        selectedCategory = cat
        if (clearCustom) {
            customCategory = ""
        }
        val units = availableUnitsFor(cat)
        if (selectedUnit !in units) {
            selectedUnit = units.first()
        }
        resetDraftFields()
    }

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

        val firstItem = effectiveItems.first()
        val combinedQtySum = effectiveItems.sumOf { it.measuredQty }
        val storedQtyInt = if (effectiveItems.size == 1 && firstItem.unitMode == MeasurementUnitMode.QTY) {
            firstItem.measuredQty.toInt().coerceIn(1, 10000)
        } else {
            effectiveItems.size.coerceIn(1, 10000)
        }
        val storedLengthFt = if (firstItem.categoryOption == MeasurementCategoryOption.GRILL_GARRILL) {
            firstItem.primaryInput / 12.0
        } else {
            firstItem.measuredQty
        }
        val storedHeightFt = when {
            firstItem.categoryOption == MeasurementCategoryOption.GRILL_GARRILL -> firstItem.secondaryInput / 12.0
            firstItem.categoryOption == MeasurementCategoryOption.STEEL_RAILING -> firstItem.secondaryInput
            else -> 0.0
        }
        val weightedRate = if (effectiveItems.size == 1) {
            firstItem.rate
        } else if (combinedQtySum > 0.0) {
            itemsTotal / combinedQtySum
        } else {
            0.0
        }

        val combinedLocation = MeasurementMetadata.combineSiteLocation(address, areaOrCity)
        val spec = MeasurementMetadata.buildBillMaterialSpec(effectiveItems)
        val encodedNotes = MeasurementMetadata.encodeBillNotes(
            customCategory = customCategory.trim(),
            fitting = fitting,
            labour = labour,
            transport = transport,
            other = other,
            items = effectiveItems
        )

        return (initial ?: MeasurementEntity()).copy(
            category = "STEEL_RAILING",
            customerName = partyName.trim().take(120),
            customerPhone = mobileNumber.trim().take(30),
            siteLocation = combinedLocation,
            materialSpec = spec,
            lengthFt = storedLengthFt,
            heightFt = storedHeightFt,
            quantity = storedQtyInt,
            totalAreaOrRft = combinedQtySum,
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
                .testTag("steel_measurement_popup"),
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
                        text = "Steel Measurement",
                        color = SurfaceWhite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("measurement_popup_close")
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
                        SectionLabel("Customer Details")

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
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_party_name")
                        )

                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { mobileNumber = it },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("10-digit Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_mobile")
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            placeholder = { Text("Address") },
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_address")
                        )

                        OutlinedTextField(
                            value = areaOrCity,
                            onValueChange = { areaOrCity = it },
                            label = { Text("Area or City") },
                            placeholder = { Text("Area or City") },
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_city")
                        )

                        Spacer(Modifier.height(2.dp))
                        SectionLabel("Category")

                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = !categoryExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedCategory.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Category") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                colors = popupFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("measurement_category_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                MeasurementCategoryOption.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.displayName, color = TextPrimaryInk) },
                                        onClick = {
                                            selectCategory(cat, clearCustom = false)
                                            categoryExpanded = false
                                        },
                                        modifier = Modifier.testTag("cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customCategory,
                            onValueChange = { customCategory = it },
                            label = { Text("Or Write Custom Category") },
                            placeholder = { Text("Enter custom category name") },
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_custom_category")
                        )
                    } else {
                        // Step 2: Multi-Item Measurement Builder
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
                                    .testTag("measurement_back_button")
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

                        // Compact Category Switcher on Step 2 so user can add different categories to same bill
                        ExposedDropdownMenuBox(
                            expanded = step2CategoryExpanded,
                            onExpandedChange = { step2CategoryExpanded = !step2CategoryExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = activeCategoryLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Item Category") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = step2CategoryExpanded) },
                                colors = popupFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("measurement_step2_category_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = step2CategoryExpanded,
                                onDismissRequest = { step2CategoryExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                MeasurementCategoryOption.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.displayName, color = TextPrimaryInk) },
                                        onClick = {
                                            selectCategory(cat, clearCustom = true)
                                            step2CategoryExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Balcony Running Ft / Sq Ft selector ONLY for Balcony Railing & Wooden Balcony
                        val unitOptions = availableUnitsFor(selectedCategory)
                        if (unitOptions.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                unitOptions.forEach { mode ->
                                    val active = selectedUnit == mode
                                    val label = if (mode == MeasurementUnitMode.RUNNING_FT) "Running Ft" else "Sq Ft"
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (active) MeasurementHeaderNavy else SurfaceWhite,
                                        border = BorderStroke(1.dp, if (active) MeasurementHeaderNavy else OutlineSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                selectedUnit = mode
                                                measurementError = false
                                            }
                                            .testTag("unit_${mode.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                            Text(
                                                text = label,
                                                color = if (active) SurfaceWhite else TextPrimaryInk,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Category-Specific Measurement Fields
                        when {
                            selectedCategory == MeasurementCategoryOption.STEEL_RAILING -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Running Ft *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_running_ft")
                                    )
                                    OutlinedTextField(
                                        value = heightText,
                                        onValueChange = { heightText = it },
                                        label = { Text("Height (Ft)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_height")
                                    )
                                }
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it },
                                    label = { Text("Rate Per Ft (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    colors = popupFieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("measurement_rate")
                                )
                            }

                            selectedCategory == MeasurementCategoryOption.GRILL_GARRILL -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Length (Inch) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_length_inch")
                                    )
                                    OutlinedTextField(
                                        value = heightText,
                                        onValueChange = { heightText = it; measurementError = false },
                                        label = { Text("Height (Inch) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_height_inch")
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = "${format2(grillAutoSqFt)} Sq Ft",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Auto Total Sq Ft") },
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_auto_sqft")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Rate Per Sq Ft (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }

                            selectedCategory == MeasurementCategoryOption.STEEL_FURNITURE -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Qty *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_qty")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Price (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }

                            selectedUnit == MeasurementUnitMode.WEIGHT_KG -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Weight (Kg) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_weight_kg")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Rate Per Kg (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }

                            selectedUnit == MeasurementUnitMode.RUNNING_FT -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Running Ft *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_running_ft")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Rate Per Ft (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }

                            else -> {
                                // Direct Sq Ft (Balcony Railing Sq Ft / Wooden Balcony Sq Ft / Other Work)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Sq Ft *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_total_sqft")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Rate Per Sq Ft (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }
                        }

                        if (measurementError) {
                            Text(
                                text = "Please enter valid measurement (> 0)",
                                color = UdharRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        // "+ Add Item to Bill" Action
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
                                .testTag("measurement_add_item_button")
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

                        // Added Items List with Remove option
                        if (billItems.isNotEmpty()) {
                            SectionLabel("Bill Items (${billItems.size})")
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
                                                    text = "${index + 1}. ${item.categoryLabel}",
                                                    color = TextPrimaryInk,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${MeasurementMetadata.formatItemQuantitySummary(item)} × ${formatRupees(item.rate)} = ${formatRupees(item.total)}",
                                                    color = TextSecondaryInk,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { billItems.removeAt(index) },
                                                modifier = Modifier.testTag("remove_bill_item_$index")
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
                        SectionLabel("Charges (₹)")

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = fittingText,
                                onValueChange = { fittingText = it },
                                label = { Text("Fitting") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = popupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("measurement_fitting")
                            )
                            OutlinedTextField(
                                value = labourText,
                                onValueChange = { labourText = it },
                                label = { Text("Labour") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = popupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("measurement_labour")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = transportText,
                                onValueChange = { transportText = it },
                                label = { Text("Transport") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = popupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("measurement_transport")
                            )
                            OutlinedTextField(
                                value = otherText,
                                onValueChange = { otherText = it },
                                label = { Text("Other Charges") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = popupFieldColors(),
                                modifier = Modifier.weight(1f).testTag("measurement_other_charges")
                            )
                        }

                        // Auto Items Total & Total Amount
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
                                        "Items Total (${effectiveItems.size})",
                                        color = TextSecondaryInk,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        formatRupees(itemsTotal),
                                        color = TextPrimaryInk,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.testTag("measurement_items_total")
                                    )
                                }
                                if (fitting > 0.0) {
                                    ChargeRow("Fitting", fitting)
                                }
                                if (labour > 0.0) {
                                    ChargeRow("Labour", labour)
                                }
                                if (transport > 0.0) {
                                    ChargeRow("Transport", transport)
                                }
                                if (other > 0.0) {
                                    ChargeRow("Other Charges", other)
                                }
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
                                        modifier = Modifier.testTag("measurement_total_amount")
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
                                .testTag("measurement_reset_button")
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
                                .testTag("measurement_next_button")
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
                                    .testTag("measurement_step2_reset_button")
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
                                    .testTag("measurement_save_button")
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
                                    .testTag("measurement_pdf_button")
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
                                    .testTag("measurement_whatsapp_button")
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
private fun ChargeRow(label: String, amount: Double) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondaryInk, style = MaterialTheme.typography.bodySmall)
        Text(formatRupees(amount), color = TextPrimaryInk, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MeasurementHeaderNavy,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun popupFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimaryInk,
    unfocusedTextColor = TextPrimaryInk,
    focusedBorderColor = MeasurementHeaderNavy,
    unfocusedBorderColor = OutlineSubtle,
    focusedLabelColor = MeasurementHeaderNavy,
    unfocusedLabelColor = TextSecondaryInk,
    cursorColor = MeasurementHeaderNavy
)

private fun format2(value: Double): String = String.format(Locale.US, "%.2f", value)
