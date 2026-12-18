package com.example.util

import com.example.data.local.MeasurementEntity
import java.util.Locale

enum class MeasurementCategoryOption(
    val displayName: String,
    val storageCategory: String
) {
    STEEL_RAILING("Steel Railing", "STEEL_RAILING"),
    BALCONY_RAILING("Balcony Railing", "STEEL_RAILING"),
    DOORS("Doors", "STEEL_RAILING"),
    GRILL_GARRILL("Grill / Garrill", "STEEL_RAILING"),
    STEEL_FURNITURE("Steel Furniture", "STEEL_RAILING"),
    WOODEN_BALCONY("Wooden Balcony", "STEEL_RAILING"),
    OTHER_WORK("Other Work", "STEEL_RAILING");

    companion object {
        fun fromNameOrLabel(value: String?, storageCategory: String): MeasurementCategoryOption {
            val cleaned = value?.trim().orEmpty()
            val matched = entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.displayName.equals(cleaned, ignoreCase = true)
            }
            if (matched != null) return matched
            return if (storageCategory == "ALUMINIUM_GLASS_BALCONY") BALCONY_RAILING else STEEL_RAILING
        }
    }
}

enum class MeasurementUnitMode(val unitLabel: String) {
    RUNNING_FT("Rft"),
    SQ_FT("Sq.Ft"),
    WEIGHT_KG("Kg"),
    QTY("Qty");

    companion object {
        fun fromLabel(label: String?): MeasurementUnitMode? = when (label?.trim()?.lowercase()) {
            "rft", "running ft" -> RUNNING_FT
            "sq.ft", "sqft", "sq ft" -> SQ_FT
            "kg", "weight kg" -> WEIGHT_KG
            "qty", "piece", "pcs" -> QTY
            else -> null
        }
    }
}

fun availableUnitsFor(category: MeasurementCategoryOption): List<MeasurementUnitMode> = when (category) {
    MeasurementCategoryOption.STEEL_RAILING -> listOf(MeasurementUnitMode.RUNNING_FT)
    MeasurementCategoryOption.DOORS -> listOf(MeasurementUnitMode.WEIGHT_KG)
    MeasurementCategoryOption.GRILL_GARRILL -> listOf(MeasurementUnitMode.SQ_FT)
    MeasurementCategoryOption.STEEL_FURNITURE -> listOf(MeasurementUnitMode.QTY)
    MeasurementCategoryOption.BALCONY_RAILING,
    MeasurementCategoryOption.WOODEN_BALCONY -> listOf(MeasurementUnitMode.RUNNING_FT, MeasurementUnitMode.SQ_FT)
    MeasurementCategoryOption.OTHER_WORK -> listOf(MeasurementUnitMode.SQ_FT)
}

data class MeasurementBillItem(
    val categoryOption: MeasurementCategoryOption,
    val categoryLabel: String,
    val unitMode: MeasurementUnitMode,
    val primaryInput: Double,
    val secondaryInput: Double,
    val measuredQty: Double,
    val rate: Double,
    val total: Double = measuredQty * rate
)

data class ParsedMeasurementDetails(
    val subCategory: MeasurementCategoryOption,
    val categoryLabel: String,
    val customCategory: String,
    val unitMode: MeasurementUnitMode,
    val address: String,
    val cityArea: String,
    val fittingCharge: Double,
    val labourCharge: Double,
    val transportCharge: Double,
    val otherCharge: Double,
    val items: List<MeasurementBillItem>,
    val plainNotes: String
) {
    val itemsTotal: Double get() = items.sumOf { it.total }
}

object MeasurementMetadata {

    fun combineSiteLocation(address: String, cityArea: String): String {
        val a = address.trim()
        val c = cityArea.trim()
        val joined = when {
            a.isNotEmpty() && c.isNotEmpty() -> "$a • $c"
            a.isNotEmpty() -> a
            else -> c
        }
        return joined.take(200)
    }

    fun splitSiteLocation(siteLocation: String): Pair<String, String> {
        val parts = siteLocation.split(" • ", limit = 2)
        return if (parts.size == 2) {
            parts[0].trim() to parts[1].trim()
        } else {
            "" to siteLocation.trim()
        }
    }

    fun isMultiItemBill(measurement: MeasurementEntity): Boolean {
        return measurement.notes.trim().startsWith("V2|")
    }

    fun encodeBillNotes(
        customCategory: String,
        fitting: Double,
        labour: Double,
        transport: Double,
        other: Double,
        items: List<MeasurementBillItem>
    ): String {
        val safeCustom = sanitizeToken(customCategory.trim())
        val itemsSerialized = items.joinToString(";") { item ->
            listOf(
                item.categoryOption.name,
                sanitizeToken(item.categoryLabel),
                item.unitMode.unitLabel,
                formatRaw(item.primaryInput),
                formatRaw(item.secondaryInput),
                formatRaw(item.measuredQty),
                formatRaw(item.rate),
                formatRaw(item.total)
            ).joinToString("~")
        }
        return "V2|C=$safeCustom|F=${formatRaw(fitting)}|L=${formatRaw(labour)}|T=${formatRaw(transport)}|O=${formatRaw(other)}|I=$itemsSerialized"
            .take(500)
    }

