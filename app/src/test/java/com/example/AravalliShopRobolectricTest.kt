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
    fun `aluminium windows bill and charges persist accurately`() = runTest {
        val winItems = listOf(
            com.example.util.WindowBillItem(
                typeOption = com.example.util.WindowDoorTypeOption.SLIDING_WINDOW,
                windowLabel = "Sliding Window",
                widthInch = 36.0,
                heightInch = 48.0,
                qty = 2,
                ratePerSqFt = 450.0
            ),
            com.example.util.WindowBillItem(
                typeOption = com.example.util.WindowDoorTypeOption.BATHROOM_DOORS,
                windowLabel = "Frosted Bathroom Door",
                widthInch = 24.0,
                heightInch = 72.0,
                qty = 1,
                ratePerSqFt = 500.0
            )
        )
        // Item 1: (36/12)*(48/12) = 12 Sq.Ft * 2 = 24 Sq.Ft * 450 = 10800
        // Item 2: (24/12)*(72/12) = 12 Sq.Ft * 1 = 12 Sq.Ft * 500 = 6000
        // Items total = 16800; Charges = 400 + 600 + 250 + 0 = 1250 -> Grand Total = 18050
        assertEquals(12.0, winItems[0].singleSqFt, 0.01)
        assertEquals(24.0, winItems[0].totalSqFt, 0.01)
        assertEquals(10800.0, winItems[0].totalAmount, 0.01)
        assertEquals(12.0, winItems[1].singleSqFt, 0.01)
        assertEquals(6000.0, winItems[1].totalAmount, 0.01)

        val encodedNotes = com.example.util.WindowBillMetadata.encodeNotes(
            customType = "Frosted Bathroom Door",
            fitting = 400.0,
            labour = 600.0,
            transport = 250.0,
            other = 0.0,
            items = winItems
        )
        val winEntity = MeasurementEntity(
            id = "msr_win_bill_1",
            userId = testUid,
            category = "ALUMINIUM_GLASS_BALCONY",
            customerName = "Maheshbhai",
            customerPhone = "9876543210",
            siteLocation = com.example.util.MeasurementMetadata.combineSiteLocation("Station Road", "Himatnagar"),
            materialSpec = com.example.util.WindowBillMetadata.buildMaterialSpec(winItems),
            lengthFt = 3.0,
            heightFt = 4.0,
            quantity = 3,
            totalAreaOrRft = 36.0,
            rate = 0.0,
            extraCharges = 1250.0,
            notes = encodedNotes
        )

        repository.saveMeasurement(winEntity)

        val saved = repository.observeMeasurements(testUid).first().first { it.id == "msr_win_bill_1" }
        assertEquals(18050.0, saved.totalAmount, 0.01)

        val parsed = com.example.util.WindowBillMetadata.parse(saved)
        assertEquals(2, parsed.items.size)
        assertEquals("Sliding Window", parsed.items[0].windowLabel)
        assertEquals("Frosted Bathroom Door", parsed.items[1].windowLabel)
        assertEquals("Himatnagar", parsed.areaOrCity)
        assertEquals(400.0, parsed.fittingCharge, 0.01)
        assertEquals(600.0, parsed.labourCharge, 0.01)
        assertEquals(250.0, parsed.transportCharge, 0.01)
        assertEquals(0.0, parsed.otherCharge, 0.01)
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
    fun `MainActivity launches cleanly without crashing`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }
}
