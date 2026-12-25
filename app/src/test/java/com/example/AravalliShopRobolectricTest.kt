package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.ShopRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AravalliShopRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: AravalliDatabase
    private lateinit var repository: ShopRepository
    private val testUid = "uid_modasa_owner_1"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AravalliDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ShopRepository(context, database, syncManager = null)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `offline customer sale billing computes GST and creates single deterministic payment`() = runTest {
        val customer = CustomerEntity(
            id = "cust_patel_1",
            userId = testUid,
            name = "Ramesh Patel",
            phone = "9825011223",
            address = "Modasa, Gujarat",
            openingBalance = 2000.0
        )
        repository.saveCustomer(customer)

        val sale = SaleEntity(
            id = "sale_ax_1001",
            userId = testUid,
            invoiceNumber = "AX-1001",
            customerId = customer.id,
            customerName = customer.name,
            customerPhone = customer.phone,
            items = listOf(
                SaleLineItem("PVC Modular Kitchen", 40.0, "Sq.Ft", 1000.0, 40000.0),
                SaleLineItem("SS 304 Basket Set", 1.0, "Set", 5000.0, 5000.0)
            ),
            discount = 5000.0,
            gstPercent = 18.0,
            paidAmount = 20000.0,
            paymentMode = "UPI"
        )
        // Save twice to verify zero duplicates
        repository.saveSale(sale)
        repository.saveSale(sale)

        val savedSales = repository.observeSales(testUid).first()
        assertEquals(1, savedSales.size)
        val stored = savedSales.first()
        // Subtotal = 45000, Discount = 5000 -> Taxable = 40000, GST 18% = 7200 -> Total = 47200, Paid = 20000 -> Due = 27200
        assertEquals(45000.0, stored.subtotal, 0.01)
        assertEquals(7200.0, stored.gstAmount, 0.01)
        assertEquals(47200.0, stored.totalAmount, 0.01)
        assertEquals(27200.0, stored.dueAmount, 0.01)

        val payments = repository.observePayments(testUid).first()
        assertEquals(1, payments.size)
        assertEquals("pay_init_sale_ax_1001", payments.first().id)
        assertEquals(20000.0, payments.first().amount, 0.01)
    }

    @Test
    fun `steel railing and aluminium balcony measurement formulas calculate accurately`() = runTest {
        repository.saveMeasurement(
            MeasurementEntity(
                id = "msr_steel_1",
                userId = testUid,
                category = "STEEL_RAILING",
                customerName = "Mahesh Shah",
                lengthFt = 25.0,
                heightFt = 3.0,
                quantity = 2,
                rate = 900.0,
                extraCharges = 1500.0
            )
        )
        repository.saveMeasurement(
            MeasurementEntity(
                id = "msr_balcony_1",
                userId = testUid,
                category = "ALUMINIUM_GLASS_BALCONY",
                customerName = "Suresh Parmar",
                lengthFt = 12.0,
                heightFt = 8.0,
                quantity = 1,
                rate = 550.0,
                extraCharges = 2000.0
            )
        )

        val list = repository.observeMeasurements(testUid).first()
        val steel = list.first { it.id == "msr_steel_1" }
        val balcony = list.first { it.id == "msr_balcony_1" }

        // Steel Railing: 25 * 2 = 50 Rft * 900 + 1500 = 46500
        assertEquals(50.0, steel.totalAreaOrRft, 0.01)
        assertEquals(46500.0, steel.totalAmount, 0.01)

        // Aluminium Balcony: 12 * 8 * 1 = 96 Sq.Ft * 550 + 2000 = 54800
        assertEquals(96.0, balcony.totalAreaOrRft, 0.01)
        assertEquals(54800.0, balcony.totalAmount, 0.01)
    }

    @Test
    fun `steel measurement popup categories and extra charges persist accurately`() = runTest {
        val grillSqFt = (12.0 / 12.0) * (36.0 / 12.0) // 3.00 Sq Ft
        val items = listOf(
            com.example.util.MeasurementBillItem(
                categoryOption = com.example.util.MeasurementCategoryOption.GRILL_GARRILL,
                categoryLabel = "Grill / Garrill",
                unitMode = com.example.util.MeasurementUnitMode.SQ_FT,
                primaryInput = 12.0,
                secondaryInput = 36.0,
                measuredQty = grillSqFt,
                rate = 400.0,
                total = grillSqFt * 400.0 // 1200.0
            ),
            com.example.util.MeasurementBillItem(
                categoryOption = com.example.util.MeasurementCategoryOption.STEEL_FURNITURE,
                categoryLabel = "Custom Steel Rack",
                unitMode = com.example.util.MeasurementUnitMode.QTY,
                primaryInput = 4.0,
                secondaryInput = 0.0,
                measuredQty = 4.0,
                rate = 1500.0,
                total = 6000.0
            ),
            com.example.util.MeasurementBillItem(
                categoryOption = com.example.util.MeasurementCategoryOption.DOORS,
                categoryLabel = "Doors",
                unitMode = com.example.util.MeasurementUnitMode.WEIGHT_KG,
                primaryInput = 80.0,
                secondaryInput = 0.0,
                measuredQty = 80.0,
                rate = 250.0,
                total = 20000.0
            )
        )
        val encodedNotes = com.example.util.MeasurementMetadata.encodeBillNotes(
            customCategory = "Custom Steel Rack",
            fitting = 500.0,
            labour = 700.0,
            transport = 300.0,
            other = 100.0,
            items = items
        )
        val multiBill = MeasurementEntity(
            id = "msr_multi_bill_1",
            userId = testUid,
            category = "STEEL_RAILING",
            customerName = "Bharatbhai",
            customerPhone = "9825012345",
            siteLocation = com.example.util.MeasurementMetadata.combineSiteLocation("GIDC Plot 4", "Himatnagar"),
            materialSpec = com.example.util.MeasurementMetadata.buildBillMaterialSpec(items),
            lengthFt = 1.0,
            heightFt = 3.0,
            quantity = items.size,
            totalAreaOrRft = items.sumOf { it.measuredQty },
            rate = 0.0,
            extraCharges = 1600.0,
            notes = encodedNotes
        )

        repository.saveMeasurement(multiBill)

        val saved = repository.observeMeasurements(testUid).first().first { it.id == "msr_multi_bill_1" }
        // Items = 1200 + 6000 + 20000 = 27200; Charges = 500 + 700 + 300 + 100 = 1600 -> Total = 28800
        assertEquals(28800.0, saved.totalAmount, 0.01)

        val parsed = com.example.util.MeasurementMetadata.parse(saved)
        assertEquals(3, parsed.items.size)
        assertEquals(3.0, parsed.items[0].measuredQty, 0.01)
        assertEquals("Custom Steel Rack", parsed.items[1].categoryLabel)
        assertEquals("Himatnagar", parsed.cityArea)
        assertEquals(500.0, parsed.fittingCharge, 0.01)
        assertEquals(700.0, parsed.labourCharge, 0.01)
        assertEquals(300.0, parsed.transportCharge, 0.01)
        assertEquals(100.0, parsed.otherCharge, 0.01)

        val spec = com.example.util.MeasurementMetadata.buildBillMaterialSpec(parsed.items)
        assertTrue(spec.contains("3 Items"))
        val dimLine = com.example.util.MeasurementMetadata.formatDimensionLine(saved, parsed)
        assertTrue(dimLine.contains("Grill / Garrill"))
        assertTrue(dimLine.contains("Custom Steel Rack"))
        assertTrue(dimLine.contains("Doors"))
    }

    @Test
    fun `staff attendance deterministic upsert prevents duplicate entries for same day`() = runTest {
        val staff = StaffEntity(id = "stf_1", userId = testUid, name = "Vikram Fitter", dailyWage = 700.0)
        repository.saveStaff(staff)

        repository.markAttendance(testUid, staff, "2026-05-10", "PRESENT", overtimeHours = 1.0, advancePaid = 0.0)
        repository.markAttendance(testUid, staff, "2026-05-10", "HALF_DAY", overtimeHours = 0.0, advancePaid = 200.0)

        val records = repository.observeAttendance(testUid).first()
        assertEquals(1, records.size)
        assertEquals("HALF_DAY", records.first().status)
        assertEquals(200.0, records.first().advancePaid, 0.01)
    }

    @Test
    fun `local json backup export and repeated restore produces zero duplicates`() = runTest {
        repository.ensureInitialDefaults(testUid, "Owner")
        repository.saveCustomer(CustomerEntity(id = "c1", userId = testUid, name = "Kiranbhai", phone = "9998887776"))
        repository.saveExpense(ExpenseEntity(id = "e1", userId = testUid, title = "PVC Sheets", entryType = "PURCHASE", amount = 18500.0))
        repository.saveCarpenterWork(
            CarpenterWorkEntity(
                id = "cw1",
                userId = testUid,
                carpenterName = "Raju Mistry",
                workDescription = "Kitchen Fitting",
                workType = "SQFT",
                quantityOrSqft = 60.0,
                rate = 150.0
            )
        )

        val backupJson = repository.exportBackupJson(testUid)
        assertTrue(backupJson.contains("Kiranbhai"))
        assertTrue(backupJson.contains("PVC Sheets"))

        // Import twice on the same database -> must remain strictly deduplicated
        val r1 = repository.importBackupJson(testUid, backupJson)
        val r2 = repository.importBackupJson(testUid, backupJson)
        assertTrue(r1.isSuccess)
        assertTrue(r2.isSuccess)

        assertEquals(1, repository.observeCustomers(testUid).first().size)
        assertEquals(1, repository.observeExpenses(testUid).first().size)
        assertEquals(1, repository.observeCarpenterWorks(testUid).first().size)
        assertEquals(6, repository.observeCatalog(testUid).first().size)
    }

    @Test
    fun `interior estimate saves cleanly and Indian rupee formatting is accurate`() = runTest {
        val estimate = InteriorEstimateEntity(
            id = "est_501",
            userId = testUid,
            estimateNumber = "EST-501",
            customerName = "Hitesh Desai",
            customerPhone = "9876543210",
            projectType = "MODULAR_KITCHEN",
            layoutType = "L-Shape",
            items = listOf(
                EstimateLineItem("Base Units", 40.0, 950.0, 38000.0),
                EstimateLineItem("Wall Units", 25.0, 850.0, 21250.0)
            ),
            subtotal = 59250.0,
            discount = 1250.0,
            gstPercent = 18.0,
            totalAmount = 68440.0
        )
        repository.saveEstimate(estimate)
        val saved = repository.observeEstimates(testUid).first()
        assertEquals(1, saved.size)
        assertEquals("EST-501", saved.first().estimateNumber)
        assertEquals(68440.0, saved.first().totalAmount, 0.01)

        val formatted = com.example.util.formatRupees(125000.0)
        assertTrue("Expected rupee symbol in $formatted", formatted.contains("₹") || formatted.contains("1,25,000"))
    }

    @Test
    fun `pvc measurement pop sheet packing nag mode and estimate persistence work accurately`() = runTest {
        assertEquals(15, com.example.util.PvcCategory.entries.size)
        assertTrue(com.example.util.PvcCategory.BASKET.isNagMode)
        assertTrue(com.example.util.PvcCategory.DROVAR.isNagMode)
        assertFalse(com.example.util.PvcCategory.MODULAR_KITCHEN.isNagMode)

        // Box mode: 30" H x 36" W x 22" D, 1 Shelf, Qty 1 -> Area = (30*36)/144 = 7.5 SqFt
        // Doors: 36" > 25" splits into 2 doors (18" x 30") -> fits 2 per 22x78 sheet => 1 door sheet
        // Box pieces: 2*(30x22) + 3*(36x22) => fits into 2 sheets of 22x96
        val kitchenBox = com.example.util.PvcBillItem(
            category = com.example.util.PvcCategory.MODULAR_KITCHEN,
            isBoxMode = true,
            heightIn = 30.0,
            widthIn = 36.0,
            depthIn = 22.0,
            shelves = 1,
            qty = 1,
            rate = 1200.0,
            note = "Sink unit"
        )
        assertEquals(7.5, kitchenBox.areaSqFt, 0.01)
        assertEquals(1, kitchenBox.doorSheets)
        assertEquals(2, kitchenBox.boxSheets)
        assertEquals(9000.0, kitchenBox.totalAmount, 0.01)

        val basketNag = com.example.util.PvcBillItem(
            category = com.example.util.PvcCategory.BASKET,
            isBoxMode = false,
            heightIn = 0.0,
            widthIn = 0.0,
            depthIn = 0.0,
            shelves = 0,
            qty = 4,
            rate = 1500.0,
            note = "SS 304 cutlery"
        )
        assertEquals(6000.0, basketNag.totalAmount, 0.01)

        val entity = com.example.util.PvcEstimateCodec.buildEntity(
            existing = null,
            estimateNumber = "EST-502",
            partyName = "Ketan Patel",
            partyPhone = "9825098250",
            partyAddress = "Shyam Arcade, Modasa",
            items = listOf(kitchenBox, basketNag)
        ).copy(userId = testUid)
        repository.saveEstimate(entity)

        val saved = repository.observeEstimates(testUid).first().first { it.estimateNumber == "EST-502" }
        assertEquals(15000.0, saved.totalAmount, 0.01)
        assertEquals(0.0, saved.gstPercent, 0.01)

        val parsed = com.example.util.PvcEstimateCodec.parseEstimate(saved)
        assertTrue(parsed.isPvcPop)
        assertEquals("Shyam Arcade, Modasa", parsed.partyAddress)
        assertEquals(2, parsed.items.size)
        assertEquals("Sink unit", parsed.items[0].note)
        assertEquals(4, parsed.items[1].qty)

        val waText = com.example.util.PvcEstimateCodec.formatWhatsAppBillText(
            partyName = parsed.partyName,
            partyPhone = parsed.partyPhone,
            partyAddress = parsed.partyAddress,
            items = parsed.items
        )
        val waUrl = com.example.util.PvcEstimateCodec.buildWhatsAppUrl("9825098250", waText)
        assertTrue(waUrl.startsWith("https://wa.me/919825098250?text="))
    }

    @Test
    fun `daily and monthly report filters group sales and shift full month ranges cleanly`() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.DECEMBER, 18, 14, 30, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val dec18 = cal.timeInMillis

        cal.set(2026, java.util.Calendar.DECEMBER, 5, 10, 0, 0)
        val dec05 = cal.timeInMillis

        cal.set(2026, java.util.Calendar.NOVEMBER, 28, 16, 0, 0)
        val nov28 = cal.timeInMillis

        val s1 = SaleEntity(
            id = "sale_dec18_a",
            userId = testUid,
            invoiceNumber = "AX-2001",
            customerName = "Rameshbhai",
            items = listOf(SaleLineItem("Steel Railing", 10.0, "Rft", 900.0, 9000.0)),
            totalAmount = 9000.0,
            saleDateMillis = dec18
        )
        val s2 = SaleEntity(
            id = "sale_dec05",
            userId = testUid,
            invoiceNumber = "AX-2000",
            customerName = "Maheshbhai",
            items = listOf(SaleLineItem("PVC Door", 2.0, "Pcs", 4500.0, 9000.0)),
            totalAmount = 9000.0,
            saleDateMillis = dec05
        )
        val s3 = SaleEntity(
            id = "sale_nov28",
            userId = testUid,
            invoiceNumber = "AX-1999",
            customerName = "Sureshbhai",
            items = listOf(SaleLineItem("Grill", 20.0, "SqFt", 350.0, 7000.0)),
            totalAmount = 7000.0,
            saleDateMillis = nov28
        )
        val allSales = listOf(s1, s2, s3)

        val pDec18 = PaymentEntity(id = "pay_1", userId = testUid, type = "RECEIVED", amount = 5000.0, dateMillis = dec18)
        val pNov28 = PaymentEntity(id = "pay_2", userId = testUid, type = "RECEIVED", amount = 3000.0, dateMillis = nov28)
        val eDec18 = ExpenseEntity(id = "exp_1", userId = testUid, title = "Welding Rod", amount = 1200.0, dateMillis = dec18)
        val eDec05 = ExpenseEntity(id = "exp_2", userId = testUid, title = "Freight", amount = 800.0, dateMillis = dec05)

        // Daily filtering
        val dailySales = com.example.util.ReportPeriodUtils.filterSalesForDaily(allSales, dec18)
        assertEquals(1, dailySales.size)
        assertEquals("AX-2001", dailySales.first().invoiceNumber)
        assertEquals(5000.0, com.example.util.ReportPeriodUtils.filterReceivedForDaily(listOf(pDec18, pNov28), dec18).sumOf { it.amount }, 0.01)
        assertEquals(1200.0, com.example.util.ReportPeriodUtils.filterExpensesForDaily(listOf(eDec18, eDec05), dec18).sumOf { it.amount }, 0.01)

        // Monthly range (Dec 1..Dec 31 2026) and shift back to Nov 1..Nov 30 2026
        val (decFrom, decTo) = com.example.util.ReportPeriodUtils.currentMonthRange(dec18)
        val decSales = com.example.util.ReportPeriodUtils.filterSalesForRange(allSales, decFrom, decTo)
        assertEquals(2, decSales.size)
        assertEquals("AX-2000", decSales.first().invoiceNumber)
        assertEquals("AX-2001", decSales.last().invoiceNumber)

        val (novFrom, novTo) = com.example.util.ReportPeriodUtils.shiftFullMonthRange(decFrom, -1)
        val novSales = com.example.util.ReportPeriodUtils.filterSalesForRange(allSales, novFrom, novTo)
        assertEquals(1, novSales.size)
        assertEquals("AX-1999", novSales.first().invoiceNumber)

        // Date-wise grouping
        val grouped = com.example.util.ReportPeriodUtils.groupSalesByDate(decSales)
        assertEquals(2, grouped.size)
        assertEquals(9000.0, grouped[0].dayTotalSale, 0.01)
        assertEquals(9000.0, grouped[1].dayTotalSale, 0.01)

        // DatePicker UTC <-> local round-trip preserves exact calendar day
        val utcMillis = com.example.util.ReportPeriodUtils.localDayToUtcDatePickerMillis(dec18)
        val roundTripped = com.example.util.ReportPeriodUtils.utcDatePickerMillisToLocalDay(utcMillis)
        assertEquals(
            com.example.util.formatDateKey(dec18),
            com.example.util.formatDateKey(roundTripped)
        )
    }

    @Test
    fun `staff attendance summary leave tracking and 4-month range calculations are accurate`() = runTest {
        val st1 = StaffEntity(id = "stf_p", userId = testUid, name = "Raju", dailyWage = 800.0)
        val st2 = StaffEntity(id = "stf_h", userId = testUid, name = "Sanjay", dailyWage = 700.0)
        val st3 = StaffEntity(id = "stf_a", userId = testUid, name = "Deepak", dailyWage = 600.0)
        val st4 = StaffEntity(id = "stf_l", userId = testUid, name = "Mahesh", dailyWage = 650.0)
        listOf(st1, st2, st3, st4).forEach { repository.saveStaff(it) }

        repository.markAttendance(testUid, st1, "2026-12-18", "PRESENT", overtimeHours = 1.5, advancePaid = 0.0)
        repository.markAttendance(testUid, st2, "2026-12-18", "HALF_DAY", overtimeHours = 0.0, advancePaid = 200.0)
        repository.markAttendance(testUid, st3, "2026-12-18", "ABSENT", overtimeHours = 0.0, advancePaid = 0.0)
        repository.markAttendance(testUid, st4, "2026-12-18", "LEAVE", overtimeHours = 0.0, advancePaid = 0.0)

        // Multi-month history for Raju across 4 months
        repository.markAttendance(testUid, st1, "2026-11-10", "HALF_DAY", overtimeHours = 0.0, advancePaid = 100.0)
        repository.markAttendance(testUid, st1, "2026-09-20", "LEAVE", overtimeHours = 0.0, advancePaid = 0.0)
        repository.markAttendance(testUid, st1, "2026-06-01", "PRESENT", overtimeHours = 0.0, advancePaid = 0.0) // outside 4 months

        val staffAll = repository.observeStaff(testUid).first()
        val attAll = repository.observeAttendance(testUid).first()

        val daySummary = com.example.util.StaffAttendanceUtils.summarizeDay(staffAll, attAll, "2026-12-18")
        assertEquals(1, daySummary.presentCount)
        assertEquals(1, daySummary.halfDayCount)
        assertEquals(1, daySummary.absentCount)
        assertEquals(1, daySummary.leaveCount)

        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 18, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val (from4m, to4m) = com.example.util.StaffAttendanceUtils.quickMonthRangeEndingAt(cal.timeInMillis, 4)
        val report = com.example.util.StaffAttendanceUtils.buildStaffRangeReport(st1, attAll, from4m, to4m)

        assertEquals(3, report.records.size)
        assertEquals(1, report.presentCount)
        assertEquals(1, report.halfDayCount)
        assertEquals(0, report.absentCount)
        assertEquals(1, report.leaveCount)
        assertEquals(1.5, report.effectiveWorkingDays, 0.01) // P + 0.5 * H
        assertEquals(100.0, report.totalAdvancePaid, 0.01)
    }

    @Test
    fun `aluminium and domal cutting list picks optimal 12ft or 16ft pipes calculates costs and avoids bars word`() {
        // 48" x 48" cuts fit 3x48=144" cleanly into 12 Ft (zero waste!) vs 16 Ft (1x48 leftover)
        val optimal12 = com.example.util.AluminiumDomalCalculator.optimizePipeLength(
            series = com.example.util.AluminiumSeries.REGULAR,
            partName = "Outer Frame",
            cutsInches = listOf(48.0, 48.0, 48.0)
        )
        assertNotNull(optimal12)
        assertEquals(12, optimal12!!.pipeLengthFt)
        assertEquals(1, optimal12.pieceCount)
        assertEquals(0.0, optimal12.wasteFt, 0.01)

        // 96" x 96" cuts fit 2x96=192" cleanly into 16 Ft (zero waste vs 12 Ft needing 2 pipes!)
        val optimal16 = com.example.util.AluminiumDomalCalculator.optimizePipeLength(
            series = com.example.util.AluminiumSeries.DOMAL,
            partName = "Outer Frame",
            cutsInches = listOf(96.0, 96.0)
        )
        assertNotNull(optimal16)
        assertEquals(16, optimal16!!.pipeLengthFt)
        assertEquals(1, optimal16.pieceCount)
        assertEquals(0.0, optimal16.wasteFt, 0.01)

        val entries = listOf(
            com.example.util.AluminiumWindowEntry(
                id = "w1",
                series = com.example.util.AluminiumSeries.REGULAR,
                type = com.example.util.AluminiumWindowType.TWO_TRACK_SLIDING,
                qty = 2,
                widthIn = 48.0,
                heightIn = 48.0
            ),
            com.example.util.AluminiumWindowEntry(
                id = "w2",
                series = com.example.util.AluminiumSeries.DOMAL,
                type = com.example.util.AluminiumWindowType.THREE_TRACK_SLIDING,
                qty = 1,
                widthIn = 72.0,
                heightIn = 60.0
            )
        )

        val summary = com.example.util.AluminiumDomalCalculator.calculate(entries)
        assertEquals(16.0, entries[0].unitSqFt, 0.01) // 48 * 48 / 144
        assertEquals(32.0, entries[0].totalSqFt, 0.01) // * 2 qty
        assertEquals(30.0, entries[1].totalSqFt, 0.01) // 72 * 60 / 144
        assertEquals(62.0, summary.totalWindowSqFt, 0.01)
        assertEquals(2, summary.seriesSummaries.size)
        assertEquals(7, summary.totalGlassPcs) // 2*2 + 3*1
        assertEquals(14, summary.totalRollers) // 2*4 + 1*6
        assertEquals(6, summary.totalLocks)    // 2*2 + 1*2
        assertTrue(summary.totalRubberFt > 0.0)
        assertTrue(summary.totalWoolFt > 0.0)
        assertTrue(summary.grandPipeWeightKg > 0.0)

        val costs = com.example.util.AluminiumDomalCalculator.calculateCosts(
            summary = summary,
            rates = com.example.util.AluminiumRatesInput(
                pipeRatePerKg = 320.0,
                glassRatePerSqFt = 85.0,
                rollerRatePerPc = 45.0,
                lockRatePerPc = 120.0,
                rubberRatePerFt = 8.0,
                woolRatePerFt = 6.0
            )
        )
        assertTrue(costs.pipeCost > 0.0)
        assertTrue(costs.totalEstimate > costs.pipeCost)

        val waText = com.example.util.AluminiumDomalCalculator.formatWhatsAppOrderText(summary, costs, showCosts = true)
        assertFalse("Must never contain word Bars", waText.contains("Bars", ignoreCase = true))
        assertTrue(waText.contains("Aravalli Steel PVC Furniture", ignoreCase = true))
        assertTrue(waText.contains("62.00 SqFt"))
        assertTrue(waText.contains("pcs"))
    }

    @Test
    fun `silent in-app reminders business profile defaults and 3-language support work accurately`() {
        val profile = com.example.reminders.BusinessProfile()
        assertEquals("Aravalli Steel & PVC Furniture", profile.shopName)
        assertEquals("Harish bhai Patel & Dinesh bhai Patel", profile.owners)
        assertEquals("Shyam Arcade, 14, Meghraj Road, Modasa, Gujarat 383315", profile.address)
        assertEquals("9574514191", profile.phone)
        assertEquals("https://aravallisteelpvc.free.nf", profile.website)

        val mgr = com.example.reminders.SilentReminderManager
        // Active window 09:00..20:00
        assertTrue(mgr.isWithinActiveHours(9 * 60, 9 * 60, 20 * 60))
        assertTrue(mgr.isWithinActiveHours(14 * 60 + 30, 9 * 60, 20 * 60))
        assertFalse(mgr.isWithinActiveHours(8 * 60 + 59, 9 * 60, 20 * 60))
        assertFalse(mgr.isWithinActiveHours(20 * 60 + 1, 9 * 60, 20 * 60))
        assertEquals("09:00", mgr.formatMinutesAsTime(9 * 60))
        assertEquals("20:00", mgr.formatMinutesAsTime(20 * 60))

        val settings = com.example.reminders.ReminderSettings(
            enabled = true,
            intervalMinutes = 60,
            startMinutesOfDay = 9 * 60,
            endMinutesOfDay = 20 * 60
        )
        val now = 10_000_000L
        assertTrue(mgr.shouldSurfaceReminderBanner(settings, 2, now, 12 * 60, snoozeUntilMillis = 0L, lastShownAtMillis = 0L))
        assertFalse(mgr.shouldSurfaceReminderBanner(settings, 2, now, 22 * 60, snoozeUntilMillis = 0L, lastShownAtMillis = 0L))
        assertFalse(mgr.shouldSurfaceReminderBanner(settings, 2, now, 12 * 60, snoozeUntilMillis = now + 60_000L, lastShownAtMillis = 0L))
        assertFalse(mgr.shouldSurfaceReminderBanner(settings, 2, now, 12 * 60, snoozeUntilMillis = 0L, lastShownAtMillis = now - 30 * 60_000L))
        assertTrue(mgr.shouldSurfaceReminderBanner(settings, 2, now, 12 * 60, snoozeUntilMillis = 0L, lastShownAtMillis = now - 61 * 60_000L))

        val cust = CustomerEntity(id = "c1", userId = testUid, name = "Rameshbhai")
        val balances = listOf(com.example.viewmodel.CustomerBalanceSummary(cust, 5000.0, 1000.0, 0.0, 4000.0))
        val msr = MeasurementEntity(id = "m1", userId = testUid, category = "ALUMINIUM_GLASS_BALCONY", customerName = "Ketan", siteLocation = "Modasa")
        val sale = SaleEntity(id = "s1", userId = testUid, invoiceNumber = "AX-101", customerName = "Dinesh", totalAmount = 2500.0)
        val sync = com.example.data.remote.SyncStatusUi(isOnline = true, isCloudEnabled = true, pendingCount = 2)

        val due = mgr.buildDueReminders(settings, balances, listOf(msr), listOf(sale), emptySet(), sync, emptySet())
        assertEquals(4, due.size)

        // Sharing PDF marks sale done from unshared list
        mgr.markSalePdfShared(context, "s1")
        val sharedIds = mgr.getSharedPdfSaleIds(context)
        assertTrue("s1" in sharedIds)
        val afterShare = mgr.buildDueReminders(settings, balances, listOf(msr), listOf(sale), sharedIds, sync, emptySet())
        assertEquals(3, afterShare.size)

        // Verify 3-language support (hi / en / gu)
        val hi = com.example.localization.menuStringsFor(com.example.localization.AppLanguage.HI)
        val en = com.example.localization.menuStringsFor(com.example.localization.AppLanguage.EN)
        val gu = com.example.localization.menuStringsFor(com.example.localization.AppLanguage.GU)
        assertNotEquals(hi.settingsHeader, en.settingsHeader)
        assertNotEquals(hi.settingsHeader, gu.settingsHeader)
        assertNotEquals(en.settingsHeader, gu.settingsHeader)
    }

    @Test
    fun `status bar reminders channel strict badge count 99 plus cap and full message work accurately`() {
        val helper = com.example.reminders.ReminderNotificationHelper
        val mgr = com.example.reminders.SilentReminderManager

        // 1. Dedicated channel exists with badge enabled
        helper.ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val channel = nm.getNotificationChannel(helper.CHANNEL_ID)
        assertNotNull("Expected aravalli_reminders notification channel", channel)
        assertEquals("aravalli_reminders", channel!!.id)
        assertTrue("Expected launcher badge enabled on channel", channel.canShowBadge())

        // 2. Badge formatting: hidden at 0, exact 1..99, capped at 99+ only when >= 100
        assertNull(mgr.badgeCountLabel(0))
        assertNull(mgr.badgeCountLabel(-3))
        assertEquals("1", mgr.badgeCountLabel(1))
        assertEquals("99", mgr.badgeCountLabel(99))
        assertEquals("99+", mgr.badgeCountLabel(100))
        assertEquals("99+", mgr.badgeCountLabel(250))

        // 3. Strict unread business count excludes unshared PDFs and sync errors
        val settings = com.example.reminders.ReminderSettings(enabled = true)
        val cust = CustomerEntity(id = "c_due_1", userId = testUid, name = "Harshadbhai Patel", address = "Modasa")
        val balances = listOf(com.example.viewmodel.CustomerBalanceSummary(cust, 15000.0, 2500.0, 0.0, 12500.0))
        val msr = MeasurementEntity(
            id = "m_due_1",
            userId = testUid,
            category = "ALUMINIUM_GLASS_BALCONY",
            customerName = "Ketanbhai Shah",
            materialSpec = "Domal Window & 12mm Toughened Glass",
            siteLocation = "Shyam Arcade, Modasa",
            totalAmount = 24000.0
        )
        val sale = SaleEntity(id = "s_unshared", userId = testUid, invoiceNumber = "AX-901", customerName = "Dineshbhai", totalAmount = 4500.0)
        val syncErr = com.example.data.remote.SyncStatusUi(isOnline = false, isCloudEnabled = true, lastError = "Firebase App Check token is invalid")

        val allItems = mgr.buildDueReminders(settings, balances, listOf(msr), listOf(sale), emptySet(), syncErr, emptySet())
        assertEquals(4, allItems.size)
        // Badge count MUST strictly equal 2 (1 due udhar + 1 pending site measurement)
        assertEquals(2, mgr.countUnreadBusinessReminders(allItems))

        // 4. Full-text BigTextStyle messages include customer name, amount, work type, and due date without "..." truncation
        val udharItem = allItems.first { it.category == com.example.reminders.ReminderCategory.UDHAR_DUE }
        assertTrue(udharItem.fullMessage.contains("Harshadbhai Patel"))
        assertTrue(udharItem.fullMessage.contains("12,500"))
        assertTrue(udharItem.fullMessage.contains("Work Type:"))
        assertTrue(udharItem.fullMessage.contains("Due Date:"))
        assertFalse(udharItem.fullMessage.contains("..."))

        val msrItem = allItems.first { it.category == com.example.reminders.ReminderCategory.PENDING_MEASUREMENTS }
        assertTrue(msrItem.fullMessage.contains("Ketanbhai Shah"))
        assertTrue(msrItem.fullMessage.contains("24,000"))
        assertTrue(msrItem.fullMessage.contains("Domal Window & 12mm Toughened Glass"))
        assertTrue(msrItem.fullMessage.contains("Due Date:"))
        assertFalse(msrItem.fullMessage.contains("..."))

        // 5. Launch intent round-trips target route cleanly
        val intent = helper.buildLaunchIntent(context, AppRoutes.KHATA)
        assertEquals(AppRoutes.KHATA, helper.extractTargetRoute(intent))
    }

    @Test
    fun `MainActivity launches cleanly without crashing`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }
}
