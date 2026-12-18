package com.example.util

import com.example.data.local.MeasurementEntity
import java.util.Locale

enum class WindowDoorTypeOption(val displayName: String) {
    SLIDING_WINDOW("Sliding Window"),
    THREE_TRACK_SLIDING("3-Track Sliding"),
    CASEMENT_WINDOW("Casement Window"),
    FIXED_WINDOW("Fixed Window"),
    VENTILATOR_LOUVER("Ventilator / Louver"),
    BATHROOM_DOORS("Bathroom Doors"),
    OTHER_WINDOW("Other Window");

    companion object {
        fun fromNameOrLabel(value: String?): WindowDoorTypeOption {
            val cleaned = value?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.displayName.equals(cleaned, ignoreCase = true)
            } ?: SLIDING_WINDOW
        }
    }
}

data class WindowBillItem(
    val typeOption: WindowDoorTypeOption,
    val windowLabel: String,
    val widthInch: Double,
    val heightInch: Double,
    val qty: Int,
    val ratePerSqFt: Double
) {
    val singleSqFt: Double get() = (widthInch.coerceAtLeast(0.0) / 12.0) * (heightInch.coerceAtLeast(0.0) / 12.0)
    val totalSqFt: Double get() = singleSqFt * qty.coerceAtLeast(1)
    val totalAmount: Double get() = totalSqFt * ratePerSqFt.coerceAtLeast(0.0)
}

data class ParsedWindowBill(
    val primaryType: WindowDoorTypeOption,
    val windowLabel: String,
    val customType: String,
    val address: String,
    val areaOrCity: String,
    val fittingCharge: Double,
    val labourCharge: Double,
    val transportCharge: Double,
    val otherCharge: Double,
    val items: List<WindowBillItem>
) {
    val itemsTotal: Double get() = items.sumOf { it.totalAmount }
}

object WindowBillMetadata {

    fun isWindowBill(measurement: MeasurementEntity): Boolean {
        return measurement.notes.trim().startsWith("W2|")
    }

    fun encodeNotes(
        customType: String,
        fitting: Double,
        labour: Double,
        transport: Double,
        other: Double,
        items: List<WindowBillItem>
    ): String {
        val safeCustom = sanitize(customType.trim())
        val encodedItems = items.joinToString(";") { item ->
            listOf(
                item.typeOption.name,
                sanitize(item.windowLabel),
                fmtRaw(item.widthInch),
                fmtRaw(item.heightInch),
                item.qty.coerceAtLeast(1).toString(),
                fmtRaw(item.ratePerSqFt)
            ).joinToString("~")
        }
        return "W2|C=$safeCustom|F=${fmtRaw(fitting)}|L=${fmtRaw(labour)}|T=${fmtRaw(transport)}|O=${fmtRaw(other)}|I=$encodedItems"
            .take(500)
    }

    fun buildMaterialSpec(items: List<WindowBillItem>): String {
        if (items.isEmpty()) return "Aluminium Windows"
        if (items.size == 1) {
            val item = items.first()
            return "${item.windowLabel} • ${formatItemSummary(item)}".take(200)
        }
        val names = items.map { it.windowLabel }.distinct().joinToString(", ")
        return "${items.size} Items • $names".take(200)
    }

    fun formatItemSummary(item: WindowBillItem): String {
        val wStr = fmtCompact(item.widthInch)
        val hStr = fmtCompact(item.heightInch)
        val sqStr = String.format(Locale.US, "%.2f", item.totalSqFt)
        return "${wStr}×${hStr} in × ${item.qty} (${sqStr} Sq.Ft)"
    }

    fun formatDimensionLine(measurement: MeasurementEntity, parsed: ParsedWindowBill): String {
        if (parsed.items.size > 1) {
            return parsed.items.joinToString(" + ") { "${it.windowLabel} (${formatItemSummary(it)})" }
        }
        val first = parsed.items.firstOrNull()
        if (first != null) {
            return formatItemSummary(first)
        }
        return "${String.format(Locale.US, "%.2f", measurement.totalAreaOrRft)} Sq.Ft"
    }

    fun parse(measurement: MeasurementEntity): ParsedWindowBill {
        val (address, areaOrCity) = MeasurementMetadata.splitSiteLocation(measurement.siteLocation)
        val raw = measurement.notes.trim()

        if (raw.startsWith("W2|")) {
            val fields = mutableMapOf<String, String>()
            raw.removePrefix("W2|").split("|").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) fields[part.substring(0, idx)] = part.substring(idx + 1)
            }
            val customType = fields["C"].orEmpty()
            val fit = fields["F"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val lab = fields["L"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val trn = fields["T"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val oth = fields["O"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

            val parsedItems = fields["I"]
                ?.takeIf { it.isNotBlank() }
                ?.split(";")
                ?.mapNotNull { token ->
                    val cols = token.split("~")
                    if (cols.size >= 6) {
                        val typeOpt = WindowDoorTypeOption.fromNameOrLabel(cols[0])
                        val label = cols[1].ifBlank { typeOpt.displayName }
                        val w = cols[2].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val h = cols[3].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val qty = cols[4].toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val rate = cols[5].toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        WindowBillItem(
                            typeOption = typeOpt,
                            windowLabel = label,
                            widthInch = w,
                            heightInch = h,
                            qty = qty,
                            ratePerSqFt = rate
                        )
                    } else null
                }
                .orEmpty()

            val first = parsedItems.firstOrNull()
            val primaryType = first?.typeOption ?: WindowDoorTypeOption.fromNameOrLabel(customType)
            val label = customType.ifBlank { first?.windowLabel ?: primaryType.displayName }
            return ParsedWindowBill(
                primaryType = primaryType,
                windowLabel = label,
                customType = customType,
                address = address,
                areaOrCity = areaOrCity,
                fittingCharge = fit,
                labourCharge = lab,
                transportCharge = trn,
                otherCharge = oth,
                items = parsedItems
            )
        }

        // Fallback if editing an older ALUMINIUM_GLASS_BALCONY entry
        val fallbackItem = if (measurement.lengthFt > 0.0 && measurement.heightFt > 0.0) {
            listOf(
                WindowBillItem(
                    typeOption = WindowDoorTypeOption.SLIDING_WINDOW,
                    windowLabel = measurement.materialSpec.ifBlank { WindowDoorTypeOption.SLIDING_WINDOW.displayName },
                    widthInch = measurement.lengthFt * 12.0,
                    heightInch = measurement.heightFt * 12.0,
                    qty = measurement.quantity.coerceAtLeast(1),
                    ratePerSqFt = measurement.rate
                )
            )
        } else emptyList()

        return ParsedWindowBill(
            primaryType = WindowDoorTypeOption.SLIDING_WINDOW,
            windowLabel = WindowDoorTypeOption.SLIDING_WINDOW.displayName,
            customType = "",
            address = address,
            areaOrCity = areaOrCity,
            fittingCharge = measurement.extraCharges,
            labourCharge = 0.0,
            transportCharge = 0.0,
            otherCharge = 0.0,
            items = fallbackItem
        )
    }

    private fun sanitize(text: String): String {
        return text.replace("|", " ").replace("~", " ").replace(";", " ")
    }

    private fun fmtRaw(value: Double): String {
        val safe = value.coerceAtLeast(0.0)
        return if (safe % 1.0 == 0.0) safe.toLong().toString() else String.format(Locale.US, "%.2f", safe)
    }

    private fun fmtCompact(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.1f", value)
    }
}
