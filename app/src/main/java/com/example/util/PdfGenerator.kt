package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.InteriorEstimateEntity
import com.example.data.local.MeasurementEntity
import com.example.data.local.SaleEntity
import com.example.data.local.ShopSettingsEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object PdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    fun writeSaleInvoicePdf(
        outputStream: OutputStream,
        sale: SaleEntity,
        shop: ShopSettingsEntity?
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(15, 41, 66); isAntiAlias = true }
        val copperPaint = Paint().apply { color = Color.rgb(200, 117, 45); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(245, 243, 238); isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.rgb(210, 205, 196); strokeWidth = 1f }

        val whiteTitle = Paint().apply {
            color = Color.WHITE; textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
        }
        val whiteSub = Paint().apply { color = Color.rgb(215, 228, 242); textSize = 10.5f; isAntiAlias = true }
        val boldDark = Paint().apply {
            color = Color.rgb(19, 29, 39); textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
        }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 10.5f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(100, 112, 125); textSize = 9.5f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }

        // Top Brand Header
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 112f, navyPaint)
        canvas.drawRect(0f, 112f, PAGE_WIDTH.toFloat(), 118f, copperPaint)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", 36f, 44f, whiteTitle)
        canvas.drawText(shop?.shopLocation?.ifBlank { "Modasa, Gujarat" } ?: "Modasa, Gujarat", 36f, 65f, whiteSub)
        val phoneLine = buildString {
            if (!shop?.shopPhone.isNullOrBlank()) append("Mo: ${shop?.shopPhone}   ")
            if (!shop?.gstNumber.isNullOrBlank()) append("GSTIN: ${shop?.gstNumber}")
        }.ifBlank { "PVC Modular Kitchen • Wardrobe • SS 304 Railing • Aluminium Glass Balcony" }
        canvas.drawText(phoneLine, 36f, 84f, whiteSub)
        canvas.drawText("TAX / SALES INVOICE", 36f, 102f, Paint(whiteSub).apply { color = Color.rgb(240, 186, 128); typeface = Typeface.DEFAULT_BOLD })

        // Meta box
        canvas.drawRect(36f, 134f, PAGE_WIDTH - 36f, 204f, lightBgPaint)
        canvas.drawText("Bill To:", 48f, 152f, mutedText)
        canvas.drawText(sale.customerName.ifBlank { "Walk-in Customer" }, 48f, 169f, boldDark)
        if (sale.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${sale.customerPhone}", 48f, 185f, bodyDark)
        }
        canvas.drawText("Invoice No: ${sale.invoiceNumber}", PAGE_WIDTH - 48f, 154f, rightBold)
        canvas.drawText("Date: ${formatDate(sale.saleDateMillis)}", PAGE_WIDTH - 48f, 171f, rightBody)
        canvas.drawText("Payment Mode: ${sale.paymentMode}", PAGE_WIDTH - 48f, 188f, rightBody)

        // Table Header
        var y = 228f
        canvas.drawRect(36f, y - 16f, PAGE_WIDTH - 36f, y + 8f, navyPaint)
        val headerWhite = Paint().apply { color = Color.WHITE; textSize = 10f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val headerRight = Paint(headerWhite).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("#", 44f, y, headerWhite)
        canvas.drawText("Item / Work Description", 68f, y, headerWhite)
        canvas.drawText("Qty", 365f, y, headerRight)
        canvas.drawText("Rate", 455f, y, headerRight)
        canvas.drawText("Amount", PAGE_WIDTH - 44f, y, headerRight)

        y += 24f
        sale.items.forEachIndexed { idx, item ->
            if (y > 670f) return@forEachIndexed
            canvas.drawText("${idx + 1}", 44f, y, bodyDark)
            canvas.drawText(item.name.take(40), 68f, y, bodyDark)
            canvas.drawText("${formatNumber(item.qty)} ${item.unit}", 365f, y, rightBody)
            canvas.drawText(formatRupees(item.rate), 455f, y, rightBody)
            canvas.drawText(formatRupees(item.total), PAGE_WIDTH - 44f, y, rightBold)
            y += 8f
            canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
            y += 18f
        }

        // Totals Block
        y = maxOf(y + 16f, 480f)
        val boxLeft = 330f
        canvas.drawRect(boxLeft, y, PAGE_WIDTH - 36f, y + 148f, lightBgPaint)
        var ty = y + 20f
        fun drawSummaryRow(label: String, value: String, bold: Boolean = false, colorOverride: Int? = null) {
            val lPaint = if (bold) Paint(boldDark) else Paint(bodyDark)
            val rPaint = if (bold) Paint(rightBold) else Paint(rightBody)
            if (colorOverride != null) {
                lPaint.color = colorOverride; rPaint.color = colorOverride
            }
            canvas.drawText(label, boxLeft + 14f, ty, lPaint)
            canvas.drawText(value, PAGE_WIDTH - 46f, ty, rPaint)
            ty += 20f
        }
        drawSummaryRow("Subtotal", formatRupees(sale.subtotal))
        if (sale.discount > 0) drawSummaryRow("Discount", "- ${formatRupees(sale.discount)}")
        if (sale.gstPercent > 0) drawSummaryRow("GST (${formatNumber(sale.gstPercent)}%)", formatRupees(sale.gstAmount))
        canvas.drawLine(boxLeft + 10f, ty - 12f, PAGE_WIDTH - 46f, ty - 12f, linePaint)
        drawSummaryRow("Grand Total", formatRupees(sale.totalAmount), bold = true)
        drawSummaryRow("Paid Amount", formatRupees(sale.paidAmount), bold = true, colorOverride = Color.rgb(21, 128, 61))
        drawSummaryRow("Balance Due", formatRupees(sale.dueAmount), bold = true, colorOverride = if (sale.dueAmount > 0) Color.rgb(198, 40, 40) else Color.rgb(21, 128, 61))

        if (sale.notes.isNotBlank()) {
            canvas.drawText("Notes:", 36f, y + 20f, boldDark)
            canvas.drawText(sale.notes.take(60), 36f, y + 38f, bodyDark)
        }

        // Footer
        canvas.drawLine(36f, 770f, PAGE_WIDTH - 36f, 770f, linePaint)
        canvas.drawText("Thank you for choosing Aravalli Steel PVC Furniture, Modasa!", 36f, 792f, mutedText)
        canvas.drawText("Authorized Signatory", PAGE_WIDTH - 36f, 792f, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeEstimatePdf(
        outputStream: OutputStream,
        estimate: InteriorEstimateEntity,
        shop: ShopSettingsEntity?
    ) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(15, 41, 66); isAntiAlias = true }
        val copperPaint = Paint().apply { color = Color.rgb(200, 117, 45); isAntiAlias = true }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 10.5f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 11f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 10.5f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply { color = Color.rgb(210, 205, 196); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 106f, navyPaint)
        canvas.drawRect(0f, 106f, PAGE_WIDTH.toFloat(), 112f, copperPaint)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", 36f, 42f, whiteTitle)
        canvas.drawText("${shop?.shopLocation ?: "Modasa, Gujarat"}  •  INTERIOR & MODULAR KITCHEN QUOTATION", 36f, 66f, whiteSub)
        canvas.drawText("Estimate #: ${estimate.estimateNumber}   Date: ${formatDate(estimate.dateMillis)}", 36f, 88f, whiteSub)

        var y = 140f
        canvas.drawText("Customer: ${estimate.customerName} (${estimate.customerPhone})", 36f, y, boldDark); y += 18f
        canvas.drawText("Project: ${estimate.projectType.replace("_", " ")}  |  Layout: ${estimate.layoutType}  |  Material: ${estimate.materialGrade}", 36f, y, bodyDark); y += 26f

        canvas.drawRect(36f, y - 16f, PAGE_WIDTH - 36f, y + 8f, navyPaint)
        val hdr = Paint().apply { color = Color.WHITE; textSize = 10f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val hdrR = Paint(hdr).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Work Module / Item", 46f, y, hdr)
        canvas.drawText("Area (Sq.Ft)", 365f, y, hdrR)
        canvas.drawText("Rate", 455f, y, hdrR)
        canvas.drawText("Total", PAGE_WIDTH - 44f, y, hdrR)

        y += 24f
        estimate.items.forEach { item ->
            if (y > 680f) return@forEach
            canvas.drawText(item.name.take(42), 46f, y, bodyDark)
            canvas.drawText(formatNumber(item.areaSqft), 365f, y, rightBody)
            canvas.drawText(formatRupees(item.rate), 455f, y, rightBody)
            canvas.drawText(formatRupees(item.total), PAGE_WIDTH - 44f, y, rightBold)
            y += 8f
            canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
            y += 18f
        }

        y += 18f
        canvas.drawText("Subtotal: ${formatRupees(estimate.subtotal)}", PAGE_WIDTH - 44f, y, rightBody); y += 18f
        if (estimate.discount > 0) {
            canvas.drawText("Discount: - ${formatRupees(estimate.discount)}", PAGE_WIDTH - 44f, y, rightBody); y += 18f
        }
        if (estimate.gstPercent > 0) {
            canvas.drawText("GST (${formatNumber(estimate.gstPercent)}%)", PAGE_WIDTH - 44f, y, rightBody); y += 18f
        }
        canvas.drawText("Estimated Grand Total: ${formatRupees(estimate.totalAmount)}", PAGE_WIDTH - 44f, y + 6f, Paint(rightBold).apply { textSize = 13f })

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeMeasurementPdf(
        outputStream: OutputStream,
        measurement: MeasurementEntity,
        shop: ShopSettingsEntity?
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(10, 38, 71); isAntiAlias = true }
        val lightHeaderPaint = Paint().apply { color = Color.rgb(245, 243, 238); isAntiAlias = true }
        val dividerPaint = Paint().apply { color = Color.rgb(210, 205, 196); strokeWidth = 1f }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 10f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val totalNavy = Paint().apply { color = Color.rgb(10, 38, 71); textSize = 13f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val totalNavyRight = Paint().apply { color = Color.rgb(10, 38, 71); textSize = 13f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 10.5f; isAntiAlias = true }
        val bodyRight = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 10.5f; textAlign = Paint.Align.RIGHT; isAntiAlias = true }

        val isWinBill = WindowBillMetadata.isWindowBill(measurement) || measurement.category == "ALUMINIUM_GLASS_BALCONY"
        val shopName = shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase()
            ?: "ARAVALLI STEEL PVC FURNITURE"

        val headerSubtitle = if (isWinBill) {
            "Shyam Arcade, 14, Meghraj Road, Modasa, Gujarat 383315 • 9574514191"
        } else {
            val shopLoc = shop?.shopLocation?.trim().orEmpty()
            if (shopLoc.isNotEmpty()) "$shopLoc  •  STEEL MEASUREMENT BILL" else "STEEL MEASUREMENT BILL"
        }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, navyPaint)
        canvas.drawText(shopName, 36f, 40f, whiteTitle)
        canvas.drawText(headerSubtitle, 36f, 66f, whiteSub)

        var y = 128f
        if (isWinBill) {
            canvas.drawText("ALUMINIUM WINDOWS & DOORS BILL", 36f, y, boldDark)
            y += 20f
        }
        canvas.drawText("Date: ${formatDate(measurement.dateMillis)}", 36f, y, bodyDark)
        y += 20f
        canvas.drawText(
            "Party Name: ${measurement.customerName}${if (measurement.customerPhone.isNotBlank()) "  •  Mob: ${measurement.customerPhone}" else ""}",
            36f,
            y,
            boldDark
        )
        y += 20f
        if (measurement.siteLocation.isNotBlank()) {
            canvas.drawText("Address / Area: ${measurement.siteLocation}", 36f, y, bodyDark)
            y += 20f
        }
        y += 8f

        // Table Header
        canvas.drawRect(36f, y - 14f, PAGE_WIDTH - 36f, y + 8f, lightHeaderPaint)
        canvas.drawText(if (isWinBill) "#  Window / Door" else "#  Item / Category", 42f, y, boldDark)
        canvas.drawText("Measurement", 225f, y, boldDark)
        canvas.drawText("Rate", 388f, y, boldDark)
        canvas.drawText("Amount", PAGE_WIDTH - 42f, y, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })
        y += 22f

        val itemsTotal: Double
        val fittingAmt: Double
        val labourAmt: Double
        val transportAmt: Double
        val otherAmt: Double

        if (isWinBill) {
            val winParsed = WindowBillMetadata.parse(measurement)
            fittingAmt = winParsed.fittingCharge
            labourAmt = winParsed.labourCharge
            transportAmt = winParsed.transportCharge
            otherAmt = winParsed.otherCharge

            val winItems = winParsed.items.ifEmpty {
                listOf(
                    WindowBillItem(
                        typeOption = winParsed.primaryType,
                        windowLabel = winParsed.windowLabel,
                        widthInch = measurement.lengthFt * 12.0,
                        heightInch = measurement.heightFt * 12.0,
                        qty = measurement.quantity.coerceAtLeast(1),
                        ratePerSqFt = measurement.rate
                    )
                )
            }

            winItems.forEachIndexed { idx, item ->
                if (y > PAGE_HEIGHT - 120f) {
                    doc.finishPage(page)
                    pageNum += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                val labelText = "${idx + 1}. ${item.windowLabel}".take(28)
                val qtyText = WindowBillMetadata.formatItemSummary(item).take(27)
                val rateText = "${formatRupees(item.ratePerSqFt)}/Sq.Ft"
                val amtText = formatRupees(item.totalAmount)

                canvas.drawText(labelText, 42f, y, bodyDark)
                canvas.drawText(qtyText, 225f, y, bodyDark)
                canvas.drawText(rateText, 388f, y, bodyDark)
                canvas.drawText(amtText, PAGE_WIDTH - 42f, y, bodyRight)
                y += 22f
            }
            itemsTotal = winItems.sumOf { it.totalAmount }
        } else {
            val parsed = MeasurementMetadata.parse(measurement)
            fittingAmt = parsed.fittingCharge
            labourAmt = parsed.labourCharge
            transportAmt = parsed.transportCharge
            otherAmt = parsed.otherCharge

            val itemsToPrint = parsed.items.ifEmpty {
                listOf(
                    MeasurementBillItem(
                        categoryOption = parsed.subCategory,
                        categoryLabel = parsed.categoryLabel,
                        unitMode = parsed.unitMode,
                        primaryInput = measurement.lengthFt,
                        secondaryInput = measurement.heightFt,
                        measuredQty = measurement.totalAreaOrRft,
                        rate = measurement.rate,
                        total = measurement.totalAreaOrRft * measurement.rate
                    )
                )
            }

            itemsToPrint.forEachIndexed { idx, item ->
                if (y > PAGE_HEIGHT - 120f) {
                    doc.finishPage(page)
                    pageNum += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                val labelText = "${idx + 1}. ${item.categoryLabel}".take(28)
                val qtyText = MeasurementMetadata.formatItemQuantitySummary(item).take(27)
                val rateText = "${formatRupees(item.rate)}/${item.unitMode.unitLabel}"
                val amtText = formatRupees(item.total)

                canvas.drawText(labelText, 42f, y, bodyDark)
                canvas.drawText(qtyText, 225f, y, bodyDark)
                canvas.drawText(rateText, 388f, y, bodyDark)
                canvas.drawText(amtText, PAGE_WIDTH - 42f, y, bodyRight)
                y += 22f
            }
            itemsTotal = itemsToPrint.sumOf { it.total }
        }

        canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, dividerPaint)
        y += 20f

        canvas.drawText(if (isWinBill) "Windows / Items Total" else "Items Total", 36f, y, boldDark)
        canvas.drawText(formatRupees(itemsTotal), PAGE_WIDTH - 42f, y, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })
        y += 20f

        // Print ONLY individual charges > 0 with NO Extra Charges heading
        val chargeRows = listOfNotNull(
            if (fittingAmt > 0.0) "Fitting" to fittingAmt else null,
            if (labourAmt > 0.0) "Labour" to labourAmt else null,
            if (transportAmt > 0.0) "Transport" to transportAmt else null,
            if (otherAmt > 0.0) "Other Charges" to otherAmt else null
        )
        chargeRows.forEach { (label, amount) ->
            canvas.drawText(label, 36f, y, bodyDark)
            canvas.drawText(formatRupees(amount), PAGE_WIDTH - 42f, y, bodyRight)
            y += 20f
        }

        canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, dividerPaint)
        y += 22f
        canvas.drawText("Total Amount", 36f, y, totalNavy)
        canvas.drawText(formatRupees(measurement.totalAmount), PAGE_WIDTH - 42f, y, totalNavyRight)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeReportPdf(
        outputStream: OutputStream,
        reportTitle: String,
        periodLabel: String,
        totalSales: Double,
        totalReceived: Double,
        totalExpenses: Double,
        netCashflow: Double,
        billsCount: Int,
        shop: ShopSettingsEntity?
    ) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas
        val navyPaint = Paint().apply { color = Color.rgb(15, 41, 66); isAntiAlias = true }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 11f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 11.5f; isAntiAlias = true }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 100f, navyPaint)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", 36f, 42f, whiteTitle)
        canvas.drawText("$reportTitle — $periodLabel", 36f, 70f, whiteSub)

        var y = 145f
        listOf(
            "Bills Generated: $billsCount",
            "Total Sales Billed: ${formatRupees(totalSales)}",
            "Total Cash/UPI Received: ${formatRupees(totalReceived)}",
            "Total Purchases & Expenses: ${formatRupees(totalExpenses)}",
            "Net Cashflow (Received - Expenses): ${formatRupees(netCashflow)}"
        ).forEachIndexed { idx, line ->
            canvas.drawText(line, 36f, y, if (idx == 4) boldDark else bodyDark)
            y += 30f
        }
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun shareSaleInvoicePdf(context: Context, sale: SaleEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Invoice_${safeName}.pdf")
        FileOutputStream(file).use { writeSaleInvoicePdf(it, sale, shop) }
        sharePdfFile(context, file, "Invoice ${sale.invoiceNumber} - ${sale.customerName}")
    }

    fun shareEstimatePdf(context: Context, estimate: InteriorEstimateEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = estimate.estimateNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Estimate_${safeName}.pdf")
        FileOutputStream(file).use { writeEstimatePdf(it, estimate, shop) }
        sharePdfFile(context, file, "Estimate ${estimate.estimateNumber} - ${estimate.customerName}")
    }

    fun shareMeasurementPdf(context: Context, measurement: MeasurementEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "Bill_${measurement.id}.pdf")
        FileOutputStream(file).use { writeMeasurementPdf(it, measurement, shop) }
        val label = if (WindowBillMetadata.isWindowBill(measurement) || measurement.category == "ALUMINIUM_GLASS_BALCONY") {
            "Aluminium Windows Bill"
        } else {
            "Steel Measurement Bill"
        }
        sharePdfFile(context, file, "$label - ${measurement.customerName}")
    }

    fun shareMeasurementWhatsAppPdf(context: Context, measurement: MeasurementEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "Bill_${measurement.id}.pdf")
        FileOutputStream(file).use { writeMeasurementPdf(it, measurement, shop) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val digits = measurement.customerPhone.filter { it.isDigit() }
        val waNumber = if (digits.length >= 10) "91${digits.takeLast(10)}" else null
        val isWinBill = WindowBillMetadata.isWindowBill(measurement) || measurement.category == "ALUMINIUM_GLASS_BALCONY"
        val billTitle = if (isWinBill) "Aluminium Windows Bill" else "Steel Measurement Bill"
        val title = "$billTitle - ${measurement.customerName}"
        val messageText = "Aravalli Steel PVC Furniture • $billTitle for ${measurement.customerName} (${formatRupees(measurement.totalAmount)})"

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, messageText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (waNumber != null) {
                putExtra("jid", "$waNumber@s.whatsapp.net")
            }
        }

        var launched = false
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(Intent(baseIntent).apply { setPackage(pkg) })
                launched = true
                break
            } catch (_: ActivityNotFoundException) {
                // Try next WhatsApp package or fallback chooser
            }
        }
        if (!launched) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, messageText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, title))
        }
    }

    fun shareReportPdf(
        context: Context,
        reportTitle: String,
        periodLabel: String,
        totalSales: Double,
        totalReceived: Double,
        totalExpenses: Double,
        netCashflow: Double,
        billsCount: Int,
        shop: ShopSettingsEntity?
    ) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safePeriod = periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Aravalli_Report_${safePeriod}.pdf")
        FileOutputStream(file).use {
            writeReportPdf(it, reportTitle, periodLabel, totalSales, totalReceived, totalExpenses, netCashflow, billsCount, shop)
        }
        sharePdfFile(context, file, "$reportTitle ($periodLabel)")
    }

    private fun sharePdfFile(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
