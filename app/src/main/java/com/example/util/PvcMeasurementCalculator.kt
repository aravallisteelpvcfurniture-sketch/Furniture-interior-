package com.example.util

import android.net.Uri
import com.example.data.local.EstimateLineItem
import com.example.data.local.InteriorEstimateEntity
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class PvcCategory(
    val label: String,
    val isNagMode: Boolean
) {
    MODULAR_KITCHEN("Modular kitchen", false),
    BASKET("Basket", true),
    DROVAR("Drovar", true),
    WOLDRBE("Woldrbe", false),
    FREMING("Freming", false),
    BOX("Box", false),
    BED("Bed", false),
    TEMPLE("Temple", false),
    PATTSAN("Pattsan", false),
    MALIYA_LOFT("Maliya loft", false),
    CROCRI("Crocri", false),
    TV_UNIT("Tv unit", false),
    WALL_PANEL("Wall panel", false),
    CHILLING("Chilling", false),
    WALL_LOVARS("Wall lovars", false);

    companion object {
        fun fromLabel(raw: String): PvcCategory {
            val trimmed = raw.trim()
            return entries.firstOrNull { it.label.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true) }
                ?: MODULAR_KITCHEN
        }
    }
}

data class StandardSheet(val widthIn: Double, val heightIn: Double) {
    val label: String get() = "${widthIn.toInt()}×${heightIn.toInt()}"
    val areaIn2: Double get() = widthIn * heightIn
}

data class SheetPackResult(
    val sheetCount: Int,
    val bestSheetLabel: String
)

data class PvcBillItem(
    val id: String = java.util.UUID.randomUUID().toString().take(8),
    val category: PvcCategory,
    val isBoxMode: Boolean,
    val heightIn: Double,
    val widthIn: Double,
    val depthIn: Double,
    val shelves: Int,
    val qty: Int,
    val rate: Double,
    val note: String = ""
) {
    val isNagMode: Boolean get() = category.isNagMode

    val areaSqFt: Double
        get() = if (isNagMode) 0.0 else ((heightIn * widthIn) / 144.0) * qty

    val doorPacking: SheetPackResult
        get() = if (isNagMode) SheetPackResult(0, "") else PvcSheetPacker.calculateDoorPacking(heightIn, widthIn, qty)

    val boxPacking: SheetPackResult
        get() = if (isNagMode || !isBoxMode) SheetPackResult(0, "") else PvcSheetPacker.calculateBoxPacking(heightIn, widthIn, depthIn, shelves, qty)

    val doorSheets: Int get() = doorPacking.sheetCount
    val boxSheets: Int get() = boxPacking.sheetCount

    val totalAmount: Double
        get() = if (isNagMode) qty.toDouble() * rate else areaSqFt * rate

    val modeLabel: String
        get() = when {
            isNagMode -> "Nag"
            isBoxMode -> "Box"
            else -> "Framing"
        }

    fun formatDimensionsSummary(): String = when {
        isNagMode -> "$qty Nag"
        isBoxMode -> "${fmtClean(heightIn)}×${fmtClean(widthIn)}×${fmtClean(depthIn)}\" • S:$shelves ×$qty"
        else -> "${fmtClean(heightIn)}×${fmtClean(widthIn)}\" ×$qty"
    }

    fun formatSheetsSummary(): String = when {
        isNagMode -> "$qty Nag × ${formatRupees(rate)}"
        isBoxMode -> "D: $doorSheets sht • B: $boxSheets sht"
        else -> "D: $doorSheets sht"
    }
}

object PvcSheetPacker {

    const val MAX_DOOR_WIDTH_IN = 25.0

    val STANDARD_SHEETS = listOf(
        StandardSheet(22.0, 78.0),
        StandardSheet(25.0, 78.0),
        StandardSheet(22.0, 96.0),
        StandardSheet(25.0, 96.0),
        StandardSheet(31.0, 78.0),
        StandardSheet(31.0, 96.0)
    )