    fun encodeNotes(
        subCategory: MeasurementCategoryOption,
        unitMode: MeasurementUnitMode,
        fitting: Double,
        labour: Double,
        transport: Double,
        other: Double
    ): String {
        return "CAT=${subCategory.name};UNIT=${unitMode.unitLabel};" +
            "FIT=${formatRaw(fitting)};LAB=${formatRaw(labour)};TRN=${formatRaw(transport)};OTH=${formatRaw(other)}"
                .take(500)
    }

    fun buildBillMaterialSpec(items: List<MeasurementBillItem>): String {
        if (items.isEmpty()) return "Steel Measurement"
        if (items.size == 1) {
            val item = items.first()
            return buildSingleItemSpec(item)
        }
        val names = items.map { it.categoryLabel }.distinct().joinToString(", ")
        return "${items.size} Items • $names".take(200)
    }

    fun buildSingleItemSpec(item: MeasurementBillItem): String {
        val detail = formatItemQuantitySummary(item)
        return "${item.categoryLabel} • $detail".take(200)
    }

    fun formatItemQuantitySummary(item: MeasurementBillItem): String {
        return when {
            item.categoryOption == MeasurementCategoryOption.GRILL_GARRILL && item.primaryInput > 0.0 && item.secondaryInput > 0.0 -> {
                "${formatNum2(item.primaryInput)}×${formatNum2(item.secondaryInput)} in (${formatNum2(item.measuredQty)} Sq.Ft)"
            }
            item.unitMode == MeasurementUnitMode.RUNNING_FT -> {
                if (item.categoryOption == MeasurementCategoryOption.STEEL_RAILING && item.secondaryInput > 0.0) {
                    "${formatNum2(item.measuredQty)} Rft × H ${formatNum2(item.secondaryInput)} ft"
                } else {
                    "${formatNum2(item.measuredQty)} Rft"
                }
            }
            item.unitMode == MeasurementUnitMode.WEIGHT_KG -> "${formatNum2(item.measuredQty)} Kg"
            item.unitMode == MeasurementUnitMode.QTY -> "${formatNum0or2(item.measuredQty)} Qty"
            else -> "${formatNum2(item.measuredQty)} Sq.Ft"
        }
    }

