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
import androidx.compose.material.icons.filled.Close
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
import com.example.ui.theme.MeasurementHeaderNavy
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextPrimaryInk
import com.example.ui.theme.TextSecondaryInk
import com.example.ui.theme.UdharRed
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
    defaultCategoryTab: Int,
    onSave: (MeasurementEntity) -> Unit,
    onCreatePdf: (MeasurementEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val initialParsed = remember(initial) { initial?.let { MeasurementMetadata.parse(it) } }
    val defaultCategory = remember(initialParsed, defaultCategoryTab) {
        initialParsed?.subCategory ?: MeasurementCategoryOption.STEEL_RAILING
    }

    var step by remember { mutableIntStateOf(1) }

    // Step 1: Customer & Category Dropdown
    var partyName by remember { mutableStateOf(initial?.customerName ?: "") }
    var mobileNumber by remember { mutableStateOf(initial?.customerPhone ?: "") }
    var address by remember { mutableStateOf(initialParsed?.address ?: "") }
    var cityArea by remember { mutableStateOf(initialParsed?.cityArea ?: "") }
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var partyError by remember { mutableStateOf(false) }

    // Step 2: Category Measurements & Extra Charges
    var selectedUnit by remember {
        mutableStateOf(
            initialParsed?.unitMode ?: availableUnitsFor(defaultCategory).first()
        )
    }

    fun editNum(value: Double?): String {
        if (value == null || value <= 0.0) return ""
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    var primaryText by remember {
        mutableStateOf(
            when (initialParsed?.unitMode) {
                MeasurementUnitMode.WEIGHT_KG -> editNum(initial?.totalAreaOrRft)
                MeasurementUnitMode.PIECE -> if ((initial?.quantity ?: 0) > 0 && initial != null) initial.quantity.toString() else editNum(initial?.totalAreaOrRft)
                MeasurementUnitMode.RUNNING_FT -> if (initialParsed.subCategory == MeasurementCategoryOption.STEEL_RAILING) {
                    editNum((initial?.lengthFt ?: 0.0) * 12.0)
                } else {
                    editNum(initial?.totalAreaOrRft ?: initial?.lengthFt)
                }
                MeasurementUnitMode.SQ_FT -> editNum((initial?.lengthFt ?: 0.0) * 12.0)
                null -> ""
            }
        )
    }
    var heightText by remember {
        mutableStateOf(
            when (initialParsed?.unitMode) {
                MeasurementUnitMode.SQ_FT -> editNum((initial?.heightFt ?: 0.0) * 12.0)
                else -> editNum(initial?.heightFt)
            }
        )
    }
    var directSqFtText by remember {
        mutableStateOf(
            if (initialParsed?.unitMode == MeasurementUnitMode.SQ_FT && (initial?.totalAreaOrRft ?: 0.0) > 0.0) {
                String.format(Locale.US, "%.2f", initial!!.totalAreaOrRft)
            } else {
                ""
            }
        )
    }
    var rateText by remember { mutableStateOf(editNum(initial?.rate)) }

    var fittingText by remember { mutableStateOf(editNum(initialParsed?.fittingCharge)) }
    var labourText by remember { mutableStateOf(editNum(initialParsed?.labourCharge)) }
    var transportText by remember { mutableStateOf(editNum(initialParsed?.transportCharge)) }
    var otherText by remember { mutableStateOf(editNum(initialParsed?.otherCharge)) }
    var measurementError by remember { mutableStateOf(false) }

    fun resetAllToStep1() {
        partyName = ""
        mobileNumber = ""
        address = ""
        cityArea = ""
        partyError = false
        selectedCategory = MeasurementCategoryOption.STEEL_RAILING
        selectedUnit = availableUnitsFor(MeasurementCategoryOption.STEEL_RAILING).first()
        categoryExpanded = false
        primaryText = ""
        heightText = ""
        directSqFtText = ""
        rateText = ""
        fittingText = ""
        labourText = ""
        transportText = ""
        otherText = ""
        measurementError = false
        step = 1
    }

    val primaryVal = primaryText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val heightVal = heightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    // Inch -> Feet conversions using (value / 12.0)
    val runningFtFromInch = primaryVal / 12.0
    val autoInchSqFt = (primaryVal / 12.0) * (heightVal / 12.0)

    val sqFtValue = if (selectedCategory == MeasurementCategoryOption.GRILL_GARRILL) {
        autoInchSqFt
    } else {
        directSqFtText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: autoInchSqFt
    }
    val pieceCount = (primaryText.toIntOrNull() ?: primaryVal.toInt()).coerceAtLeast(0)

    val measuredQty: Double = when (selectedUnit) {
        MeasurementUnitMode.RUNNING_FT -> if (selectedCategory == MeasurementCategoryOption.STEEL_RAILING) {
            runningFtFromInch
        } else {
            primaryVal
        }
        MeasurementUnitMode.WEIGHT_KG -> primaryVal
        MeasurementUnitMode.PIECE -> pieceCount.toDouble()
        MeasurementUnitMode.SQ_FT -> sqFtValue
    }

    val rate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val fitting = fittingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val labour = labourText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val transport = transportText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val other = otherText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val workAmount = measuredQty * rate
    val extraTotal = fitting + labour + transport + other
    val grandTotal = workAmount + extraTotal

    fun buildEntityOrNull(): MeasurementEntity? {
        if (partyName.trim().isEmpty()) {
            partyError = true
            step = 1
            return null
        }
        if (measuredQty <= 0.0) {
            measurementError = true
            return null
        }
        val storedQty = if (selectedUnit == MeasurementUnitMode.PIECE) {
            pieceCount.coerceIn(1, 10000)
        } else {
            1
        }
        val storedLengthFt = when (selectedUnit) {
            MeasurementUnitMode.RUNNING_FT -> if (selectedCategory == MeasurementCategoryOption.STEEL_RAILING) {
                runningFtFromInch
            } else {
                primaryVal
            }
            MeasurementUnitMode.SQ_FT -> if (primaryVal > 0.0) primaryVal / 12.0 else measuredQty
            MeasurementUnitMode.PIECE -> pieceCount.toDouble()
            MeasurementUnitMode.WEIGHT_KG -> primaryVal
        }
        val storedHeightFt = when (selectedUnit) {
            MeasurementUnitMode.RUNNING_FT -> if (selectedCategory == MeasurementCategoryOption.STEEL_RAILING) heightVal else 0.0
            MeasurementUnitMode.SQ_FT -> if (heightVal > 0.0) heightVal / 12.0 else 0.0
            MeasurementUnitMode.WEIGHT_KG,
            MeasurementUnitMode.PIECE -> 0.0
        }
        val combinedLocation = MeasurementMetadata.combineSiteLocation(address, cityArea)
        val spec = MeasurementMetadata.buildMaterialSpec(
            subCategory = selectedCategory,
            unitMode = selectedUnit,
            lengthOrPrimary = storedLengthFt,
            heightFt = storedHeightFt,
            totalAreaOrRft = measuredQty
        )
        val encodedNotes = MeasurementMetadata.encodeNotes(
            subCategory = selectedCategory,
            unitMode = selectedUnit,
            fitting = fitting,
            labour = labour,
            transport = transport,
            other = other
        )
        return (initial ?: MeasurementEntity()).copy(
            category = selectedCategory.storageCategory,
            customerName = partyName.trim().take(120),
            customerPhone = mobileNumber.trim().take(30),
            siteLocation = combinedLocation,
            materialSpec = spec,
            lengthFt = storedLengthFt,
            heightFt = storedHeightFt,
            quantity = storedQty,
            totalAreaOrRft = measuredQty,
            rate = rate,
            extraCharges = extraTotal,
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
                .heightIn(max = 640.dp)
                .testTag("steel_measurement_popup"),
            shape = RoundedCornerShape(12.dp),
            color = SurfaceWhite,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Navy Blue Header (#0A2647)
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

                // Scrollable Form Content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step == 1) {
                        SectionLabel("Customer & Category")

                        OutlinedTextField(
                            value = partyName,
                            onValueChange = { partyName = it; if (it.isNotBlank()) partyError = false },
                            label = { Text("Party Name *") },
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
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_address")
                        )

                        OutlinedTextField(
                            value = cityArea,
                            onValueChange = { cityArea = it },
                            label = { Text("City / Area") },
                            singleLine = true,
                            colors = popupFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_city")
                        )

                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = !categoryExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedCategory.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Category") },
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
                                            if (selectedCategory != cat) {
                                                selectedCategory = cat
                                                val units = availableUnitsFor(cat)
                                                if (selectedUnit !in units) {
                                                    selectedUnit = units.first()
                                                }
                                                primaryText = ""
                                                heightText = ""
                                                directSqFtText = ""
                                                measurementError = false
                                            }
                                            categoryExpanded = false
                                        },
                                        modifier = Modifier.testTag("cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    } else {
                        // Step 2: Category Measurements & Extra Charges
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
                                    text = selectedCategory.displayName,
                                    color = MeasurementHeaderNavy,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = partyName.trim(),
                                    color = TextSecondaryInk,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Unit selection only for Balcony (Running Ft / Sq Ft) or Furniture (Kg / Piece / Sq Ft)
                        val unitOptions = availableUnitsFor(selectedCategory)
                        if (unitOptions.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                unitOptions.forEach { mode ->
                                    val active = selectedUnit == mode
                                    val chipLabel = when (mode) {
                                        MeasurementUnitMode.RUNNING_FT -> "Running Ft"
                                        MeasurementUnitMode.SQ_FT -> "Sq Ft"
                                        MeasurementUnitMode.WEIGHT_KG -> "Kg"
                                        MeasurementUnitMode.PIECE -> "Piece"
                                    }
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
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = chipLabel,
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

                        SectionLabel("${selectedCategory.displayName} Measurement")

                        when {
                            selectedCategory == MeasurementCategoryOption.STEEL_RAILING -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Running (Inch) *") },
                                        supportingText = {
                                            Text("= ${format2(runningFtFromInch)} Ft (÷ 12)", color = TextSecondaryInk)
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_running_inch")
                                    )
                                    OutlinedTextField(
                                        value = heightText,
                                        onValueChange = { heightText = it },
                                        label = { Text("Height") },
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

                            selectedUnit == MeasurementUnitMode.RUNNING_FT -> {
                                // Balcony Railing / Wooden Balcony in Running Ft mode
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

                            selectedUnit == MeasurementUnitMode.WEIGHT_KG -> {
                                // Doors, Steel/PVC Furniture in Kg mode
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

                            selectedUnit == MeasurementUnitMode.PIECE -> {
                                // Steel Furniture / PVC Furniture in Piece mode
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = { primaryText = it; measurementError = false },
                                        label = { Text("Piece (Qty) *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_piece")
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text("Rate Per Piece (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_rate")
                                    )
                                }
                            }

                            else -> {
                                // Sq Ft categories: Grill (read-only Auto Sq Ft) & Balcony/Furniture/Glass/Interior/Other (inch ÷ 12)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = primaryText,
                                        onValueChange = {
                                            primaryText = it
                                            measurementError = false
                                            val l = it.toDoubleOrNull() ?: 0.0
                                            val h = heightText.toDoubleOrNull() ?: 0.0
                                            directSqFtText = if (l > 0.0 && h > 0.0) {
                                                format2((l / 12.0) * (h / 12.0))
                                            } else {
                                                ""
                                            }
                                        },
                                        label = { Text("Length (Inch)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_length_inch")
                                    )
                                    OutlinedTextField(
                                        value = heightText,
                                        onValueChange = {
                                            heightText = it
                                            measurementError = false
                                            val l = primaryText.toDoubleOrNull() ?: 0.0
                                            val h = it.toDoubleOrNull() ?: 0.0
                                            directSqFtText = if (l > 0.0 && h > 0.0) {
                                                format2((l / 12.0) * (h / 12.0))
                                            } else {
                                                ""
                                            }
                                        },
                                        label = { Text("Height (Inch)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        colors = popupFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("measurement_height_inch")
                                    )
                                }

                                if (selectedCategory == MeasurementCategoryOption.GRILL_GARRILL) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = "${format2(autoInchSqFt)} Sq Ft",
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
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = directSqFtText,
                                            onValueChange = { directSqFtText = it; measurementError = false },
                                            label = { Text("Total Sq Ft *") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            colors = popupFieldColors(),
                                            modifier = Modifier.weight(1f).testTag("measurement_total_sqft")
                                        )
                                        OutlinedTextField(
                                            value = rateText,
                                            onValueChange = { rateText = it },
                                            label = { Text("Rate / Sq Ft (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            colors = popupFieldColors(),
                                            modifier = Modifier.weight(1f).testTag("measurement_rate")
                                        )
                                    }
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

                        Spacer(Modifier.height(2.dp))
                        SectionLabel("Extra Charges (₹)")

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

                        // Auto Work Amount, Extra Charges & Total Amount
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
                                        "Work Amount (${format2(measuredQty)} ${selectedUnit.unitLabel})",
                                        color = TextSecondaryInk,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        formatRupees(workAmount),
                                        color = TextPrimaryInk,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Extra Charges", color = TextSecondaryInk, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        formatRupees(extraTotal),
                                        color = TextPrimaryInk,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceWhite)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step == 1) {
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
                    } else {
                        OutlinedButton(
                            onClick = { resetAllToStep1() },
                            border = BorderStroke(1.dp, OutlineSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                                .testTag("measurement_step2_reset_button")
                        ) {
                            Text("Reset", color = TextPrimaryInk, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                buildEntityOrNull()?.let { onSave(it) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeasurementHeaderNavy,
                                contentColor = SurfaceWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("measurement_save_button")
                        ) {
                            Text("Save", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                buildEntityOrNull()?.let { onCreatePdf(it) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CopperBrass,
                                contentColor = SurfaceWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("measurement_pdf_button")
                        ) {
                            Text("Create PDF", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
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