    /**
     * Packs uniform pieces (pw x ph) checking normal and rotated orientation on each sheet:
     * normal = floor(sw / pw) * floor(sh / ph)
     * rotated = floor(sw / ph) * floor(sh / pw)
     */
    fun packUniformPieceCount(pieceW: Double, pieceH: Double, count: Int): SheetPackResult {
        if (pieceW <= 0.0 || pieceH <= 0.0 || count <= 0) {
            return SheetPackResult(0, "")
        }

        var bestCount = Int.MAX_VALUE
        var bestSheet: StandardSheet? = null

        for (sheet in STANDARD_SHEETS) {
            val fitNormal = floor(sheet.widthIn / pieceW).toInt() * floor(sheet.heightIn / pieceH).toInt()
            val fitRotated = floor(sheet.widthIn / pieceH).toInt() * floor(sheet.heightIn / pieceW).toInt()
            val perSheet = max(fitNormal, fitRotated)
            if (perSheet > 0) {
                val needed = ceil(count.toDouble() / perSheet).toInt().coerceAtLeast(1)
                if (needed < bestCount || (needed == bestCount && bestSheet != null && sheet.areaIn2 < bestSheet.areaIn2)) {
                    bestCount = needed
                    bestSheet = sheet
                }
            }
        }

        if (bestSheet != null) {
            return SheetPackResult(bestCount, bestSheet.label)
        }

        // Fallback when a single dimension exceeds the 96" sheet length: estimate by total piece area
        val totalPieceArea = pieceW * pieceH * count
        var fallbackBestCount = Int.MAX_VALUE
        var fallbackSheet = STANDARD_SHEETS.last()
        for (sheet in STANDARD_SHEETS) {
            val needed = ceil(totalPieceArea / sheet.areaIn2).toInt().coerceAtLeast(1)
            if (needed < fallbackBestCount) {
                fallbackBestCount = needed
                fallbackSheet = sheet
            }
        }
        return SheetPackResult(fallbackBestCount, fallbackSheet.label)
    }

    /**
     * Max door width is 25". Splits width > 25" evenly into multiple doors per unit,
     * then finds minimum standard sheets checking normal & rotated cuts.
     */
    fun calculateDoorPacking(heightIn: Double, widthIn: Double, qty: Int): SheetPackResult {
        if (heightIn <= 0.0 || widthIn <= 0.0 || qty <= 0) {
            return SheetPackResult(0, "")
        }
        val doorsPerUnit = ceil(widthIn / MAX_DOOR_WIDTH_IN).toInt().coerceAtLeast(1)
        val doorWidth = widthIn / doorsPerUnit
        val totalDoors = doorsPerUnit * qty
        return packUniformPieceCount(doorWidth, heightIn, totalDoors)
    }

    private data class Rect(val x: Double, val y: Double, val w: Double, val h: Double)
    private data class Piece(val w: Double, val h: Double)

    /**
     * Box mode: 2 side panels (H x D) + top, bottom, and shelves (W x D),
     * without back sheet or vertical partitions.
     * Packs pieces across all 6 standard sheets (checking normal & rotated cuts) to pick minimum sheets.
     */
    fun calculateBoxPacking(
        heightIn: Double,
        widthIn: Double,
        depthIn: Double,
        shelves: Int,
        qty: Int
    ): SheetPackResult {
        if (heightIn <= 0.0 || widthIn <= 0.0 || depthIn <= 0.0 || qty <= 0) {
            return SheetPackResult(0, "")
        }

        val rawPieces = mutableListOf<Piece>()
        val sideCount = 2 * qty
        val horizCount = (2 + shelves.coerceAtLeast(0)) * qty

        repeat(sideCount) { rawPieces.add(Piece(heightIn, depthIn)) }
        repeat(horizCount) { rawPieces.add(Piece(widthIn, depthIn)) }

        var bestSheetCount = Int.MAX_VALUE
        var bestSheet: StandardSheet? = null

        for (sheet in STANDARD_SHEETS) {
            val packedCount = packMixedPiecesOnSheet(rawPieces, sheet)
            if (packedCount != null) {
                if (packedCount < bestSheetCount ||
                    (packedCount == bestSheetCount && bestSheet != null && sheet.areaIn2 < bestSheet.areaIn2)
                ) {
                    bestSheetCount = packedCount
                    bestSheet = sheet
                }
            }
        }

        if (bestSheet != null) {
            return SheetPackResult(bestSheetCount, bestSheet.label)
        }

        // Fallback if any panel exceeds max standard sheet size (e.g. > 96")
        val sideResult = packUniformPieceCount(heightIn, depthIn, sideCount)
        val horizResult = packUniformPieceCount(widthIn, depthIn, horizCount)
        val totalArea = rawPieces.sumOf { it.w * it.h }
        val maxSheet = STANDARD_SHEETS.last()
        val areaCount = ceil(totalArea / maxSheet.areaIn2).toInt().coerceAtLeast(1)
        val sumCount = max(areaCount, min(sideResult.sheetCount + horizResult.sheetCount, areaCount + 1))
        return SheetPackResult(sumCount, maxSheet.label)
    }

