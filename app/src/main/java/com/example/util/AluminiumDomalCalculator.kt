package com.example.util

import android.net.Uri
import java.util.Locale
import kotlin.math.ceil

enum class AluminiumSeries(
    val displayName: String,
    val kgPerFt: Double
) {
    REGULAR("Regular", 0.22),
    DOMAL("Domal", 0.42)
}

enum class AluminiumWindowType(val displayName: String) {
    TWO_TRACK_SLIDING("2-Track Sliding"),
    THREE_TRACK_SLIDING("3-Track Sliding"),
    CASEMENT_WINDOW("Casement Window"),
    FIXED_WINDOW("Fixed Window"),
    BATHROOM_DOOR("Bathroom Door")
}

data class AluminiumWindowEntry(
    val id: String,
    val series: AluminiumSeries,
    val type: AluminiumWindowType,
    val qty: Int,
    val widthIn: Double,
    val heightIn: Double
) {
    val unitSqFt: Double
        get() = if (widthIn > 0.0 && heightIn > 0.0) (widthIn * heightIn) / 144.0 else 0.0
    val totalSqFt: Double
        get() = unitSqFt * qty.coerceAtLeast(1)
}

data class OptimalPipePlan(
    val series: AluminiumSeries,
    val partName: String, // "Outer Frame" or "Shutter Pipe"
    val pipeLengthFt: Int, // 12 or 16
    val pieceCount: Int,
    val totalCutFt: Double,
    val totalStockFt: Double,
    val wasteFt: Double,
    val totalWeightKg: Double,
    val wasteWeightKg: Double
) {
    val redSummary: String
        get() = "$pipeLengthFt Ft | $pieceCount pcs"
}

data class GlassCutSpec(
    val windowLabel: String,
    val widthIn: Double,
    val heightIn: Double,
    val pieceCount: Int,
    val totalSqFt: Double
)

data class SeriesCuttingSummary(
    val series: AluminiumSeries,
    val outerFramePlan: OptimalPipePlan?,
    val shutterPipePlan: OptimalPipePlan?,
    val totalWeightKg: Double,
    val totalWasteFt: Double,
    val totalWasteWeightKg: Double
)

data class AluminiumRatesInput(
    val pipeRatePerKg: Double = 0.0,
    val glassRatePerSqFt: Double = 0.0,
    val rollerRatePerPc: Double = 0.0,
    val lockRatePerPc: Double = 0.0,
    val rubberRatePerFt: Double = 0.0,
    val woolRatePerFt: Double = 0.0
)

data class AluminiumCostBreakdown(
    val pipeCost: Double,
    val wasteCost: Double,
    val glassCost: Double,
    val rollersCost: Double,
    val locksCost: Double,
    val rubberCost: Double,
    val woolCost: Double,
    val totalEstimate: Double
)

data class AluminiumCuttingSummary(
    val windows: List<AluminiumWindowEntry>,
    val seriesSummaries: List<SeriesCuttingSummary>,
    val glassCuts: List<GlassCutSpec>,
    val totalGlassSqFt: Double,
    val totalGlassPcs: Int,
    val totalRubberFt: Double,
    val totalWoolFt: Double,
    val totalRollers: Int,
    val totalLocks: Int,
    val grandPipeWeightKg: Double,
    val grandWasteFt: Double,
    val grandWasteWeightKg: Double,
    val totalWindowSqFt: Double = 0.0
)

object AluminiumDomalCalculator {

    private val STOCK_LENGTHS_FT = listOf(12, 16)

