package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.AttendanceEntity
import com.example.data.local.InteriorEstimateEntity
import com.example.data.local.MeasurementEntity
import com.example.data.local.SaleEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffEntity
import com.example.reminders.SilentReminderManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream

object PdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    @Volatile
    private var cachedLogoBitmap: Bitmap? = null

    private fun getBrandLogoBitmap(context: Context): Bitmap? {
        cachedLogoBitmap?.let { if (!it.isRecycled) return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_aravalli_brand_logo, opts)
            var sample = 1
            while (opts.outWidth / sample > 512 || opts.outHeight / sample > 512) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_aravalli_brand_logo, decodeOpts)
                ?.also { cachedLogoBitmap = it }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Draws the Aravalli Steel logo inside a crisp white circular badge on dark PDF headers.
     * Returns the X coordinate where the header title/subtitle text should begin.
     */
    private fun drawBrandHeaderLogo(
        context: Context?,
        canvas: Canvas,
        headerHeight: Float,
        defaultTextX: Float = 36f,
        leftX: Float = 26f,
        logoSize: Float = 56f
    ): Float {
        if (context == null) return defaultTextX
        val bitmap = getBrandLogoBitmap(context) ?: return defaultTextX
        val topY = (headerHeight - logoSize) / 2f
        val cx = leftX + logoSize / 2f
        val cy = topY + logoSize / 2f
        val badgePaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, logoSize / 2f + 2f, badgePaint)
        val clipPath = Path().apply {
            addCircle(cx, cy, logoSize / 2f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        val dest = RectF(leftX, topY, leftX + logoSize, topY + logoSize)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, dest, bmpPaint)
        canvas.restore()
        return leftX + logoSize + 14f
    }

    fun writeSaleInvoicePdf(
        outputStream: OutputStream,
        sale: SaleEntity,
        shop: ShopSettingsEntity?,
        context: Context? = null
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
            color = Color.WHITE; textSize = 23f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
        }
        val whiteSub = Paint().apply { color = Color.rgb(215, 228, 242); textSize = 13f; isAntiAlias = true }
        val boldDark = Paint().apply {
            color = Color.rgb(19, 29, 39); textSize = 13.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true
        }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 13f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(100, 112, 125); textSize = 11.5f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }

        // Top Brand Header
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 118f, navyPaint)
        canvas.drawRect(0f, 118f, PAGE_WIDTH.toFloat(), 124f, copperPaint)
        val saleTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 118f, defaultTextX = 36f, leftX = 28f, logoSize = 64f)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", saleTextX, 42f, whiteTitle)
        canvas.drawText(shop?.shopLocation?.ifBlank { "Modasa, Gujarat" } ?: "Modasa, Gujarat", saleTextX, 65f, whiteSub)
        val phoneLine = buildString {
            if (!shop?.shopPhone.isNullOrBlank()) append("Mo: ${shop?.shopPhone}  ")
            if (!shop?.gstNumber.isNullOrBlank()) append("GSTIN: ${shop?.gstNumber}")
        }.ifBlank { "PVC Kitchen • Wardrobe • SS 304 Railing • Aluminium Glass" }
        canvas.drawText(phoneLine.take(56), saleTextX, 86f, whiteSub)
        canvas.drawText("TAX / SALES INVOICE", saleTextX, 107f, Paint(whiteSub).apply { color = Color.rgb(240, 186, 128); typeface = Typeface.DEFAULT_BOLD })

        // Meta box
        canvas.drawRect(36f, 140f, PAGE_WIDTH - 36f, 220f, lightBgPaint)
        canvas.drawText("Bill To:", 48f, 160f, mutedText)
        canvas.drawText(sale.customerName.ifBlank { "Walk-in Customer" }.take(28), 48f, 181f, boldDark)
        if (sale.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${sale.customerPhone}", 48f, 202f, bodyDark)
        }
        canvas.drawText("Invoice No: ${sale.invoiceNumber}", PAGE_WIDTH - 48f, 162f, rightBold)
        canvas.drawText("Date: ${formatDate(sale.saleDateMillis)}", PAGE_WIDTH - 48f, 183f, rightBody)
        canvas.drawText("Payment: ${sale.paymentMode}", PAGE_WIDTH - 48f, 204f, rightBody)

        // Table Header
        var y = 248f
        canvas.drawRect(36f, y - 19f, PAGE_WIDTH - 36f, y + 10f, navyPaint)
        val headerWhite = Paint().apply { color = Color.WHITE; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val headerRight = Paint(headerWhite).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("#", 44f, y, headerWhite)
        canvas.drawText("Item / Work Description", 68f, y, headerWhite)
        canvas.drawText("Qty", 365f, y, headerRight)
        canvas.drawText("Rate", 455f, y, headerRight)
        canvas.drawText("Amount", PAGE_WIDTH - 44f, y, headerRight)

        y += 28f
        sale.items.forEachIndexed { idx, item ->
            if (y > 650f) return@forEachIndexed
            canvas.drawText("${idx + 1}", 44f, y, bodyDark)
            canvas.drawText(item.name.take(30), 68f, y, bodyDark)
            canvas.drawText("${formatNumber(item.qty)} ${item.unit}", 365f, y, rightBody)
            canvas.drawText(formatRupees(item.rate), 455f, y, rightBody)
            canvas.drawText(formatRupees(item.total), PAGE_WIDTH - 44f, y, rightBold)
            y += 9f
            canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
            y += 22f
        }

        // Totals Block
        y = maxOf(y + 16f, 476f)
        val boxLeft = 304f
        canvas.drawRect(boxLeft, y, PAGE_WIDTH - 36f, y + 172f, lightBgPaint)
        var ty = y + 24f
        fun drawSummaryRow(label: String, value: String, bold: Boolean = false, colorOverride: Int? = null) {
            val lPaint = if (bold) Paint(boldDark) else Paint(bodyDark)
            val rPaint = if (bold) Paint(rightBold) else Paint(rightBody)
            if (colorOverride != null) {
                lPaint.color = colorOverride; rPaint.color = colorOverride
            }
            canvas.drawText(label, boxLeft + 14f, ty, lPaint)
            canvas.drawText(value, PAGE_WIDTH - 46f, ty, rPaint)
            ty += 24f
        }
        drawSummaryRow("Subtotal", formatRupees(sale.subtotal))
        if (sale.discount > 0) drawSummaryRow("Discount", "- ${formatRupees(sale.discount)}")
        if (sale.gstPercent > 0) drawSummaryRow("GST (${formatNumber(sale.gstPercent)}%)", formatRupees(sale.gstAmount))
        canvas.drawLine(boxLeft + 10f, ty - 14f, PAGE_WIDTH - 46f, ty - 14f, linePaint)
        drawSummaryRow("Grand Total", formatRupees(sale.totalAmount), bold = true)
        drawSummaryRow("Paid Amount", formatRupees(sale.paidAmount), bold = true, colorOverride = Color.rgb(21, 128, 61))
        drawSummaryRow("Balance Due", formatRupees(sale.dueAmount), bold = true, colorOverride = if (sale.dueAmount > 0) Color.rgb(198, 40, 40) else Color.rgb(21, 128, 61))

        if (sale.notes.isNotBlank()) {
            canvas.drawText("Notes:", 36f, y + 24f, boldDark)
            canvas.drawText(sale.notes.take(40), 36f, y + 46f, bodyDark)
        }

        // Footer
        canvas.drawLine(36f, 766f, PAGE_WIDTH - 36f, 766f, linePaint)
        canvas.drawText("Thank you for choosing Aravalli Steel PVC Furniture!", 36f, 792f, mutedText)
        canvas.drawText("Authorized Signatory", PAGE_WIDTH - 36f, 792f, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeEstimatePdf(
        outputStream: OutputStream,
        estimate: InteriorEstimateEntity,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val parsedPvc = PvcEstimateCodec.parseEstimate(estimate)
        if (parsedPvc.isPvcPop && parsedPvc.items.isNotEmpty()) {
            writePvcEstimatePdf(outputStream, estimate, parsedPvc, shop, context)
            return
        }

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(15, 41, 66); isAntiAlias = true }
        val copperPaint = Paint().apply { color = Color.rgb(200, 117, 45); isAntiAlias = true }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 12.5f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 13f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply { color = Color.rgb(210, 205, 196); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 114f, navyPaint)
        canvas.drawRect(0f, 114f, PAGE_WIDTH.toFloat(), 120f, copperPaint)
        val estTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 114f, defaultTextX = 36f, leftX = 28f, logoSize = 62f)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", estTextX, 42f, whiteTitle)
        canvas.drawText("${shop?.shopLocation ?: "Modasa, Gujarat"}  •  INTERIOR QUOTATION".take(58), estTextX, 68f, whiteSub)
        canvas.drawText("Estimate #: ${estimate.estimateNumber}   Date: ${formatDate(estimate.dateMillis)}", estTextX, 92f, whiteSub)

        var y = 148f
        canvas.drawText("Customer: ${estimate.customerName} (${estimate.customerPhone})".take(56), 36f, y, boldDark); y += 22f
        canvas.drawText("Project: ${estimate.projectType.replace("_", " ")}  |  ${estimate.layoutType}  |  ${estimate.materialGrade}".take(62), 36f, y, bodyDark); y += 32f

        canvas.drawRect(36f, y - 19f, PAGE_WIDTH - 36f, y + 10f, navyPaint)
        val hdr = Paint().apply { color = Color.WHITE; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val hdrR = Paint(hdr).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Work Module / Item", 46f, y, hdr)
        canvas.drawText("Area (Sq.Ft)", 365f, y, hdrR)
        canvas.drawText("Rate", 455f, y, hdrR)
        canvas.drawText("Total", PAGE_WIDTH - 44f, y, hdrR)

        y += 28f
        estimate.items.forEach { item ->
            if (y > 670f) return@forEach
            canvas.drawText(item.name.take(32), 46f, y, bodyDark)
            canvas.drawText(formatNumber(item.areaSqft), 365f, y, rightBody)
            canvas.drawText(formatRupees(item.rate), 455f, y, rightBody)
            canvas.drawText(formatRupees(item.total), PAGE_WIDTH - 44f, y, rightBold)
            y += 9f
            canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
            y += 22f
        }

        y += 22f
        canvas.drawText("Subtotal: ${formatRupees(estimate.subtotal)}", PAGE_WIDTH - 44f, y, rightBody); y += 22f
        if (estimate.discount > 0) {
            canvas.drawText("Discount: - ${formatRupees(estimate.discount)}", PAGE_WIDTH - 44f, y, rightBody); y += 22f
        }
        if (estimate.gstPercent > 0) {
            canvas.drawText("GST (${formatNumber(estimate.gstPercent)}%)", PAGE_WIDTH - 44f, y, rightBody); y += 22f
        }
        canvas.drawText("Estimated Grand Total: ${formatRupees(estimate.totalAmount)}", PAGE_WIDTH - 44f, y + 8f, Paint(rightBold).apply { textSize = 16f })

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writePvcEstimatePdf(
        outputStream: OutputStream,
        estimate: InteriorEstimateEntity,
        parsed: ParsedPvcEstimate,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val darkInk = Paint().apply { color = Color.rgb(17, 24, 39); isAntiAlias = true }
        val lightMutedBg = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val tableHeaderBg = Paint().apply { color = Color.rgb(243, 244, 246); isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.rgb(229, 231, 235); strokeWidth = 1f }

        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 21f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(209, 213, 219); textSize = 12f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 12.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(55, 65, 81); textSize = 12f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(107, 114, 128); textSize = 11f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
        val grandTotalPaint = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 16f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val grandTotalRight = Paint(grandTotalPaint).apply { textAlign = Paint.Align.RIGHT }

        // Clean Shop Header (#111827 Apple-minimalist printable header)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 106f, darkInk)
        val pvcTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 106f, defaultTextX = 36f, leftX = 28f, logoSize = 58f)
        val shopName = shop?.shopName?.ifBlank { PvcEstimateCodec.SHOP_TITLE }?.uppercase()
            ?: PvcEstimateCodec.SHOP_TITLE.uppercase()
        canvas.drawText(shopName, pvcTextX, 40f, whiteTitle)
        canvas.drawText("${PvcEstimateCodec.SHOP_ADDRESS} • PVC BILL".take(58), pvcTextX, 64f, whiteSub)
        canvas.drawText("Bill #: ${estimate.estimateNumber}   •   Date: ${formatDate(estimate.dateMillis)}", pvcTextX, 86f, whiteSub)

        // Party Details Box
        canvas.drawRect(36f, 122f, PAGE_WIDTH - 36f, 198f, lightMutedBg)
        canvas.drawText("Party Name: ${parsed.partyName.ifBlank { "Customer" }}".take(52), 46f, 144f, boldDark)
        if (parsed.partyPhone.isNotBlank()) {
            canvas.drawText("Mobile: ${parsed.partyPhone}", 46f, 166f, bodyDark)
        }
        if (parsed.partyAddress.isNotBlank()) {
            canvas.drawText("Address: ${parsed.partyAddress.take(58)}", 46f, 187f, bodyDark)
        }

        // Printable Table Header
        var y = 226f
        canvas.drawRect(36f, y - 18f, PAGE_WIDTH - 36f, y + 10f, tableHeaderBg)
        canvas.drawText("#  Item", 42f, y, boldDark)
        canvas.drawText("Mode / Size", 206f, y, boldDark)
        canvas.drawText("Qty / Sheets", 346f, y, boldDark)
        canvas.drawText("Rate", 468f, y, rightBold)
        canvas.drawText("Amount", PAGE_WIDTH - 42f, y, rightBold)
        y += 28f

        parsed.items.forEachIndexed { idx, item ->
            val neededHeight = if (item.note.isNotBlank()) 44f else 28f
            if (y + neededHeight > PAGE_HEIGHT - 125f) {
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = 52f
                canvas.drawRect(36f, y - 18f, PAGE_WIDTH - 36f, y + 10f, tableHeaderBg)
                canvas.drawText("#  Item", 42f, y, boldDark)
                canvas.drawText("Mode / Size", 206f, y, boldDark)
                canvas.drawText("Qty / Sheets", 346f, y, boldDark)
                canvas.drawText("Rate", 468f, y, rightBold)
                canvas.drawText("Amount", PAGE_WIDTH - 42f, y, rightBold)
                y += 28f
            }

            canvas.drawText("${idx + 1}. ${item.category.label}".take(20), 42f, y, boldDark)
            val sizeCol = if (item.isNagMode) "Nag Mode" else "${item.modeLabel} (${item.formatDimensionsSummary()})"
            canvas.drawText(sizeCol.take(20), 206f, y, bodyDark)
            val qtySheetCol = if (item.isNagMode) "${item.qty} Nag" else "${fmtClean(item.areaSqFt)} SqFt"
            canvas.drawText(qtySheetCol.take(16), 346f, y, bodyDark)
            canvas.drawText(formatRupees(item.rate), 468f, y, rightBody)
            canvas.drawText(formatRupees(item.totalAmount), PAGE_WIDTH - 42f, y, rightBold)

            if (item.note.isNotBlank()) {
                y += 16f
                canvas.drawText("Note: ${item.note.take(40)}", 52f, y, mutedText)
            }
            y += 10f
            canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
            y += 20f
        }

        // Totals Summary Footer
        y += 12f
        val totalSqFt = parsed.items.filter { !it.isNagMode }.sumOf { it.areaSqFt }
        val totalNag = parsed.items.filter { it.isNagMode }.sumOf { it.qty }
        val totalDoorSheets = parsed.items.sumOf { it.doorSheets }
        val totalBoxSheets = parsed.items.sumOf { it.boxSheets }

        if (totalSqFt > 0.0) {
            canvas.drawText("Total Sq.Ft", 36f, y, bodyDark)
            canvas.drawText("${fmtClean(totalSqFt)} Sq.Ft", PAGE_WIDTH - 42f, y, rightBody)
            y += 22f
        }
        if (totalNag > 0) {
            canvas.drawText("Total Nag", 36f, y, bodyDark)
            canvas.drawText("$totalNag Nag", PAGE_WIDTH - 42f, y, rightBody)
            y += 22f
        }
        if (totalDoorSheets > 0 || totalBoxSheets > 0) {
            canvas.drawText("Estimated Sheets", 36f, y, bodyDark)
            canvas.drawText("Door: $totalDoorSheets sht  •  Box: $totalBoxSheets sht", PAGE_WIDTH - 42f, y, rightBody)
            y += 22f
        }

        canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, linePaint)
        y += 28f
        canvas.drawText("Grand Total", 36f, y, grandTotalPaint)
        canvas.drawText(formatRupees(estimate.totalAmount), PAGE_WIDTH - 42f, y, grandTotalRight)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeMeasurementPdf(
        outputStream: OutputStream,
        measurement: MeasurementEntity,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(10, 38, 71); isAntiAlias = true }
        val lightHeaderPaint = Paint().apply { color = Color.rgb(245, 243, 238); isAntiAlias = true }
        val dividerPaint = Paint().apply { color = Color.rgb(210, 205, 196); strokeWidth = 1f }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 12.5f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val totalNavy = Paint().apply { color = Color.rgb(10, 38, 71); textSize = 16.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val totalNavyRight = Paint().apply { color = Color.rgb(10, 38, 71); textSize = 16.5f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 13f; isAntiAlias = true }
        val bodyRight = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 13f; textAlign = Paint.Align.RIGHT; isAntiAlias = true }

        val parsed = MeasurementMetadata.parse(measurement)
        val shopName = shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase()
            ?: "ARAVALLI STEEL PVC FURNITURE"
        val shopLoc = shop?.shopLocation?.trim().orEmpty()
        val headerSubtitle = if (shopLoc.isNotEmpty()) "$shopLoc  •  STEEL MEASUREMENT BILL" else "STEEL MEASUREMENT BILL"

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 106f, navyPaint)
        val msrTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 106f, defaultTextX = 36f, leftX = 28f, logoSize = 58f)
        canvas.drawText(shopName, msrTextX, 42f, whiteTitle)
        canvas.drawText(headerSubtitle.take(58), msrTextX, 72f, whiteSub)

        var y = 138f
        canvas.drawText("Date: ${formatDate(measurement.dateMillis)}", 36f, y, bodyDark)
        y += 24f
        canvas.drawText(
            "Party: ${measurement.customerName}${if (measurement.customerPhone.isNotBlank()) "  •  Mob: ${measurement.customerPhone}" else ""}".take(54),
            36f,
            y,
            boldDark
        )
        y += 24f
        if (measurement.siteLocation.isNotBlank()) {
            canvas.drawText("Address / Area: ${measurement.siteLocation.take(46)}", 36f, y, bodyDark)
            y += 24f
        }
        y += 10f

        // Table Header
        canvas.drawRect(36f, y - 18f, PAGE_WIDTH - 36f, y + 10f, lightHeaderPaint)
        canvas.drawText("#  Item / Category", 42f, y, boldDark)
        canvas.drawText("Measurement", 220f, y, boldDark)
        canvas.drawText("Rate", 385f, y, boldDark)
        canvas.drawText("Amount", PAGE_WIDTH - 42f, y, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })
        y += 28f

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
            if (y > PAGE_HEIGHT - 125f) {
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = 52f
            }
            val labelText = "${idx + 1}. ${item.categoryLabel}".take(22)
            val qtyText = MeasurementMetadata.formatItemQuantitySummary(item).take(22)
            val rateText = "${formatRupees(item.rate)}/${item.unitMode.unitLabel}"
            val amtText = formatRupees(item.total)

            canvas.drawText(labelText, 42f, y, bodyDark)
            canvas.drawText(qtyText, 220f, y, bodyDark)
            canvas.drawText(rateText, 385f, y, bodyDark)
            canvas.drawText(amtText, PAGE_WIDTH - 42f, y, bodyRight)
            y += 26f
        }

        canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, dividerPaint)
        y += 24f

        val itemsTotal = itemsToPrint.sumOf { it.total }
        canvas.drawText("Items Total", 36f, y, boldDark)
        canvas.drawText(formatRupees(itemsTotal), PAGE_WIDTH - 42f, y, Paint(boldDark).apply { textAlign = Paint.Align.RIGHT })
        y += 24f

        // Print ONLY individual charges > 0 with NO "Extra Charges" heading
        val chargeRows = listOfNotNull(
            if (parsed.fittingCharge > 0.0) "Fitting" to parsed.fittingCharge else null,
            if (parsed.labourCharge > 0.0) "Labour" to parsed.labourCharge else null,
            if (parsed.transportCharge > 0.0) "Transport" to parsed.transportCharge else null,
            if (parsed.otherCharge > 0.0) "Other Charges" to parsed.otherCharge else null
        )
        chargeRows.forEach { (label, amount) ->
            canvas.drawText(label, 36f, y, bodyDark)
            canvas.drawText(formatRupees(amount), PAGE_WIDTH - 42f, y, bodyRight)
            y += 24f
        }

        canvas.drawLine(36f, y, PAGE_WIDTH - 36f, y, dividerPaint)
        y += 28f
        canvas.drawText("Total Amount", 36f, y, totalNavy)
        canvas.drawText(formatRupees(measurement.totalAmount), PAGE_WIDTH - 42f, y, totalNavyRight)

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeDetailedReportPdf(
        outputStream: OutputStream,
        isDaily: Boolean,
        periodLabel: String,
        groupedSales: List<DateGroupedSales>,
        expenses: List<com.example.data.local.ExpenseEntity>,
        totalSales: Double,
        totalReceived: Double,
        totalExpenses: Double,
        netCashflow: Double,
        billsCount: Int,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val darkInk = Paint().apply { color = Color.rgb(17, 24, 39); isAntiAlias = true }
        val cardCreamBg = Paint().apply { color = Color.rgb(250, 247, 242); isAntiAlias = true }
        val dayHeaderBg = Paint().apply { color = Color.rgb(243, 244, 246); isAntiAlias = true }
        val tableHeaderBg = Paint().apply { color = Color.rgb(235, 238, 242); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(220, 224, 230); strokeWidth = 1f }

        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(215, 220, 228); textSize = 11.8f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(55, 65, 81); textSize = 11.2f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(107, 114, 128); textSize = 10.2f; isAntiAlias = true }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
        val inGreen = Paint(bodyDark).apply { color = Color.rgb(21, 128, 61); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val outAmber = Paint(bodyDark).apply { color = Color.rgb(180, 83, 9); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        fun nextPage() {
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
        }

        // Shop Header
        val reportTypeLabel = if (isDaily) "Daily Detailed Report" else "Monthly Detailed Report"
        val shopAddressLine = "${shop?.shopName?.ifBlank { "Aravalli Steel & PVC Furniture" } ?: "Aravalli Steel & PVC Furniture"}, Shyam Arcade, 14, Meghraj Rd, Modasa, 383315"
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 100f, darkInk)
        val repTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 100f, defaultTextX = 30f, leftX = 24f, logoSize = 54f)
        canvas.drawText("ARAVALLI XSALE — $reportTypeLabel", repTextX, 36f, whiteTitle)
        canvas.drawText(shopAddressLine.take(62), repTextX, 58f, whiteSub)
        canvas.drawText("Period: $periodLabel", repTextX, 80f, whiteSub)

        // 4-Column Summary Strip
        var y = 114f
        val stripLeft = 30f
        val stripWidth = PAGE_WIDTH - 60f
        val colWidth = stripWidth / 4f
        canvas.drawRect(stripLeft, y, stripLeft + stripWidth, y + 66f, cardCreamBg)
        canvas.drawLine(stripLeft, y, stripLeft + stripWidth, y, borderPaint)
        canvas.drawLine(stripLeft, y + 66f, stripLeft + stripWidth, y + 66f, borderPaint)
        for (i in 1..3) {
            val x = stripLeft + colWidth * i
            canvas.drawLine(x, y + 6f, x, y + 60f, borderPaint)
        }

        val summaryColumns = listOf(
            Triple("Total Sale", formatRupees(totalSales), "$billsCount Bills"),
            Triple("Cash Inflow", formatRupees(totalReceived), "Received"),
            Triple("Cash Outflow", formatRupees(totalExpenses), "${expenses.size} Entries"),
            Triple("Net Cashflow", formatRupees(netCashflow), if (netCashflow >= 0) "Surplus" else "Deficit")
        )
        summaryColumns.forEachIndexed { idx, (label, amountStr, subStr) ->
            val cx = stripLeft + colWidth * idx + 9f
            canvas.drawText(label, cx, y + 18f, mutedText)
            canvas.drawText(amountStr, cx, y + 39f, boldDark)
            canvas.drawText(subStr, cx, y + 56f, mutedText)
        }

        y += 88f

        fun drawBillsTableHeader(topY: Float): Float {
            canvas.drawRect(30f, topY - 15f, PAGE_WIDTH - 30f, topY + 8f, tableHeaderBg)
            canvas.drawText("Bill ID", 36f, topY, boldDark)
            canvas.drawText("Customer / Mob", 104f, topY, boldDark)
            canvas.drawText("Details", 232f, topY, boldDark)
            canvas.drawText("Mode", 374f, topY, boldDark)
            canvas.drawText("In/Out", 430f, topY, boldDark)
            canvas.drawText("Amount", PAGE_WIDTH - 36f, topY, rightBold)
            return topY + 23f
        }

        if (groupedSales.isEmpty()) {
            canvas.drawText("No customer sale bills recorded in this period.", 30f, y, bodyDark)
            y += 28f
        } else {
            groupedSales.forEach { group ->
                if (y > PAGE_HEIGHT - 130f) {
                    nextPage()
                    y = 46f
                }
                // Day Header (Date, Day Sale total, Bills count)
                canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 9f, dayHeaderBg)
                canvas.drawText(group.dateLabel, 36f, y, boldDark)
                canvas.drawText("${group.bills.size} Bills", 290f, y, bodyDark)
                canvas.drawText("Day Sale: ${formatRupees(group.dayTotalSale)}", PAGE_WIDTH - 36f, y, rightBold)
                y += 24f
                y = drawBillsTableHeader(y)

                group.bills.forEach { sale ->
                    if (y > PAGE_HEIGHT - 82f) {
                        nextPage()
                        y = 46f
                        canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 9f, dayHeaderBg)
                        canvas.drawText("${group.dateLabel} (cont.)", 36f, y, boldDark)
                        canvas.drawText("Day Sale: ${formatRupees(group.dayTotalSale)}", PAGE_WIDTH - 36f, y, rightBold)
                        y += 24f
                        y = drawBillsTableHeader(y)
                    }

                    val custMob = buildString {
                        append(sale.customerName.ifBlank { "Walk-in" })
                        if (sale.customerPhone.isNotBlank()) append(" / ${sale.customerPhone}")
                    }.take(18)
                    val details = sale.items.joinToString(", ") { it.name }
                        .ifBlank { "Sale Bill" }
                        .take(21)
                    val inOutText = when {
                        sale.paidAmount > 0.0 -> "In ${formatRupees(sale.paidAmount)}"
                        sale.dueAmount > 0.0 -> "Due"
                        else -> "In"
                    }.take(11)

                    canvas.drawText(sale.invoiceNumber.take(9), 36f, y, bodyDark)
                    canvas.drawText(custMob, 104f, y, bodyDark)
                    canvas.drawText(details, 232f, y, bodyDark)
                    canvas.drawText(sale.paymentMode.take(6), 374f, y, bodyDark)
                    canvas.drawText(inOutText, 430f, y, if (sale.paidAmount > 0.0) inGreen else mutedText)
                    canvas.drawText(formatRupees(sale.totalAmount), PAGE_WIDTH - 36f, y, rightBold)

                    y += 8f
                    canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
                    y += 18f
                }
                y += 12f
            }
        }

        // Optional Outflow / Expenses block when expenses exist in period
        if (expenses.isNotEmpty()) {
            if (y > PAGE_HEIGHT - 120f) {
                nextPage()
                y = 46f
            }
            canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 9f, dayHeaderBg)
            canvas.drawText("Expenses & Purchases (${expenses.size})", 36f, y, boldDark)
            canvas.drawText("Outflow: ${formatRupees(totalExpenses)}", PAGE_WIDTH - 36f, y, rightBold)
            y += 23f

            expenses.forEach { exp ->
                if (y > PAGE_HEIGHT - 76f) {
                    nextPage()
                    y = 46f
                }
                canvas.drawText(formatDate(exp.dateMillis), 36f, y, bodyDark)
                canvas.drawText(exp.title.take(24), 122f, y, bodyDark)
                canvas.drawText(exp.category.take(15), 310f, y, bodyDark)
                canvas.drawText("OUT", 432f, y, outAmber)
                canvas.drawText(formatRupees(exp.amount), PAGE_WIDTH - 36f, y, rightBody)
                y += 8f
                canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
                y += 18f
            }
            y += 12f
        }

        // Grand Total Sale Banner
        if (y > PAGE_HEIGHT - 80f) {
            nextPage()
            y = 46f
        }
        canvas.drawRect(30f, y, PAGE_WIDTH - 30f, y + 42f, darkInk)
        canvas.drawText("GRAND TOTAL SALE ($billsCount Bills)", 42f, y + 27f, Paint(whiteTitle).apply { textSize = 14.5f })
        canvas.drawText(formatRupees(totalSales), PAGE_WIDTH - 42f, y + 27f, Paint(whiteTitle).apply { textSize = 16f; textAlign = Paint.Align.RIGHT })

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun printOrShareDetailedReportPdf(
        context: Context,
        isDaily: Boolean,
        periodLabel: String,
        groupedSales: List<DateGroupedSales>,
        expenses: List<com.example.data.local.ExpenseEntity>,
        totalSales: Double,
        totalReceived: Double,
        totalExpenses: Double,
        netCashflow: Double,
        billsCount: Int,
        shop: ShopSettingsEntity?
    ) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safePeriod = periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
        val file = File(dir, "Aravalli_Detailed_Report_${safePeriod}.pdf")
        FileOutputStream(file).use {
            writeDetailedReportPdf(
                outputStream = it,
                isDaily = isDaily,
                periodLabel = periodLabel,
                groupedSales = groupedSales,
                expenses = expenses,
                totalSales = totalSales,
                totalReceived = totalReceived,
                totalExpenses = totalExpenses,
                netCashflow = netCashflow,
                billsCount = billsCount,
                shop = shop,
                context = context
            )
        }
        val title = if (isDaily) "ARAVALLI XSALE - Daily Report ($periodLabel)" else "ARAVALLI XSALE - Monthly Report ($periodLabel)"
        printPdfFile(context, file, title, title)
    }

    fun writeDayAttendancePdf(
        outputStream: OutputStream,
        dateKey: String,
        dateLabel: String,
        activeStaff: List<StaffEntity>,
        attendance: List<AttendanceEntity>,
        summary: DailyAttendanceSummary,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val darkInk = Paint().apply { color = Color.rgb(17, 24, 39); isAntiAlias = true }
        val creamBg = Paint().apply { color = Color.rgb(250, 247, 242); isAntiAlias = true }
        val headerBg = Paint().apply { color = Color.rgb(243, 244, 246); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(220, 224, 230); strokeWidth = 1f }

        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(215, 220, 228); textSize = 11.8f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 12.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(55, 65, 81); textSize = 11.5f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(107, 114, 128); textSize = 10.2f; isAntiAlias = true }
        val greenBold = Paint(boldDark).apply { color = Color.rgb(21, 128, 61) }
        val amberBold = Paint(boldDark).apply { color = Color.rgb(180, 83, 9) }
        val redBold = Paint(boldDark).apply { color = Color.rgb(198, 40, 40) }
        val blueBold = Paint(boldDark).apply { color = Color.rgb(29, 78, 216) }

        fun nextPage() {
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
        }

        val shopAddressLine = "${shop?.shopName?.ifBlank { "Aravalli Steel & PVC Furniture" } ?: "Aravalli Steel & PVC Furniture"}, Shyam Arcade, 14, Meghraj Rd, Modasa, 383315"
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 100f, darkInk)
        val dayTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 100f, defaultTextX = 30f, leftX = 24f, logoSize = 54f)
        canvas.drawText("ARAVALLI XSALE — Daily Attendance", dayTextX, 36f, whiteTitle)
        canvas.drawText(shopAddressLine.take(62), dayTextX, 58f, whiteSub)
        canvas.drawText("Date: $dateKey ($dateLabel) • Staff: ${activeStaff.size}", dayTextX, 80f, whiteSub)

        var y = 114f
        val stripLeft = 30f
        val stripWidth = PAGE_WIDTH - 60f
        val colWidth = stripWidth / 4f
        canvas.drawRect(stripLeft, y, stripLeft + stripWidth, y + 60f, creamBg)
        canvas.drawLine(stripLeft, y, stripLeft + stripWidth, y, borderPaint)
        canvas.drawLine(stripLeft, y + 60f, stripLeft + stripWidth, y + 60f, borderPaint)
        for (i in 1..3) {
            val x = stripLeft + colWidth * i
            canvas.drawLine(x, y + 6f, x, y + 54f, borderPaint)
        }

        val kpis = listOf(
            Triple("Present (P)", summary.presentCount.toString(), Paint(greenBold).apply { textSize = 15f }),
            Triple("Half Day (H)", summary.halfDayCount.toString(), Paint(amberBold).apply { textSize = 15f }),
            Triple("Absent (A)", summary.absentCount.toString(), Paint(redBold).apply { textSize = 15f }),
            Triple("Leave (L)", summary.leaveCount.toString(), Paint(blueBold).apply { textSize = 15f })
        )
        kpis.forEachIndexed { idx, (label, countStr, paintVal) ->
            val cx = stripLeft + colWidth * idx + 12f
            canvas.drawText(label, cx, y + 20f, mutedText)
            canvas.drawText(countStr, cx, y + 45f, paintVal)
        }

        y += 84f

        fun drawHeader(topY: Float): Float {
            canvas.drawRect(30f, topY - 16f, PAGE_WIDTH - 30f, topY + 8f, headerBg)
            canvas.drawText("#", 36f, topY, boldDark)
            canvas.drawText("Staff Name", 62f, topY, boldDark)
            canvas.drawText("Role", 220f, topY, boldDark)
            canvas.drawText("Status", 315f, topY, boldDark)
            canvas.drawText("OT / Adv", 430f, topY, boldDark)
            return topY + 24f
        }

        y = drawHeader(y)
        if (activeStaff.isEmpty()) {
            canvas.drawText("No staff members registered.", 36f, y, bodyDark)
        } else {
            activeStaff.forEachIndexed { idx, member ->
                if (y > PAGE_HEIGHT - 65f) {
                    nextPage()
                    y = drawHeader(48f)
                }
                val rec = attendance.firstOrNull { it.staffId == member.id && it.dateKey == dateKey }
                val statusLabel = StaffAttendanceUtils.statusDisplayLabel(rec?.status)
                val statusPaint = when (rec?.status) {
                    "PRESENT" -> greenBold
                    "HALF_DAY" -> amberBold
                    "ABSENT" -> redBold
                    "LEAVE" -> blueBold
                    else -> mutedText
                }
                val otAdv = buildString {
                    if ((rec?.overtimeHours ?: 0.0) > 0.0) append("OT ${formatNumber(rec!!.overtimeHours)}h ")
                    if ((rec?.advancePaid ?: 0.0) > 0.0) append("Adv ${formatRupees(rec!!.advancePaid)}")
                }.ifBlank { "-" }

                canvas.drawText("${idx + 1}", 36f, y, bodyDark)
                canvas.drawText(member.name.take(20), 62f, y, boldDark)
                canvas.drawText(member.role.take(12), 220f, y, bodyDark)
                canvas.drawText(statusLabel, 315f, y, statusPaint)
                canvas.drawText(otAdv.take(18), 430f, y, bodyDark)
                y += 8f
                canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
                y += 18f
            }
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun printOrShareDayAttendancePdf(
        context: Context,
        dateKey: String,
        dateLabel: String,
        activeStaff: List<StaffEntity>,
        attendance: List<AttendanceEntity>,
        summary: DailyAttendanceSummary,
        shop: ShopSettingsEntity?
    ) {
        val dir = File(context.cacheDir, "attendance").apply { mkdirs() }
        val file = File(dir, "Aravalli_Staff_Day_${dateKey}.pdf")
        FileOutputStream(file).use {
            writeDayAttendancePdf(it, dateKey, dateLabel, activeStaff, attendance, summary, shop, context)
        }
        val title = "ARAVALLI XSALE - Staff Attendance ($dateKey)"
        printPdfFile(context, file, title, title)
    }

    fun writeStaffRangeAttendancePdf(
        outputStream: OutputStream,
        report: StaffRangeAttendanceReport,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val darkInk = Paint().apply { color = Color.rgb(17, 24, 39); isAntiAlias = true }
        val creamBg = Paint().apply { color = Color.rgb(250, 247, 242); isAntiAlias = true }
        val headerBg = Paint().apply { color = Color.rgb(243, 244, 246); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(220, 224, 230); strokeWidth = 1f }

        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 18.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(215, 220, 228); textSize = 11.4f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(55, 65, 81); textSize = 11.2f; isAntiAlias = true }
        val mutedText = Paint().apply { color = Color.rgb(107, 114, 128); textSize = 10f; isAntiAlias = true }
        val greenBold = Paint(boldDark).apply { color = Color.rgb(21, 128, 61) }
        val amberBold = Paint(boldDark).apply { color = Color.rgb(180, 83, 9) }
        val redBold = Paint(boldDark).apply { color = Color.rgb(198, 40, 40) }
        val blueBold = Paint(boldDark).apply { color = Color.rgb(29, 78, 216) }

        fun nextPage() {
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
        }

        val shopAddressLine = "${shop?.shopName?.ifBlank { "Aravalli Steel & PVC Furniture" } ?: "Aravalli Steel & PVC Furniture"}, Shyam Arcade, 14, Meghraj Rd, Modasa, 383315"
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 110f, darkInk)
        val staffTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 110f, defaultTextX = 30f, leftX = 24f, logoSize = 56f)
        canvas.drawText("ARAVALLI XSALE — Attendance Report", staffTextX, 34f, whiteTitle)
        canvas.drawText(shopAddressLine.take(62), staffTextX, 56f, whiteSub)
        canvas.drawText("Staff: ${report.staff.name} (${report.staff.role}) • ${report.fromDateKey} to ${report.toDateKey}".take(64), staffTextX, 77f, whiteSub)
        if (report.staff.dailyWage > 0) {
            val approxEarned = (report.effectiveWorkingDays * report.staff.dailyWage) - report.totalAdvancePaid
            canvas.drawText("Wage: ${formatRupees(report.staff.dailyWage)}/d • Adv: ${formatRupees(report.totalAdvancePaid)} • Net: ${formatRupees(approxEarned.coerceAtLeast(0.0))}".take(64), staffTextX, 97f, whiteSub)
        }

        // 5-Column KPI Summary Strip: P, H, A, L, Effective Days (P + 0.5*H)
        var y = 124f
        val stripLeft = 30f
        val stripWidth = PAGE_WIDTH - 60f
        val colWidth = stripWidth / 5f
        canvas.drawRect(stripLeft, y, stripLeft + stripWidth, y + 60f, creamBg)
        canvas.drawLine(stripLeft, y, stripLeft + stripWidth, y, borderPaint)
        canvas.drawLine(stripLeft, y + 60f, stripLeft + stripWidth, y + 60f, borderPaint)
        for (i in 1..4) {
            val x = stripLeft + colWidth * i
            canvas.drawLine(x, y + 6f, x, y + 54f, borderPaint)
        }

        val effectiveText = if (report.effectiveWorkingDays % 1.0 == 0.0) {
            report.effectiveWorkingDays.toInt().toString()
        } else {
            String.format(java.util.Locale.getDefault(), "%.1f", report.effectiveWorkingDays)
        }

        val kpiCols = listOf(
            Triple("Present (P)", report.presentCount.toString(), Paint(greenBold).apply { textSize = 14.5f }),
            Triple("Half Day (H)", report.halfDayCount.toString(), Paint(amberBold).apply { textSize = 14.5f }),
            Triple("Absent (A)", report.absentCount.toString(), Paint(redBold).apply { textSize = 14.5f }),
            Triple("Leave (L)", report.leaveCount.toString(), Paint(blueBold).apply { textSize = 14.5f }),
            Triple("Eff. Days", effectiveText, Paint(boldDark).apply { textSize = 14.5f })
        )
        kpiCols.forEachIndexed { idx, (label, valStr, valPaint) ->
            val cx = stripLeft + colWidth * idx + 8f
            canvas.drawText(label, cx, y + 20f, mutedText)
            canvas.drawText(valStr, cx, y + 45f, valPaint)
        }

        y += 84f

        fun drawHistoryHeader(topY: Float): Float {
            canvas.drawRect(30f, topY - 16f, PAGE_WIDTH - 30f, topY + 8f, headerBg)
            canvas.drawText("Date", 36f, topY, boldDark)
            canvas.drawText("Status", 145f, topY, boldDark)
            canvas.drawText("OT Hrs", 275f, topY, boldDark)
            canvas.drawText("Advance", 350f, topY, boldDark)
            canvas.drawText("Note", 435f, topY, boldDark)
            return topY + 24f
        }

        y = drawHistoryHeader(y)
        if (report.records.isEmpty()) {
            canvas.drawText("No attendance records marked in this period.", 36f, y, bodyDark)
        } else {
            report.records.forEach { rec ->
                if (y > PAGE_HEIGHT - 72f) {
                    nextPage()
                    y = drawHistoryHeader(48f)
                }
                val statusPaint = when (rec.status) {
                    "PRESENT" -> greenBold
                    "HALF_DAY" -> amberBold
                    "ABSENT" -> redBold
                    "LEAVE" -> blueBold
                    else -> mutedText
                }
                canvas.drawText(rec.dateKey, 36f, y, bodyDark)
                canvas.drawText(StaffAttendanceUtils.statusDisplayLabel(rec.status), 145f, y, statusPaint)
                canvas.drawText(if (rec.overtimeHours > 0) "${formatNumber(rec.overtimeHours)}h" else "-", 275f, y, bodyDark)
                canvas.drawText(if (rec.advancePaid > 0) formatRupees(rec.advancePaid) else "-", 350f, y, bodyDark)
                canvas.drawText(rec.note.ifBlank { "-" }.take(18), 435f, y, bodyDark)

                y += 8f
                canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
                y += 18f
            }
        }

        y += 14f
        if (y > PAGE_HEIGHT - 68f) {
            nextPage()
            y = 48f
        }
        canvas.drawRect(30f, y, PAGE_WIDTH - 30f, y + 38f, darkInk)
        canvas.drawText(
            "Effective Working Days (P + 0.5×H): $effectiveText   •   Records: ${report.records.size}",
            42f,
            y + 24f,
            Paint(whiteTitle).apply { textSize = 13f }
        )

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun printOrShareStaffRangeAttendancePdf(
        context: Context,
        report: StaffRangeAttendanceReport,
        shop: ShopSettingsEntity?
    ) {
        val dir = File(context.cacheDir, "attendance").apply { mkdirs() }
        val safeStaff = report.staff.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(25)
        val file = File(dir, "Aravalli_Attendance_${safeStaff}_${report.fromDateKey}_to_${report.toDateKey}.pdf")
        FileOutputStream(file).use {
            writeStaffRangeAttendancePdf(it, report, shop, context)
        }
        val title = "ARAVALLI XSALE - ${report.staff.name} (${report.fromDateKey} to ${report.toDateKey})"
        printPdfFile(context, file, title, title)
    }

    fun writeAluminiumCuttingPdf(
        outputStream: OutputStream,
        summary: AluminiumCuttingSummary,
        costs: AluminiumCostBreakdown?,
        showCostSection: Boolean,
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.rgb(10, 38, 71); isAntiAlias = true }
        val sectionBg = Paint().apply { color = Color.rgb(243, 244, 246); isAntiAlias = true }
        val creamBg = Paint().apply { color = Color.rgb(250, 247, 242); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(220, 224, 230); strokeWidth = 1f }

        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 19f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(218, 228, 240); textSize = 11.4f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(55, 65, 81); textSize = 11.2f; isAntiAlias = true }
        val redBold = Paint(boldDark).apply { color = Color.rgb(220, 38, 38) }
        val amberBold = Paint(boldDark).apply { color = Color.rgb(180, 83, 9) }
        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightRedBold = Paint(redBold).apply { textAlign = Paint.Align.RIGHT }

        fun nextPage() {
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
        }

        val shopTitle = shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE"
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 98f, navyPaint)
        val aluTextX = drawBrandHeaderLogo(context, canvas, headerHeight = 98f, defaultTextX = 30f, leftX = 24f, logoSize = 54f)
        canvas.drawText(shopTitle, aluTextX, 34f, whiteTitle)
        canvas.drawText("Shyam Arcade, 14, Meghraj Rd, Modasa, Gujarat 383315", aluTextX, 55f, whiteSub)
        canvas.drawText("Aluminium & Domal Cutting List • ${formatDate(System.currentTimeMillis())}", aluTextX, 77f, whiteSub)

        var y = 120f

        // Section 1: Windows List (with Sq.Ft column)
        canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 8f, sectionBg)
        canvas.drawText("#", 36f, y, boldDark)
        canvas.drawText("Series", 58f, y, boldDark)
        canvas.drawText("Window Type", 125f, y, boldDark)
        canvas.drawText("Size (Inch)", 280f, y, boldDark)
        canvas.drawText("Sq.Ft", 415f, y, boldDark)
        canvas.drawText("Qty", PAGE_WIDTH - 36f, y, rightBold)
        y += 24f

        summary.windows.forEachIndexed { idx, win ->
            if (y > PAGE_HEIGHT - 84f) {
                nextPage()
                y = 48f
            }
            val seriesPaint = if (win.series == AluminiumSeries.DOMAL) amberBold else boldDark
            canvas.drawText("${idx + 1}", 36f, y, bodyDark)
            canvas.drawText(win.series.displayName, 58f, y, seriesPaint)
            canvas.drawText(win.type.displayName.take(18), 125f, y, bodyDark)
            canvas.drawText("${AluminiumDomalCalculator.formatDim(win.widthIn)}\" × ${AluminiumDomalCalculator.formatDim(win.heightIn)}\"", 280f, y, bodyDark)
            canvas.drawText(String.format(java.util.Locale.US, "%.2f", win.totalSqFt), 415f, y, redBold)
            canvas.drawText("${win.qty}", PAGE_WIDTH - 36f, y, rightRedBold)
            y += 8f
            canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
            y += 18f
        }
        canvas.drawText(
            "Total Window Area: ${String.format(java.util.Locale.US, "%.2f", summary.totalWindowSqFt)} Sq.Ft (${summary.windows.sumOf { it.qty }} pcs)",
            36f,
            y + 4f,
            redBold
        )
        y += 24f

        // Section 2: Total Mal Ki Parchi (Pipe + Wastage)
        if (y > PAGE_HEIGHT - 170f) {
            nextPage()
            y = 48f
        }
        canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 8f, creamBg)
        canvas.drawText("TOTAL MAL KI PARCHI (12 / 16 Ft Pipe)", 36f, y, boldDark)
        canvas.drawText("Wt: ${String.format(java.util.Locale.US, "%.2f", summary.grandPipeWeightKg)} Kg", PAGE_WIDTH - 36f, y, rightBold)
        y += 26f

        summary.seriesSummaries.forEach { sSummary ->
            if (y > PAGE_HEIGHT - 96f) {
                nextPage()
                y = 48f
            }
            val sPaint = if (sSummary.series == AluminiumSeries.DOMAL) amberBold else boldDark
            canvas.drawText(
                "${sSummary.series.displayName} (~${sSummary.series.kgPerFt} kg/ft) • Wt: ${String.format(java.util.Locale.US, "%.2f", sSummary.totalWeightKg)} Kg • Waste: ${String.format(java.util.Locale.US, "%.1f", sSummary.totalWasteFt)} Ft",
                36f,
                y,
                sPaint
            )
            y += 21f

            listOfNotNull(sSummary.outerFramePlan, sSummary.shutterPipePlan).forEach { plan ->
                canvas.drawText("• ${plan.partName}", 44f, y, bodyDark)
                canvas.drawText(plan.redSummary, 200f, y, redBold)
                canvas.drawText(
                    "Wt ${String.format(java.util.Locale.US, "%.2f", plan.totalWeightKg)} Kg • W ${String.format(java.util.Locale.US, "%.1f", plan.wasteFt)} Ft",
                    PAGE_WIDTH - 36f,
                    y,
                    Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
                )
                y += 19f
            }
            y += 6f
        }

        canvas.drawLine(30f, y, PAGE_WIDTH - 30f, y, borderPaint)
        y += 21f
        canvas.drawText(
            "Total Wastage: ${String.format(java.util.Locale.US, "%.1f", summary.grandWasteFt)} Ft (${String.format(java.util.Locale.US, "%.2f", summary.grandWasteWeightKg)} Kg)",
            36f,
            y,
            redBold
        )
        y += 28f

        // Section 3: Glass Cutting Sizes & Accessories
        if (y > PAGE_HEIGHT - 150f) {
            nextPage()
            y = 48f
        }
        canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 8f, sectionBg)
        canvas.drawText("GLASS CUTTING & ACCESSORIES", 36f, y, boldDark)
        canvas.drawText("${String.format(java.util.Locale.US, "%.2f", summary.totalGlassSqFt)} SqFt (${summary.totalGlassPcs} pcs)", PAGE_WIDTH - 36f, y, rightRedBold)
        y += 24f

        summary.glassCuts.forEach { g ->
            if (y > PAGE_HEIGHT - 76f) {
                nextPage()
                y = 48f
            }
            canvas.drawText("• ${g.windowLabel}".take(30), 36f, y, bodyDark)
            canvas.drawText(
                "${AluminiumDomalCalculator.formatDim(g.widthIn)}\" × ${AluminiumDomalCalculator.formatDim(g.heightIn)}\" (${g.pieceCount} pcs)",
                275f,
                y,
                redBold
            )
            canvas.drawText(
                "${String.format(java.util.Locale.US, "%.2f", g.totalSqFt)} SqFt",
                PAGE_WIDTH - 36f,
                y,
                Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT }
            )
            y += 19f
        }

        y += 8f
        canvas.drawText(
            "Rubber: ${summary.totalRubberFt.toInt()} Ft • Wool: ${summary.totalWoolFt.toInt()} Ft • Rollers: ${summary.totalRollers} • Locks: ${summary.totalLocks}",
            36f,
            y,
            boldDark
        )
        y += 28f

        // Section 4: Cost Estimate (if open / entered)
        if (showCostSection && costs != null && (costs.totalEstimate > 0.0 || costs.wasteCost > 0.0)) {
            if (y > PAGE_HEIGHT - 135f) {
                nextPage()
                y = 48f
            }
            canvas.drawRect(30f, y - 16f, PAGE_WIDTH - 30f, y + 8f, creamBg)
            canvas.drawText("COST ESTIMATE SUMMARY", 36f, y, boldDark)
            canvas.drawText(formatRupees(costs.totalEstimate), PAGE_WIDTH - 36f, y, rightBold)
            y += 24f

            val costLines = listOf(
                "Pipe Cost" to costs.pipeCost,
                "Waste Value (in pipe)" to costs.wasteCost,
                "Glass Cost" to costs.glassCost,
                "Rollers Cost" to costs.rollersCost,
                "Locks Cost" to costs.locksCost,
                "Rubber Cost" to costs.rubberCost,
                "Wool Cost" to costs.woolCost
            ).filter { it.second > 0.0 }

            costLines.forEach { (label, amt) ->
                canvas.drawText(label, 36f, y, bodyDark)
                canvas.drawText(formatRupees(amt), PAGE_WIDTH - 36f, y, Paint(bodyDark).apply { textAlign = Paint.Align.RIGHT })
                y += 19f
            }

            y += 8f
            canvas.drawRect(30f, y, PAGE_WIDTH - 30f, y + 38f, navyPaint)
            canvas.drawText("TOTAL ESTIMATE", 42f, y + 24f, Paint(whiteTitle).apply { textSize = 14f })
            canvas.drawText(formatRupees(costs.totalEstimate), PAGE_WIDTH - 42f, y + 24f, Paint(whiteTitle).apply { textSize = 15.5f; textAlign = Paint.Align.RIGHT })
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun printOrShareAluminiumCuttingPdf(
        context: Context,
        summary: AluminiumCuttingSummary,
        costs: AluminiumCostBreakdown?,
        showCostSection: Boolean,
        shop: ShopSettingsEntity?
    ) {
        val dir = File(context.cacheDir, "measurements").apply { mkdirs() }
        val file = File(dir, "Aravalli_Aluminium_Domal_Cutting_List.pdf")
        FileOutputStream(file).use {
            writeAluminiumCuttingPdf(it, summary, costs, showCostSection, shop, context)
        }
        val title = "ARAVALLI STEEL PVC FURNITURE - Aluminium & Domal List"
        printPdfFile(context, file, title, title)
    }

    fun shareAluminiumCuttingWhatsApp(
        context: Context,
        summary: AluminiumCuttingSummary,
        costs: AluminiumCostBreakdown?,
        showCostSection: Boolean,
        shop: ShopSettingsEntity? = null
    ) {
        val dir = File(context.cacheDir, "measurements").apply { mkdirs() }
        val file = File(dir, "Aravalli_Aluminium_Domal_Cutting_List.pdf")
        FileOutputStream(file).use {
            writeAluminiumCuttingPdf(it, summary, costs, showCostSection, shop, context)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val title = "Aluminium & Domal List (Mal Ki Parchi)"
        val messageText = AluminiumDomalCalculator.formatWhatsAppOrderText(summary, costs, showCostSection)

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, messageText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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
            context.startActivity(Intent.createChooser(baseIntent, title))
        }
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
        shop: ShopSettingsEntity?,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas
        val navyPaint = Paint().apply { color = Color.rgb(15, 41, 66); isAntiAlias = true }
        val whiteTitle = Paint().apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val whiteSub = Paint().apply { color = Color.rgb(220, 232, 245); textSize = 13.5f; isAntiAlias = true }
        val boldDark = Paint().apply { color = Color.rgb(19, 29, 39); textSize = 15f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyDark = Paint().apply { color = Color.rgb(45, 58, 71); textSize = 14f; isAntiAlias = true }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 110f, navyPaint)
        val legacyRepX = drawBrandHeaderLogo(context, canvas, headerHeight = 110f, defaultTextX = 36f, leftX = 28f, logoSize = 60f)
        canvas.drawText(shop?.shopName?.ifBlank { "ARAVALLI STEEL PVC FURNITURE" }?.uppercase() ?: "ARAVALLI STEEL PVC FURNITURE", legacyRepX, 46f, whiteTitle)
        canvas.drawText("$reportTitle — $periodLabel", legacyRepX, 76f, whiteSub)

        var y = 158f
        listOf(
            "Bills Generated: $billsCount",
            "Total Sales Billed: ${formatRupees(totalSales)}",
            "Total Cash/UPI Received: ${formatRupees(totalReceived)}",
            "Total Purchases & Expenses: ${formatRupees(totalExpenses)}",
            "Net Cashflow (Received - Expenses): ${formatRupees(netCashflow)}"
        ).forEachIndexed { idx, line ->
            canvas.drawText(line, 36f, y, if (idx == 4) boldDark else bodyDark)
            y += 36f
        }
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun shareSaleInvoicePdf(context: Context, sale: SaleEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Invoice_${safeName}.pdf")
        FileOutputStream(file).use { writeSaleInvoicePdf(it, sale, shop, context) }
        SilentReminderManager.markSalePdfShared(context, sale.id)
        sharePdfFile(context, file, "Invoice ${sale.invoiceNumber} - ${sale.customerName}")
    }

    fun shareEstimatePdf(context: Context, estimate: InteriorEstimateEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = estimate.estimateNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Estimate_${safeName}.pdf")
        FileOutputStream(file).use { writeEstimatePdf(it, estimate, shop, context) }
        sharePdfFile(context, file, "Estimate ${estimate.estimateNumber} - ${estimate.customerName}")
    }

    fun printPvcEstimateBill(context: Context, estimate: InteriorEstimateEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = estimate.estimateNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "PVC_Bill_${safeName}.pdf")
        FileOutputStream(file).use { writeEstimatePdf(it, estimate, shop, context) }
        printPdfFile(
            context = context,
            file = file,
            jobName = "PVC Bill - ${estimate.customerName}",
            fallbackShareTitle = "PVC Bill ${estimate.estimateNumber} - ${estimate.customerName}"
        )
    }

    private fun printPdfFile(
        context: Context,
        file: File,
        jobName: String,
        fallbackShareTitle: String
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager != null) {
            try {
                val adapter = object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes?,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback?,
                        extras: Bundle?
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback?.onLayoutCancelled()
                            return
                        }
                        val info = PrintDocumentInfo.Builder(file.name)
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                            .build()
                        callback?.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>?,
                        destination: ParcelFileDescriptor?,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback?
                    ) {
                        if (destination == null) {
                            callback?.onWriteFailed("No output descriptor")
                            return
                        }
                        try {
                            FileInputStream(file).use { input ->
                                FileOutputStream(destination.fileDescriptor).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            if (cancellationSignal?.isCanceled == true) {
                                callback?.onWriteCancelled()
                            } else {
                                callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                            }
                        } catch (e: Exception) {
                            callback?.onWriteFailed(e.localizedMessage ?: "Print write error")
                        }
                    }
                }
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
                return
            } catch (_: Exception) {
                // Fallback to share chooser if PrintManager is unavailable
            }
        }
        sharePdfFile(context, file, fallbackShareTitle)
    }

    fun sharePvcWhatsAppBill(context: Context, phoneRaw: String, message: String) {
        val waUrl = PvcEstimateCodec.buildWhatsAppUrl(phoneRaw, message)
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Bill via WhatsApp"))
        }
    }

    fun shareMeasurementPdf(context: Context, measurement: MeasurementEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "Bill_${measurement.id}.pdf")
        FileOutputStream(file).use { writeMeasurementPdf(it, measurement, shop, context) }
        sharePdfFile(context, file, "Steel Measurement Bill - ${measurement.customerName}")
    }

    fun shareMeasurementWhatsAppPdf(context: Context, measurement: MeasurementEntity, shop: ShopSettingsEntity?) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "Bill_${measurement.id}.pdf")
        FileOutputStream(file).use { writeMeasurementPdf(it, measurement, shop, context) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val digits = measurement.customerPhone.filter { it.isDigit() }
        val waNumber = if (digits.length >= 10) "91${digits.takeLast(10)}" else null
        val title = "Steel Measurement Bill - ${measurement.customerName}"
        val messageText = "Aravalli Steel & PVC Furniture • Steel Measurement Bill for ${measurement.customerName} (${formatRupees(measurement.totalAmount)})"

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
            writeReportPdf(it, reportTitle, periodLabel, totalSales, totalReceived, totalExpenses, netCashflow, billsCount, shop, context)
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