    private fun packMixedPiecesOnSheet(pieces: List<Piece>, sheet: StandardSheet): Int? {
        // Ensure every piece can fit in at least normal or rotated orientation on the sheet
        for (p in pieces) {
            val fitsNormal = p.w <= sheet.widthIn + 1e-6 && p.h <= sheet.heightIn + 1e-6
            val fitsRotated = p.h <= sheet.widthIn + 1e-6 && p.w <= sheet.heightIn + 1e-6
            if (!fitsNormal && !fitsRotated) {
                return null
            }
        }

        // Sort largest area first for tight guillotine bin packing
        val sorted = pieces.sortedWith(compareByDescending<Piece> { it.w * it.h }.thenByDescending { max(it.w, it.h) })
        val bins = mutableListOf<MutableList<Rect>>()

        for (piece in sorted) {
            var placed = false
            // Try placing into existing sheets first
            for (freeRects in bins) {
                if (tryPlaceInFreeRects(piece, freeRects)) {
                    placed = true
                    break
                }
            }
            if (!placed) {
                val newBin = mutableListOf(Rect(0.0, 0.0, sheet.widthIn, sheet.heightIn))
                if (!tryPlaceInFreeRects(piece, newBin)) {
                    return null
                }
                bins.add(newBin)
            }
        }
        return bins.size
    }

    private fun tryPlaceInFreeRects(piece: Piece, freeRects: MutableList<Rect>): Boolean {
        var bestIdx = -1
        var bestW = piece.w
        var bestH = piece.h
        var bestWaste = Double.MAX_VALUE

        for (i in freeRects.indices) {
            val r = freeRects[i]
            // Normal orientation (pw x ph)
            if (piece.w <= r.w + 1e-6 && piece.h <= r.h + 1e-6) {
                val waste = (r.w * r.h) - (piece.w * piece.h)
                if (waste < bestWaste) {
                    bestWaste = waste
                    bestIdx = i
                    bestW = piece.w
                    bestH = piece.h
                }
            }
            // Rotated orientation (ph x pw)
            if (piece.h <= r.w + 1e-6 && piece.w <= r.h + 1e-6) {
                val waste = (r.w * r.h) - (piece.w * piece.h)
                if (waste < bestWaste) {
                    bestWaste = waste
                    bestIdx = i
                    bestW = piece.h
                    bestH = piece.w
                }
            }
        }

        if (bestIdx == -1) return false

        val rect = freeRects.removeAt(bestIdx)
        val remRightW = (rect.w - bestW).coerceAtLeast(0.0)
        val remBottomH = (rect.h - bestH).coerceAtLeast(0.0)

        // Choose guillotine split axis that yields the largest remaining free rectangle
        val splitHorizontalArea = max(remRightW * bestH, rect.w * remBottomH)
        val splitVerticalArea = max(remRightW * rect.h, bestW * remBottomH)

        if (splitHorizontalArea >= splitVerticalArea) {
            if (remRightW > 0.01) freeRects.add(Rect(rect.x + bestW, rect.y, remRightW, bestH))
            if (remBottomH > 0.01) freeRects.add(Rect(rect.x, rect.y + bestH, rect.w, remBottomH))
        } else {
            if (remRightW > 0.01) freeRects.add(Rect(rect.x + bestW, rect.y, remRightW, rect.h))
            if (remBottomH > 0.01) freeRects.add(Rect(rect.x, rect.y + bestH, bestW, remBottomH))
        }
        return true
    }
}

data class ParsedPvcEstimate(
    val isPvcPop: Boolean,
    val partyName: String,
    val partyPhone: String,
    val partyAddress: String,
    val items: List<PvcBillItem>
)

object PvcEstimateCodec {
    const val LAYOUT_MARKER = "PVC POP"
    const val SHOP_TITLE = "Aravalli Steel & PVC Furniture"
    const val SHOP_ADDRESS = "Shyam Arcade, 14, Meghraj Rd, Modasa"