    fun parse(measurement: MeasurementEntity): ParsedMeasurementDetails {
        val (address, cityArea) = splitSiteLocation(measurement.siteLocation)
        val raw = measurement.notes.trim()

        if (raw.startsWith("V2|")) {
            val fields = mutableMapOf<String, String>()
            raw.removePrefix("V2|").split("|").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) fields[part.substring(0, idx)] = part.substring(idx + 1)
            }
            val customCat = fields["C"].orEmpty()
            val fit = fields["F"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val lab = fields["L"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val trn = fields["T"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val oth = fields["O"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

            val parsedItems = fields["I"]
                ?.takeIf { it.isNotBlank() }
                ?.split(";")
                ?.mapNotNull { token ->
                    val cols = token.split("~")
                    if (cols.size >= 8) {
                        val catOpt = MeasurementCategoryOption.fromNameOrLabel(cols[0], measurement.category)
                        val label = cols[1].ifBlank { catOpt.displayName }
                        val unit = MeasurementUnitMode.fromLabel(cols[2]) ?: availableUnitsFor(catOpt).first()
                        val p = cols[3].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val sec = cols[4].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val mQty = cols[5].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val rate = cols[6].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val tot = cols[7].toDoubleOrNull()?.coerceAtLeast(0.0) ?: (mQty * rate)
                        MeasurementBillItem(
                            categoryOption = catOpt,
                            categoryLabel = label,
                            unitMode = unit,
                            primaryInput = p,
                            secondaryInput = sec,
                            measuredQty = mQty,
                            rate = rate,
                            total = tot
                        )
                    } else null
                }
                .orEmpty()

            val primaryItem = parsedItems.firstOrNull()
            val subCat = primaryItem?.categoryOption
                ?: MeasurementCategoryOption.fromNameOrLabel(customCat, measurement.category)
            val label = customCat.ifBlank { primaryItem?.categoryLabel ?: subCat.displayName }
            val unitMode = primaryItem?.unitMode ?: availableUnitsFor(subCat).first()
            return ParsedMeasurementDetails(
                subCategory = subCat,
                categoryLabel = label,
                customCategory = customCat,
                unitMode = unitMode,
                address = address,
                cityArea = cityArea,
                fittingCharge = fit,
                labourCharge = lab,
                transportCharge = trn,
                otherCharge = oth,
                items = parsedItems,
                plainNotes = ""
            )
        }

        if (raw.startsWith("CAT=")) {
            val map = raw.split(";")
                .mapNotNull { token ->
                    val idx = token.indexOf('=')
                    if (idx > 0) token.substring(0, idx) to token.substring(idx + 1) else null
                }
                .toMap()

            val subCategory = MeasurementCategoryOption.fromNameOrLabel(map["CAT"], measurement.category)
            val fallbackUnit = availableUnitsFor(subCategory).first()
            val unitMode = MeasurementUnitMode.fromLabel(map["UNIT"]) ?: fallbackUnit
            val fit = map["FIT"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val lab = map["LAB"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val trn = map["TRN"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val oth = map["OTH"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val singleItem = MeasurementBillItem(
                categoryOption = subCategory,
                categoryLabel = subCategory.displayName,
                unitMode = unitMode,
                primaryInput = measurement.lengthFt,
                secondaryInput = measurement.heightFt,
                measuredQty = measurement.totalAreaOrRft,
                rate = measurement.rate,
                total = measurement.totalAreaOrRft * measurement.rate
            )
            return ParsedMeasurementDetails(
                subCategory = subCategory,
                categoryLabel = subCategory.displayName,
                customCategory = "",
                unitMode = unitMode,
                address = address,
                cityArea = cityArea,
                fittingCharge = fit,
                labourCharge = lab,
                transportCharge = trn,
                otherCharge = oth,
                items = if (measurement.totalAreaOrRft > 0.0) listOf(singleItem) else emptyList(),
                plainNotes = ""
            )
        }

        val defaultCat = if (measurement.category == "ALUMINIUM_GLASS_BALCONY") {
            MeasurementCategoryOption.BALCONY_RAILING
        } else {
            MeasurementCategoryOption.STEEL_RAILING
        }
        val defaultUnit = if (measurement.category == "ALUMINIUM_GLASS_BALCONY") {
            MeasurementUnitMode.SQ_FT
        } else {
            MeasurementUnitMode.RUNNING_FT
        }
        val legacyItem = MeasurementBillItem(
            categoryOption = defaultCat,
            categoryLabel = measurement.materialSpec.ifBlank { defaultCat.displayName },
            unitMode = defaultUnit,
            primaryInput = measurement.lengthFt,
            secondaryInput = measurement.heightFt,
            measuredQty = measurement.totalAreaOrRft,
            rate = measurement.rate,
            total = measurement.totalAreaOrRft * measurement.rate
        )
        return ParsedMeasurementDetails(
            subCategory = defaultCat,
            categoryLabel = defaultCat.displayName,
            customCategory = "",
            unitMode = defaultUnit,
            address = address,
            cityArea = cityArea,
            fittingCharge = measurement.extraCharges,
            labourCharge = 0.0,
            transportCharge = 0.0,
            otherCharge = 0.0,
            items = if (measurement.totalAreaOrRft > 0.0) listOf(legacyItem) else emptyList(),
            plainNotes = raw
        )
    }

    fun formatDimensionLine(measurement: MeasurementEntity, parsed: ParsedMeasurementDetails): String {
        if (parsed.items.size > 1) {
            return parsed.items.joinToString(" + ") { "${it.categoryLabel} (${formatItemQuantitySummary(it)})" }
        }
        val item = parsed.items.firstOrNull()
        if (item != null) {
            return formatItemQuantitySummary(item)
        }
        return when (parsed.unitMode) {
            MeasurementUnitMode.RUNNING_FT -> {
                val hPart = if (measurement.heightFt > 0.0) " × Height ${formatNum2(measurement.heightFt)} ft" else ""
                "${formatNum2(measurement.totalAreaOrRft)} Rft$hPart"
            }
            MeasurementUnitMode.WEIGHT_KG -> "${formatNum2(measurement.totalAreaOrRft)} Kg"
            MeasurementUnitMode.QTY -> "${formatNum0or2(measurement.totalAreaOrRft)} Qty"
            MeasurementUnitMode.SQ_FT -> {
                if (measurement.lengthFt > 0.0 && measurement.heightFt > 0.0) {
                    "${formatNum2(measurement.lengthFt)} ft × ${formatNum2(measurement.heightFt)} ft = ${formatNum2(measurement.totalAreaOrRft)} Sq.Ft"
                } else {
                    "${formatNum2(measurement.totalAreaOrRft)} Sq.Ft"
                }
            }
        }
    }

    private fun sanitizeToken(text: String): String {
        return text.replace("|", " ").replace("~", " ").replace(";", " ")
    }

    private fun formatRaw(value: Double): String {
        val safe = value.coerceAtLeast(0.0)
        return if (safe % 1.0 == 0.0) safe.toLong().toString() else String.format(Locale.US, "%.2f", safe)
    }

    private fun formatNum2(value: Double): String {
        return if (value % 1.0 == 0.0) formatNumber(value) else String.format(Locale.US, "%.2f", value)
    }

    private fun formatNum0or2(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
    }
}
