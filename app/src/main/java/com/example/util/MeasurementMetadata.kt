package com.example.util

import com.example.data.local.MeasurementEntity

enum class MeasurementCategoryOption(
    val displayName: String,
    val storageCategory: String
) {
    STEEL_RAILING("Steel Railing", "STEEL_RAILING"),
    BALCONY_RAILING("Balcony Railing", "ALUMINIUM_GLASS_BALCONY"),
    DOORS("Doors", "STEEL_RAILING"),
    GRILL_GARRILL("Grill / Garrill", "STEEL_RAILING"),
    STEEL_FURNITURE("Steel Furniture", "STEEL_RAILING"),
    PVC_FURNITURE("PVC Furniture", "STEEL_RAILING"),
    ALUMINIUM_GLASS("Aluminium Glass", "ALUMINIUM_GLASS_BALCONY"),
    WOODEN_BALCONY("Wooden Balcony", "ALUMINIUM_GLASS_BALCONY"),
    HOME_INTERIOR("Home Interior", "STEEL_RAILING"),
    OTHER_WORK("Other Work", "STEEL_RAILING");

    companion object {
        fun fromNameOrFallback(name: String?, storageCategory: String): MeasurementCategoryOption {
            val matched = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (matched != null) return matched
            return if (storageCategory == "ALUMINIUM_GLASS_BALCONY") BALCONY_RAILING else STEEL_RAILING
        }
    }
}

enum class MeasurementUnitMode(val unitLabel: String) {
    RUNNING_FT("Rft"),
    SQ_FT("Sq.Ft"),
    WEIGHT_KG("Kg"),
    PIECE("Piece");

    companion object {
        fun fromLabel(label: String?): MeasurementUnitMode? = when (label?.trim()?.lowercase()) {
            "rft", "running ft" -> RUNNING_FT
            "sq.ft", "sqft", "sq ft" -> SQ_FT
            "kg", "weight kg" -> WEIGHT_KG
            "piece", "pcs" -> PIECE
            else -> null
        }
    }
}

fun availableUnitsFor(category: MeasurementCategoryOption): List<MeasurementUnitMode> = when (category) {
    MeasurementCategoryOption.STEEL_RAILING -> listOf(MeasurementUnitMode.RUNNING_FT)
    MeasurementCategoryOption.DOORS -> listOf(MeasurementUnitMode.WEIGHT_KG)
    MeasurementCategoryOption.GRILL_GARRILL -> listOf(MeasurementUnitMode.SQ_FT)
    MeasurementCategoryOption.BALCONY_RAILING,
    MeasurementCategoryOption.ALUMINIUM_GLASS,
    MeasurementCategoryOption.WOODEN_BALCONY -> listOf(MeasurementUnitMode.RUNNING_FT, MeasurementUnitMode.SQ_FT)
    MeasurementCategoryOption.STEEL_FURNITURE,
    MeasurementCategoryOption.PVC_FURNITURE -> listOf(
        MeasurementUnitMode.WEIGHT_KG,
        MeasurementUnitMode.PIECE,
        MeasurementUnitMode.SQ_FT
    )
    MeasurementCategoryOption.HOME_INTERIOR,
    MeasurementCategoryOption.OTHER_WORK -> listOf(
        MeasurementUnitMode.SQ_FT,
        MeasurementUnitMode.RUNNING_FT,
        MeasurementUnitMode.PIECE,
        MeasurementUnitMode.WEIGHT_KG
    )
}