    fun encodeLineItem(item: PvcBillItem): EstimateLineItem {
        val notePart = if (item.note.isNotBlank()) " | ${item.note.trim()}" else ""
        val rawName = when {
            item.isNagMode -> "${item.category.label} [Nag] x${item.qty}$notePart"
            item.isBoxMode -> "${item.category.label} [Box] ${fmtClean(item.heightIn)}x${fmtClean(item.widthIn)}x${fmtClean(item.depthIn)}\" S:${item.shelves} x${item.qty} D:${item.doorSheets} B:${item.boxSheets}$notePart"
            else -> "${item.category.label} [Framing] ${fmtClean(item.heightIn)}x${fmtClean(item.widthIn)}\" x${item.qty} D:${item.doorSheets}$notePart"
        }.take(120)

        val storedMeasure = if (item.isNagMode) item.qty.toDouble() else item.areaSqFt
        return EstimateLineItem(
            name = rawName,
            areaSqft = storedMeasure,
            rate = item.rate,
            total = storedMeasure * item.rate
        )
    }

    fun buildEntity(
        existing: InteriorEstimateEntity?,
        estimateNumber: String,
        partyName: String,
        partyPhone: String,
        partyAddress: String,
        items: List<PvcBillItem>
    ): InteriorEstimateEntity {
        val lineItems = items.map { encodeLineItem(it) }
        val subtotal = lineItems.sumOf { it.total }
        val cleanAddr = partyAddress.trim()
        val totalSqFt = items.filter { !it.isNagMode }.sumOf { it.areaSqFt }
        val totalNag = items.filter { it.isNagMode }.sumOf { it.qty }
        val summaryNote = buildString {
            append(cleanAddr.take(360))
            if (totalSqFt > 0.0 || totalNag > 0) {
                if (isNotEmpty()) append(" • ")
                if (totalSqFt > 0.0) append("${fmtClean(totalSqFt)} Sq.Ft")
                if (totalSqFt > 0.0 && totalNag > 0) append(", ")
                if (totalNag > 0) append("$totalNag Nag")
            }
        }.take(500)

        return (existing ?: InteriorEstimateEntity()).copy(
            estimateNumber = estimateNumber.take(40).ifBlank { "EST-501" },
            customerName = partyName.trim().take(120).ifBlank { "Customer" },
            customerPhone = partyPhone.trim().take(30),
            projectType = "MODULAR_KITCHEN",
            layoutType = LAYOUT_MARKER,
            materialGrade = cleanAddr.ifBlank { "PVC Measurement POP" }.take(100),
            items = lineItems,
            subtotal = subtotal,
            discount = 0.0,
            gstPercent = 0.0,
            totalAmount = subtotal,
            notes = summaryNote
        )
    }

    private val boxRegex = Regex("""^(.+?)\s+\[Box\]\s+([\d.]+)x([\d.]+)x([\d.]+)"\s+S:(\d+)\s+x(\d+)(?:\s+D:\d+\s+B:\d+)?(?:\s+\|\s*(.*))?$""")
    private val framingRegex = Regex("""^(.+?)\s+\[Framing\]\s+([\d.]+)x([\d.]+)"\s+x(\d+)(?:\s+D:\d+)?(?:\s+\|\s*(.*))?$""")
    private val nagRegex = Regex("""^(.+?)\s+\[Nag\]\s+x(\d+)(?:\s+\|\s*(.*))?$""")

    fun parseEstimate(estimate: InteriorEstimateEntity): ParsedPvcEstimate {
        val addrFromNotes = estimate.notes.substringBefore(" • ").trim()
        val address = if (estimate.materialGrade != "PVC Measurement POP" && estimate.materialGrade.isNotBlank()) {
            if (addrFromNotes.length > estimate.materialGrade.length) addrFromNotes else estimate.materialGrade
        } else {
            addrFromNotes
        }

        val items = estimate.items.mapNotNull { line ->
            val name = line.name.trim()
            boxRegex.matchEntire(name)?.let { m ->
                return@mapNotNull PvcBillItem(
                    category = PvcCategory.fromLabel(m.groupValues[1]),
                    isBoxMode = true,
                    heightIn = m.groupValues[2].toDoubleOrNull() ?: 0.0,
                    widthIn = m.groupValues[3].toDoubleOrNull() ?: 0.0,
                    depthIn = m.groupValues[4].toDoubleOrNull() ?: 0.0,
                    shelves = m.groupValues[5].toIntOrNull() ?: 0,
                    qty = m.groupValues[6].toIntOrNull() ?: 1,
                    rate = line.rate,
                    note = m.groupValues[7].trim()
                )
            }
            framingRegex.matchEntire(name)?.let { m ->
                return@mapNotNull PvcBillItem(
                    category = PvcCategory.fromLabel(m.groupValues[1]),
                    isBoxMode = false,
                    heightIn = m.groupValues[2].toDoubleOrNull() ?: 0.0,
                    widthIn = m.groupValues[3].toDoubleOrNull() ?: 0.0,
                    depthIn = 0.0,
                    shelves = 0,
                    qty = m.groupValues[4].toIntOrNull() ?: 1,
                    rate = line.rate,
                    note = m.groupValues[5].trim()
                )
            }
            nagRegex.matchEntire(name)?.let { m ->
                val cat = PvcCategory.fromLabel(m.groupValues[1])
                return@mapNotNull PvcBillItem(
                    category = if (cat.isNagMode) cat else PvcCategory.BASKET,
                    isBoxMode = false,
                    heightIn = 0.0,
                    widthIn = 0.0,
                    depthIn = 0.0,
                    shelves = 0,
                    qty = m.groupValues[2].toIntOrNull() ?: 1,
                    rate = line.rate,
                    note = m.groupValues[3].trim()
                )
            }
            null
        }

        val isPvcPop = estimate.layoutType == LAYOUT_MARKER || items.isNotEmpty()
        return ParsedPvcEstimate(
            isPvcPop = isPvcPop,
            partyName = estimate.customerName,
            partyPhone = estimate.customerPhone,
            partyAddress = address,
            items = items
        )
    }

