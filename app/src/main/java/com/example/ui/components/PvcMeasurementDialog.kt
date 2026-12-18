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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.InteriorEstimateEntity
import com.example.ui.theme.AppleBorderLight
import com.example.ui.theme.AppleDarkInk
import com.example.ui.theme.AppleSurfaceMuted
import com.example.ui.theme.AppleSurfacePill
import com.example.ui.theme.AppleTextMuted
import com.example.ui.theme.CreditGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UdharRed
import com.example.util.PvcBillItem
import com.example.util.PvcCategory
import com.example.util.PvcEstimateCodec
import com.example.util.PvcSheetPacker
import com.example.util.fmtClean
import com.example.util.formatRupees

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PvcMeasurementDialog(
    initial: InteriorEstimateEntity?,
    defaultEstimateNumber: String,
    onSave: (InteriorEstimateEntity) -> Unit,
    onPrintPdf: (InteriorEstimateEntity, List<PvcBillItem>) -> Unit,
    onShareWhatsApp: (InteriorEstimateEntity, List<PvcBillItem>, String) -> Unit,
    onDismiss: () -> Unit
) {
    val parsedInitial = remember(initial) {
        initial?.let { PvcEstimateCodec.parseEstimate(it) }
    }

    var currentScreen by remember {
        mutableIntStateOf(if (parsedInitial != null && parsedInitial.items.isNotEmpty()) 2 else 1)
    }

    // Screen 1 — Party Details Only (3 inputs)
    var partyName by remember { mutableStateOf(parsedInitial?.partyName ?: initial?.customerName ?: "") }
    var mobileNumber by remember { mutableStateOf(parsedInitial?.partyPhone ?: initial?.customerPhone ?: "") }
    var address by remember { mutableStateOf(parsedInitial?.partyAddress ?: "") }
    var partyNameError by remember { mutableStateOf(false) }

    // Screen 2 — Measurement & Billing State
    var selectedCategory by remember { mutableStateOf(PvcCategory.MODULAR_KITCHEN) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }
    var isBoxMode by remember { mutableStateOf(false) }

    var heightText by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf("") }
    var depthText by remember { mutableStateOf("") }
    var shelvesText by remember { mutableStateOf("0") }
    var qtyText by remember { mutableStateOf("1") }
    var rateText by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf(false) }

    val savedItems = remember(initial) {
        mutableStateListOf<PvcBillItem>().apply {
            if (parsedInitial != null) addAll(parsedInitial.items)
        }
    }

    val isNagMode = selectedCategory.isNagMode
    val heightIn = heightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val widthIn = widthText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val depthIn = if (isBoxMode) (depthText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0) else 0.0
    val shelves = if (isBoxMode) (shelvesText.toIntOrNull()?.coerceAtLeast(0) ?: 0) else 0
    val qty = qtyText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val rate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val liveAreaSqFt = if (isNagMode) 0.0 else ((heightIn * widthIn) / 144.0) * qty
    val liveDoorPack = remember(isNagMode, heightIn, widthIn, qty) {
        if (isNagMode) null else PvcSheetPacker.calculateDoorPacking(heightIn, widthIn, qty)
    }
    val liveBoxPack = remember(isNagMode, isBoxMode, heightIn, widthIn, depthIn, shelves, qty) {
        if (isNagMode || !isBoxMode) null else PvcSheetPacker.calculateBoxPacking(heightIn, widthIn, depthIn, shelves, qty)
    }
    val liveAmount = if (isNagMode) qty.toDouble() * rate else liveAreaSqFt * rate

    val grandTotal = savedItems.sumOf { it.totalAmount }

    fun resetCurrentItemFields() {
        noteText = ""
        heightText = ""
        widthText = ""
        depthText = ""
        shelvesText = "0"
        qtyText = "1"
        rateText = ""
        inputError = false
    }

    fun tryAddCurrentItem(): Boolean {
        val valid = if (isNagMode) {
            qty > 0
        } else {
            heightIn > 0.0 && widthIn > 0.0 && qty > 0 && (!isBoxMode || depthIn > 0.0)
        }
        if (!valid) {
            inputError = true
            return false
        }
        savedItems.add(
            PvcBillItem(
                category = selectedCategory,
                isBoxMode = if (isNagMode) false else isBoxMode,
                heightIn = heightIn,
                widthIn = widthIn,
                depthIn = depthIn,
                shelves = shelves,
                qty = qty,
                rate = rate,
                note = noteText.trim()
            )
        )
        resetCurrentItemFields()
        return true
    }

    fun buildCurrentEntity(): InteriorEstimateEntity {
        val estimateNo = initial?.estimateNumber?.ifBlank { defaultEstimateNumber } ?: defaultEstimateNumber
        return PvcEstimateCodec.buildEntity(
            existing = initial,
            estimateNumber = estimateNo,
            partyName = partyName.ifBlank { "Customer" },
            partyPhone = mobileNumber,
            partyAddress = address,
            items = savedItems.toList()
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 700.dp)
                .testTag("pvc_measurement_popup"),
            shape = RoundedCornerShape(22.dp),
            color = SurfaceWhite,
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Minimalist Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PVC Measurement POP",
                            color = AppleDarkInk,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${PvcEstimateCodec.SHOP_TITLE} • Modasa",
                            color = AppleTextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pvc_popup_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = AppleDarkInk
                        )
                    }
                }
                HorizontalDivider(color = AppleBorderLight)

                if (currentScreen == 1) {
                    // SCREEN 1 — PARTY DETAILS ONLY (3 inputs + 1 primary button)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Party Details",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppleDarkInk,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        CenteredAppleTextField(
                            value = partyName,
                            onValueChange = { partyName = it; if (it.isNotBlank()) partyNameError = false },
                            label = "Party Name *",
                            placeholder = "Enter party name",
                            isError = partyNameError,
                            testTag = "pvc_party_name"
                        )
                        if (partyNameError) {
                            Text(
                                text = "Please enter Party Name",
                                color = UdharRed,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        CenteredAppleTextField(
                            value = mobileNumber,
                            onValueChange = { mobileNumber = it },
                            label = "Mobile Number",
                            placeholder = "10-digit mobile number",
                            keyboardType = KeyboardType.Phone,
                            testTag = "pvc_party_mobile"
                        )

                        CenteredAppleTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = "Address",
                            placeholder = "Site / customer address",
                            testTag = "pvc_party_address"
                        )

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                if (partyName.trim().isEmpty()) {
                                    partyNameError = true
                                } else {
                                    partyNameError = false
                                    currentScreen = 2
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppleDarkInk,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("pvc_screen1_next_add_item")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("+ Add Item", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    // SCREEN 2 — MEASUREMENT & BILLING
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Party Info Bar: Name | Mobile | Address
                        val partyBarText = listOfNotNull(
                            partyName.trim().ifBlank { "Customer" },
                            mobileNumber.trim().takeIf { it.isNotEmpty() },
                            address.trim().takeIf { it.isNotEmpty() }
                        ).joinToString(" | ")
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppleSurfaceMuted,
                            border = BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = partyBarText,
                                color = AppleDarkInk,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }

                        // Category Dropdown (15 options)
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = !categoryExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedCategory.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Category") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                shape = RoundedCornerShape(14.dp),
                                colors = appleFieldColors(),
                                textStyle = LocalTextStyle.current.copy(
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("pvc_category_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false },
                                containerColor = SurfaceWhite
                            ) {
                                PvcCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = cat.label,
                                                color = AppleDarkInk,
                                                fontWeight = if (cat == selectedCategory) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedCategory = cat
                                            categoryExpanded = false
                                            inputError = false
                                        },
                                        modifier = Modifier.testTag("pvc_cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Blank Note Field directly below Category dropdown
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Note") },
                            placeholder = { Text("Optional item note...") },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = appleFieldColors(),
                            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pvc_item_note")
                        )

                        if (isNagMode) {
                            // NAG MODE (Basket, Drovar)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CenteredAppleTextField(
                                    value = qtyText,
                                    onValueChange = { qtyText = it; inputError = false },
                                    label = "Qty (Nag)",
                                    placeholder = "1",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_nag_qty"
                                )
                                CenteredAppleTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it },
                                    label = "Price (₹ / Nag)",
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_nag_price"
                                )
                            }
                        } else {
                            // SQ.FT MODE: Framing / Box Segmented Toggle Switch
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AppleSurfacePill,
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(false to "Framing", true to "Box").forEach { (boxFlag, label) ->
                                        val active = isBoxMode == boxFlag
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (active) AppleDarkInk else Color.Transparent)
                                                .clickable {
                                                    isBoxMode = boxFlag
                                                    inputError = false
                                                }
                                                .testTag("pvc_mode_${label.lowercase()}")
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (active) Color.White else AppleDarkInk,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            // Height (In), Width (In)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CenteredAppleTextField(
                                    value = heightText,
                                    onValueChange = { heightText = it; inputError = false },
                                    label = "Height (In)",
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_height_in"
                                )
                                CenteredAppleTextField(
                                    value = widthText,
                                    onValueChange = { widthText = it; inputError = false },
                                    label = "Width (In)",
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_width_in"
                                )
                            }

                            // Depth (In) (disabled in Framing mode) & Aade Pattsan / Shelves (Box mode only)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CenteredAppleTextField(
                                    value = if (isBoxMode) depthText else "",
                                    onValueChange = { depthText = it; inputError = false },
                                    label = "Depth (In)",
                                    placeholder = if (isBoxMode) "0" else "Off",
                                    enabled = isBoxMode,
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_depth_in"
                                )
                                if (isBoxMode) {
                                    CenteredAppleTextField(
                                        value = shelvesText,
                                        onValueChange = { shelvesText = it },
                                        label = "Aade Pattsan",
                                        placeholder = "0",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.weight(1f),
                                        testTag = "pvc_shelves"
                                    )
                                }
                            }

                            // Qty & Rate (₹ / Sq.Ft)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CenteredAppleTextField(
                                    value = qtyText,
                                    onValueChange = { qtyText = it; inputError = false },
                                    label = "Qty",
                                    placeholder = "1",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_qty"
                                )
                                CenteredAppleTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it },
                                    label = "Rate (₹/SqFt)",
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "pvc_rate"
                                )
                            }
                        }

                        if (inputError) {
                            Text(
                                text = if (isNagMode) "Enter Qty > 0"
                                else if (isBoxMode) "Enter Height, Width, Depth & Qty > 0"
                                else "Enter Height, Width & Qty > 0",
                                color = UdharRed,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Live Dark Bar (#111827)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AppleDarkInk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pvc_live_dark_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (isNagMode) {
                                        Text(
                                            text = "$qty × ₹${fmtClean(rate)}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Nag Mode",
                                            color = Color.White.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else {
                                        Text(
                                            text = "Area: ${fmtClean(liveAreaSqFt)} SqFt",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val sheetLine = buildString {
                                            val dCount = liveDoorPack?.sheetCount ?: 0
                                            val dSize = liveDoorPack?.bestSheetLabel.orEmpty()
                                            append("D: $dCount${if (dSize.isNotEmpty()) " ($dSize)" else ""}")
                                            if (isBoxMode) {
                                                val bCount = liveBoxPack?.sheetCount ?: 0
                                                val bSize = liveBoxPack?.bestSheetLabel.orEmpty()
                                                append("  •  B: $bCount${if (bSize.isNotEmpty()) " ($bSize)" else ""}")
                                            }
                                        }
                                        Text(
                                            text = sheetLine,
                                            color = Color.White.copy(alpha = 0.75f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Text(
                                    text = formatRupees(liveAmount),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Action Buttons: <- Party and + Add Item
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { currentScreen = 1 },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AppleBorderLight),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pvc_back_party_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = AppleDarkInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Party", color = AppleDarkInk, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }

                            Button(
                                onClick = { tryAddCurrentItem() },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppleDarkInk,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pvc_add_item_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Item", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }

                        // Saved Items List (no red material summary, no separate Rate Estimate panel)
                        if (savedItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Saved Items (${savedItems.size})",
                                    color = AppleDarkInk,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total: ${formatRupees(grandTotal)}",
                                    color = AppleDarkInk,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                savedItems.forEachIndexed { idx, item ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = AppleSurfaceMuted,
                                        border = BorderStroke(1.dp, AppleBorderLight),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pvc_saved_item_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "${item.category.label} • ${item.modeLabel}",
                                                    color = AppleDarkInk,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (item.isNagMode) {
                                                        "${item.qty} Nag × ₹${fmtClean(item.rate)}"
                                                    } else {
                                                        "${item.formatDimensionsSummary()} • ${fmtClean(item.areaSqFt)} SqFt • ${item.formatSheetsSummary()}"
                                                    },
                                                    color = AppleTextMuted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.note.isNotBlank()) {
                                                    Text(
                                                        text = item.note,
                                                        color = AppleTextMuted,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Text(
                                                text = formatRupees(item.totalAmount),
                                                color = AppleDarkInk,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                            IconButton(
                                                onClick = { savedItems.removeAt(idx) },
                                                modifier = Modifier.testTag("pvc_delete_item_$idx")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Delete item",
                                                    tint = AppleTextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Export & Sharing Section (appears ONLY when at least 1 item is added)
                    if (savedItems.isNotEmpty()) {
                        HorizontalDivider(color = AppleBorderLight)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceWhite)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onPrintPdf(buildCurrentEntity(), savedItems.toList()) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, AppleDarkInk),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pvc_pdf_bill_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureAsPdf,
                                        contentDescription = null,
                                        tint = AppleDarkInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("PDF Bill", color = AppleDarkInk, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        val entity = buildCurrentEntity()
                                        val waText = PvcEstimateCodec.formatWhatsAppBillText(
                                            partyName = partyName.trim(),
                                            partyPhone = mobileNumber.trim(),
                                            partyAddress = address.trim(),
                                            items = savedItems.toList()
                                        )
                                        onShareWhatsApp(entity, savedItems.toList(), waText)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CreditGreen,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pvc_whatsapp_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("WhatsApp", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }

                            Button(
                                onClick = { onSave(buildCurrentEntity()) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppleDarkInk,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("pvc_save_estimate_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Save (${formatRupees(grandTotal)})",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredAppleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        isError = isError,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = {
            Text(
                text = placeholder,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = appleFieldColors(),
        textStyle = LocalTextStyle.current.copy(
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun appleFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AppleDarkInk,
    unfocusedTextColor = AppleDarkInk,
    disabledTextColor = AppleTextMuted,
    focusedContainerColor = SurfaceWhite,
    unfocusedContainerColor = AppleSurfaceMuted,
    disabledContainerColor = AppleSurfacePill,
    focusedBorderColor = AppleDarkInk,
    unfocusedBorderColor = AppleBorderLight,
    disabledBorderColor = AppleBorderLight,
    focusedLabelColor = AppleDarkInk,
    unfocusedLabelColor = AppleTextMuted,
    cursorColor = AppleDarkInk
)