    /**
     * Evaluates both 12 Ft (144") and 16 Ft (192") using First-Fit Decreasing packing
     * and returns the length with lower wastage. Never uses the word "Bars".
     */
    fun optimizePipeLength(
        series: AluminiumSeries,
        partName: String,
        cutsInches: List<Double>
    ): OptimalPipePlan? {
        val validCuts = cutsInches.filter { it > 0.0 }.sortedDescending()
        if (validCuts.isEmpty()) return null

        val candidates = STOCK_LENGTHS_FT.mapNotNull { lenFt ->
            val capIn = lenFt * 12.0
            if (validCuts.any { it > capIn }) {
                null
            } else {
                val bins = mutableListOf<Double>() // remaining inches in each pipe piece
                for (cut in validCuts) {
                    val idx = bins.indexOfFirst { rem -> rem + 1e-6 >= cut }
                    if (idx >= 0) {
                        bins[idx] = (bins[idx] - cut).coerceAtLeast(0.0)
                    } else {
                        bins.add((capIn - cut).coerceAtLeast(0.0))
                    }
                }
                val pieceCount = bins.size
                val totalStockFt = pieceCount * lenFt.toDouble()
                val totalCutFt = validCuts.sum() / 12.0
                val wasteFt = (totalStockFt - totalCutFt).coerceAtLeast(0.0)
                val totalWeightKg = totalStockFt * series.kgPerFt
                val wasteWeightKg = wasteFt * series.kgPerFt
                OptimalPipePlan(
                    series = series,
                    partName = partName,
                    pipeLengthFt = lenFt,
                    pieceCount = pieceCount,
                    totalCutFt = totalCutFt,
                    totalStockFt = totalStockFt,
                    wasteFt = wasteFt,
                    totalWeightKg = totalWeightKg,
                    wasteWeightKg = wasteWeightKg
                )
            }
        }

        if (candidates.isNotEmpty()) {
            // Pick minimum wasteFt; break near-ties toward 12 Ft if difference < 0.05 ft
            return candidates.minWith(
                compareBy<OptimalPipePlan> { kotlin.math.round(it.wasteFt * 100.0) }
                    .thenBy { it.pieceCount }
                    .thenBy { it.pipeLengthFt }
            )
        }

        // Fallback if any single cut > 16 Ft (split across 16 Ft pipes)
        val fallbackStockFt = ceil((validCuts.sum() / 12.0) / 16.0).toInt().coerceAtLeast(1) * 16.0
        val pcs = (fallbackStockFt / 16.0).toInt().coerceAtLeast(1)
        val usedFt = validCuts.sum() / 12.0
        val wasteFt = (fallbackStockFt - usedFt).coerceAtLeast(0.0)
        return OptimalPipePlan(
            series = series,
            partName = partName,
            pipeLengthFt = 16,
            pieceCount = pcs,
            totalCutFt = usedFt,
            totalStockFt = fallbackStockFt,
            wasteFt = wasteFt,
            totalWeightKg = fallbackStockFt * series.kgPerFt,
            wasteWeightKg = wasteFt * series.kgPerFt
        )
    }