data class ParsedMeasurementDetails(
    val subCategory: MeasurementCategoryOption,
    val unitMode: MeasurementUnitMode,
    val address: String,
    val cityArea: String,
    val fittingCharge: Double,
    val labourCharge: Double,
    val transportCharge: Double,
    val otherCharge: Double,
    val plainNotes: String
)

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

    fun buildMaterialSpec(
        subCategory: MeasurementCategoryOption,
        unitMode: MeasurementUnitMode,
        lengthOrPrimary: Double,
        heightFt: Double,
        totalAreaOrRft: Double
    ): String {
        val detail = when (unitMode) {
            MeasurementUnitMode.RUNNING_FT -> if (heightFt > 0.0) {
                "${formatNumber(totalAreaOrRft)} Rft × H ${formatNumber(heightFt)} ft"
            } else {
                "${formatNumber(totalAreaOrRft)} Rft"
            }
            MeasurementUnitMode.WEIGHT_KG -> "${formatNumber(totalAreaOrRft)} Kg"
            MeasurementUnitMode.PIECE -> "${formatNumber(totalAreaOrRft)} Piece"
            MeasurementUnitMode.SQ_FT -> if (lengthOrPrimary > 0.0 && heightFt > 0.0) {
                "${formatNumber(lengthOrPrimary)}×${formatNumber(heightFt)} ft (${formatNumber(totalAreaOrRft)} Sq.Ft)"
            } else {
                "${formatNumber(totalAreaOrRft)} Sq.Ft"
            }
        }
        return "${subCategory.displayName} • $detail".take(200)
    }

    fun parse(measurement: MeasurementEntity): ParsedMeasurementDetails {
        val (address, cityArea) = splitSiteLocation(measurement.siteLocation)
        val raw = measurement.notes.trim()
        if (raw.startsWith("CAT=")) {
            val map = raw.split(";")
                .mapNotNull { token ->
                    val idx = token.indexOf('=')
                    if (idx > 0) token.substring(0, idx) to token.substring(idx + 1) else null
                }
                .toMap()

            val subCategory = MeasurementCategoryOption.fromNameOrFallback(map["CAT"], measurement.category)
            val fallbackUnit = availableUnitsFor(subCategory).first()
            val unitMode = MeasurementUnitMode.fromLabel(map["UNIT"]) ?: fallbackUnit
            val fit = map["FIT"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val lab = map["LAB"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val trn = map["TRN"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val oth = map["OTH"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            return ParsedMeasurementDetails(
                subCategory = subCategory,
                unitMode = unitMode,
                address = address,
                cityArea = cityArea,
                fittingCharge = fit,
                labourCharge = lab,
                transportCharge = trn,
                otherCharge = oth,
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
        return ParsedMeasurementDetails(
            subCategory = defaultCat,
            unitMode = defaultUnit,
            address = address,
            cityArea = cityArea,
            fittingCharge = measurement.extraCharges,
            labourCharge = 0.0,
            transportCharge = 0.0,
            otherCharge = 0.0,
            plainNotes = raw
        )
    }

    fun formatDimensionLine(measurement: MeasurementEntity, parsed: ParsedMeasurementDetails): String {
        return when (parsed.unitMode) {
            MeasurementUnitMode.RUNNING_FT -> {
                val hPart = if (measurement.heightFt > 0.0) " × Height ${formatNumber(measurement.heightFt)} ft" else ""
                "${formatNumber(measurement.totalAreaOrRft)} Rft$hPart"
            }
            MeasurementUnitMode.WEIGHT_KG -> "${formatNumber(measurement.totalAreaOrRft)} Kg"
            MeasurementUnitMode.PIECE -> "${formatNumber(measurement.totalAreaOrRft)} Piece"
            MeasurementUnitMode.SQ_FT -> {
                if (measurement.lengthFt > 0.0 && measurement.heightFt > 0.0) {
                    "${formatNumber(measurement.lengthFt)} ft × ${formatNumber(measurement.heightFt)} ft = ${formatNumber(measurement.totalAreaOrRft)} Sq.Ft"
                } else {
                    "${formatNumber(measurement.totalAreaOrRft)} Sq.Ft"
                }
            }
        }
    }

    private fun formatRaw(value: Double): String {
        val safe = value.coerceAtLeast(0.0)
        return if (safe % 1.0 == 0.0) safe.toLong().toString() else java.lang.String.format(java.util.Locale.US, "%.2f", safe)
    }
}