    fun formatWhatsAppBillText(
        partyName: String,
        partyPhone: String,
        partyAddress: String,
        items: List<PvcBillItem>,
        dateMillis: Long = System.currentTimeMillis()
    ): String = buildString {
        appendLine("*$SHOP_TITLE*")
        appendLine(SHOP_ADDRESS)
        appendLine("Date: ${formatDate(dateMillis)}")
        appendLine("--------------------------------")
        appendLine("*Party:* ${partyName.ifBlank { "Customer" }}")
        if (partyPhone.isNotBlank()) appendLine("*Mobile:* $partyPhone")
        if (partyAddress.isNotBlank()) appendLine("*Address:* $partyAddress")
        appendLine("--------------------------------")

        items.forEachIndexed { idx, item ->
            append("${idx + 1}. *${item.category.label}* (${item.modeLabel})")
            if (item.note.isNotBlank()) append(" — ${item.note}")
            appendLine()
            if (item.isNagMode) {
                appendLine("   Qty: ${item.qty} Nag × ₹${fmtClean(item.rate)} = ${formatRupees(item.totalAmount)}")
            } else {
                appendLine("   Size: ${item.formatDimensionsSummary()} | Area: ${fmtClean(item.areaSqFt)} Sq.Ft")
                appendLine("   Sheets: ${item.formatSheetsSummary()} | Rate: ₹${fmtClean(item.rate)} = ${formatRupees(item.totalAmount)}")
            }
        }

        val totalSqFt = items.filter { !it.isNagMode }.sumOf { it.areaSqFt }
        val totalNag = items.filter { it.isNagMode }.sumOf { it.qty }
        val totalDoorSheets = items.sumOf { it.doorSheets }
        val totalBoxSheets = items.sumOf { it.boxSheets }
        val grandTotal = items.sumOf { it.totalAmount }

        appendLine("--------------------------------")
        if (totalSqFt > 0.0) appendLine("Total Area: ${fmtClean(totalSqFt)} Sq.Ft")
        if (totalNag > 0) appendLine("Total Nag: $totalNag Nag")
        if (totalDoorSheets > 0 || totalBoxSheets > 0) {
            appendLine("Sheets: Door $totalDoorSheets | Box $totalBoxSheets")
        }
        appendLine("*Grand Total: ${formatRupees(grandTotal)}*")
    }.trim()

    fun buildWhatsAppUrl(phoneRaw: String, message: String): String {
        val digits = phoneRaw.filter { it.isDigit() }
        val waPhone = when {
            digits.length == 10 -> "91$digits"
            digits.length > 10 && digits.startsWith("91") -> digits.take(12)
            digits.length > 10 -> "91${digits.takeLast(10)}"
            else -> ""
        }
        val encodedMsg = Uri.encode(message)
        return if (waPhone.isNotEmpty()) {
            "https://wa.me/$waPhone?text=$encodedMsg"
        } else {
            "https://wa.me/?text=$encodedMsg"
        }
    }
}

internal fun fmtClean(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        val formatted = String.format(Locale.US, "%.2f", value)
        formatted.trimEnd('0').trimEnd('.')
    }
}