    fun calculate(windows: List<AluminiumWindowEntry>): AluminiumCuttingSummary {
        if (windows.isEmpty()) {
            return AluminiumCuttingSummary(
                windows = emptyList(),
                seriesSummaries = emptyList(),
                glassCuts = emptyList(),
                totalGlassSqFt = 0.0,
                totalGlassPcs = 0,
                totalRubberFt = 0.0,
                totalWoolFt = 0.0,
                totalRollers = 0,
                totalLocks = 0,
                grandPipeWeightKg = 0.0,
                grandWasteFt = 0.0,
                grandWasteWeightKg = 0.0
            )
        }

        val outerCutsBySeries = mutableMapOf<AluminiumSeries, MutableList<Double>>()
        val shutterCutsBySeries = mutableMapOf<AluminiumSeries, MutableList<Double>>()
        val glassList = mutableListOf<GlassCutSpec>()

        var rubberFt = 0.0
        var woolFt = 0.0
        var rollers = 0
        var locks = 0

        for (win in windows) {
            val q = win.qty.coerceAtLeast(1)
            val w = win.widthIn.coerceAtLeast(1.0)
            val h = win.heightIn.coerceAtLeast(1.0)

            val outerList = outerCutsBySeries.getOrPut(win.series) { mutableListOf() }
            val shutterList = shutterCutsBySeries.getOrPut(win.series) { mutableListOf() }

            repeat(q) {
                when (win.type) {
                    AluminiumWindowType.TWO_TRACK_SLIDING -> {
                        outerList.add(w); outerList.add(w)
                        outerList.add(h); outerList.add(h)

                        val shW = (w / 2.0).coerceAtLeast(1.0)
                        val shH = (h - 1.5).coerceAtLeast(1.0)
                        repeat(4) { shutterList.add(shW) }
                        repeat(4) { shutterList.add(shH) }

                        val gw = (w / 2.0 - 2.0).coerceAtLeast(1.0)
                        val gh = (h - 4.0).coerceAtLeast(1.0)
                        val pcs = 2
                        val sqFt = (gw * gh / 144.0) * pcs
                        glassList.add(GlassCutSpec("${win.series.displayName} ${win.type.displayName}", gw, gh, pcs, sqFt))
                        rubberFt += 2.0 * (gw + gh) / 12.0 * pcs
                        woolFt += (4.0 * h + 4.0 * w) / 12.0
                        rollers += 4
                        locks += 2
                    }

                    AluminiumWindowType.THREE_TRACK_SLIDING -> {
                        outerList.add(w); outerList.add(w)
                        outerList.add(h); outerList.add(h)

                        val shW = (w / 3.0).coerceAtLeast(1.0)
                        val shH = (h - 1.5).coerceAtLeast(1.0)
                        repeat(6) { shutterList.add(shW) }
                        repeat(6) { shutterList.add(shH) }

                        val gw = (w / 3.0 - 2.0).coerceAtLeast(1.0)
                        val gh = (h - 4.0).coerceAtLeast(1.0)
                        val pcs = 3
                        val sqFt = (gw * gh / 144.0) * pcs
                        glassList.add(GlassCutSpec("${win.series.displayName} ${win.type.displayName}", gw, gh, pcs, sqFt))
                        rubberFt += 2.0 * (gw + gh) / 12.0 * pcs
                        woolFt += (6.0 * h + 6.0 * w) / 12.0
                        rollers += 6
                        locks += 2
                    }

                    AluminiumWindowType.CASEMENT_WINDOW -> {
                        outerList.add(w); outerList.add(w)
                        outerList.add(h); outerList.add(h)

                        val shW = (w - 1.5).coerceAtLeast(1.0)
                        val shH = (h - 1.5).coerceAtLeast(1.0)
                        shutterList.add(shW); shutterList.add(shW)
                        shutterList.add(shH); shutterList.add(shH)

                        val gw = (w - 4.0).coerceAtLeast(1.0)
                        val gh = (h - 4.0).coerceAtLeast(1.0)
                        val sqFt = gw * gh / 144.0
                        glassList.add(GlassCutSpec("${win.series.displayName} ${win.type.displayName}", gw, gh, 1, sqFt))
                        rubberFt += 2.0 * (gw + gh) / 12.0
                        woolFt += 2.0 * (w + h) / 12.0
                        locks += 1
                    }

                    AluminiumWindowType.FIXED_WINDOW -> {
                        outerList.add(w); outerList.add(w)
                        outerList.add(h); outerList.add(h)

                        val gw = (w - 2.5).coerceAtLeast(1.0)
                        val gh = (h - 2.5).coerceAtLeast(1.0)
                        val sqFt = gw * gh / 144.0
                        glassList.add(GlassCutSpec("${win.series.displayName} ${win.type.displayName}", gw, gh, 1, sqFt))
                        rubberFt += 2.0 * (gw + gh) / 12.0
                    }

                    AluminiumWindowType.BATHROOM_DOOR -> {
                        // 3-sided outer frame (Top + 2 Vertical jambs) + shutter perimeter + mid rail
                        outerList.add(w)
                        outerList.add(h); outerList.add(h)

                        val shW = (w - 1.5).coerceAtLeast(1.0)
                        val shH = (h - 1.5).coerceAtLeast(1.0)
                        shutterList.add(shW); shutterList.add(shW); shutterList.add(shW)
                        shutterList.add(shH); shutterList.add(shH)

                        val gw = (w - 4.0).coerceAtLeast(1.0)
                        val gh = (h - 4.0).coerceAtLeast(1.0)
                        val sqFt = gw * gh / 144.0
                        glassList.add(GlassCutSpec("${win.series.displayName} ${win.type.displayName}", gw, gh, 1, sqFt))
                        rubberFt += 2.0 * (gw + gh) / 12.0
                        woolFt += (w + 2.0 * h) / 12.0
                        locks += 1
                    }
                }
            }
        }

        // Merge identical glass cut specs for a clean parchi
        val mergedGlass = glassList
            .groupBy {
                val gwKey = String.format(Locale.US, "%.1f", it.widthIn)
                val ghKey = String.format(Locale.US, "%.1f", it.heightIn)
                "${it.windowLabel}|$gwKey|$ghKey"
            }
            .values
            .map { group ->
                val first = group.first()
                GlassCutSpec(
                    windowLabel = first.windowLabel,
                    widthIn = first.widthIn,
                    heightIn = first.heightIn,
                    pieceCount = group.sumOf { it.pieceCount },
                    totalSqFt = group.sumOf { it.totalSqFt }
                )
            }

        val seriesSummaries = AluminiumSeries.entries.mapNotNull { series ->
            val oCuts = outerCutsBySeries[series].orEmpty()
            val sCuts = shutterCutsBySeries[series].orEmpty()
            if (oCuts.isEmpty() && sCuts.isEmpty()) {
                null
            } else {
                val outerPlan = optimizePipeLength(series, "Outer Frame", oCuts)
                val shutterPlan = optimizePipeLength(series, "Shutter Pipe", sCuts)
                val weight = (outerPlan?.totalWeightKg ?: 0.0) + (shutterPlan?.totalWeightKg ?: 0.0)
                val wasteFt = (outerPlan?.wasteFt ?: 0.0) + (shutterPlan?.wasteFt ?: 0.0)
                val wasteKg = (outerPlan?.wasteWeightKg ?: 0.0) + (shutterPlan?.wasteWeightKg ?: 0.0)
                SeriesCuttingSummary(
                    series = series,
                    outerFramePlan = outerPlan,
                    shutterPipePlan = shutterPlan,
                    totalWeightKg = weight,
                    totalWasteFt = wasteFt,
                    totalWasteWeightKg = wasteKg
                )
            }
        }

        return AluminiumCuttingSummary(
            windows = windows,
            seriesSummaries = seriesSummaries,
            glassCuts = mergedGlass,
            totalGlassSqFt = mergedGlass.sumOf { it.totalSqFt },
            totalGlassPcs = mergedGlass.sumOf { it.pieceCount },
            totalRubberFt = ceil(rubberFt),
            totalWoolFt = ceil(woolFt),
            totalRollers = rollers,
            totalLocks = locks,
            grandPipeWeightKg = seriesSummaries.sumOf { it.totalWeightKg },
            grandWasteFt = seriesSummaries.sumOf { it.totalWasteFt },
            grandWasteWeightKg = seriesSummaries.sumOf { it.totalWasteWeightKg },
            totalWindowSqFt = windows.sumOf { it.totalSqFt }
        )
    }

    fun calculateCosts(
        summary: AluminiumCuttingSummary,
        rates: AluminiumRatesInput
    ): AluminiumCostBreakdown {
        val pipeCost = summary.grandPipeWeightKg * rates.pipeRatePerKg
        val wasteCost = summary.grandWasteWeightKg * rates.pipeRatePerKg
        val glassCost = summary.totalGlassSqFt * rates.glassRatePerSqFt
        val rollersCost = summary.totalRollers * rates.rollerRatePerPc
        val locksCost = summary.totalLocks * rates.lockRatePerPc
        val rubberCost = summary.totalRubberFt * rates.rubberRatePerFt
        val woolCost = summary.totalWoolFt * rates.woolRatePerFt
        val total = pipeCost + glassCost + rollersCost + locksCost + rubberCost + woolCost
        return AluminiumCostBreakdown(
            pipeCost = pipeCost,
            wasteCost = wasteCost,
            glassCost = glassCost,
            rollersCost = rollersCost,
            locksCost = locksCost,
            rubberCost = rubberCost,
            woolCost = woolCost,
            totalEstimate = total
        )
    }

    fun formatDim(value: Double): String {
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }

    fun formatWhatsAppOrderText(
        summary: AluminiumCuttingSummary,
        costs: AluminiumCostBreakdown? = null,
        showCosts: Boolean = false
    ): String = buildString {
        appendLine("*ARAVALLI STEEL PVC FURNITURE*")
        appendLine("Shyam Arcade, 14, Meghraj Rd, Modasa, 383315")
        appendLine("*Aluminium & Domal Cutting List (Mal Ki Parchi)*")
        appendLine("--------------------------------")
        appendLine("*Windows (${summary.windows.sumOf { it.qty }} pcs | ${String.format(Locale.US, "%.2f", summary.totalWindowSqFt)} SqFt):*")
        summary.windows.forEachIndexed { idx, w ->
            appendLine("${idx + 1}. [${w.series.displayName}] ${w.type.displayName} - ${formatDim(w.widthIn)}\" x ${formatDim(w.heightIn)}\" (Qty ${w.qty} • ${String.format(Locale.US, "%.2f", w.totalSqFt)} SqFt)")
        }
        appendLine("--------------------------------")
        appendLine("*Pipe Requirement (Auto 12/16 Ft):*")
        summary.seriesSummaries.forEach { s ->
            appendLine("*${s.series.displayName} Series* (Wt: ${String.format(Locale.US, "%.2f", s.totalWeightKg)} Kg)")
            s.outerFramePlan?.let {
                appendLine("  • Outer Frame: ${it.redSummary} (${String.format(Locale.US, "%.1f", it.wasteFt)} Ft waste)")
            }
            s.shutterPipePlan?.let {
                appendLine("  • Shutter Pipe: ${it.redSummary} (${String.format(Locale.US, "%.1f", it.wasteFt)} Ft waste)")
            }
        }
        appendLine("Total Pipe Wt: ${String.format(Locale.US, "%.2f", summary.grandPipeWeightKg)} Kg")
        appendLine("Total Wastage: ${String.format(Locale.US, "%.1f", summary.grandWasteFt)} Ft (${String.format(Locale.US, "%.2f", summary.grandWasteWeightKg)} Kg)")
        appendLine("--------------------------------")
        appendLine("*Glass & Accessories:*")
        appendLine("• Total Glass: ${String.format(Locale.US, "%.2f", summary.totalGlassSqFt)} SqFt (${summary.totalGlassPcs} pcs)")
        summary.glassCuts.forEach { g ->
            appendLine("   - ${g.windowLabel}: ${formatDim(g.widthIn)}\" x ${formatDim(g.heightIn)}\" (${g.pieceCount} pcs)")
        }
        appendLine("• Rubber / Gasket: ${summary.totalRubberFt.toInt()} Ft")
        appendLine("• Wool Pile: ${summary.totalWoolFt.toInt()} Ft")
        appendLine("• Rollers: ${summary.totalRollers} pcs")
        appendLine("• Locks: ${summary.totalLocks} pcs")

        if (showCosts && costs != null && (costs.totalEstimate > 0.0 || costs.wasteCost > 0.0)) {
            appendLine("--------------------------------")
            appendLine("*Cost Estimate:*")
            if (costs.pipeCost > 0) appendLine("• Pipe Cost: ${formatRupees(costs.pipeCost)}")
            if (costs.wasteCost > 0) appendLine("• Waste Value: ${formatRupees(costs.wasteCost)}")
            if (costs.glassCost > 0) appendLine("• Glass Cost: ${formatRupees(costs.glassCost)}")
            if (costs.rollersCost > 0) appendLine("• Rollers: ${formatRupees(costs.rollersCost)}")
            if (costs.locksCost > 0) appendLine("• Locks: ${formatRupees(costs.locksCost)}")
            if (costs.rubberCost > 0) appendLine("• Rubber: ${formatRupees(costs.rubberCost)}")
            if (costs.woolCost > 0) appendLine("• Wool Pile: ${formatRupees(costs.woolCost)}")
            appendLine("*Total Estimate: ${formatRupees(costs.totalEstimate)}*")
        }
    }.trim()

    fun buildWhatsAppShareUri(message: String): Uri =
        Uri.parse("https://wa.me/?text=${Uri.encode(message)}")
}
