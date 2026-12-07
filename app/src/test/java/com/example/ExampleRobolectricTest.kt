package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.InventoryPartEntity
import com.example.data.local.PermissionsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.repository.WorkshopRepository
import com.example.invoice.InvoicePdfGenerator
import com.example.model.OrderType
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.UserRole
import com.example.model.WorkshopPermission
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ورشة خبراء هونداي", appName)
  }

  @Test
  fun `watermark converter makes navy background transparent and preserves subtle emblem`() {
    val src = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(17, 39, 60)) // solid navy background
    // Bright orange accent pixels in the center representing the emblem
    for (x in 15..25) {
      for (y in 15..25) {
        src.setPixel(x, y, Color.rgb(232, 93, 4))
      }
    }

    val watermark = InvoicePdfGenerator.createSubtleWatermarkBitmap(src, 40)
    assertNotNull(watermark)
    // Corner and navy background should be completely transparent
    assertEquals(0, Color.alpha(watermark!!.getPixel(0, 0)))
    assertEquals(0, Color.alpha(watermark.getPixel(5, 5)))
    // Center emblem pixel should have subtle non-blocking opacity (<= 25/255)
    val centerAlpha = Color.alpha(watermark.getPixel(20, 20))
    assertTrue("Expected subtle alpha in 1..25, got $centerAlpha", centerAlpha in 1..25)

    // Verify deep navy-teal crest backdrop becomes transparent while silver emblem renders subtly
    val tealSrc = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
    tealSrc.eraseColor(Color.rgb(2, 24, 46))
    tealSrc.setPixel(20, 20, Color.rgb(230, 238, 245))
    val tealWatermark = InvoicePdfGenerator.createSubtleWatermarkBitmap(tealSrc, 40)
    assertNotNull(tealWatermark)
    assertEquals(0, Color.alpha(tealWatermark!!.getPixel(5, 5)))
    val silverAlpha = Color.alpha(tealWatermark.getPixel(20, 20))
    assertTrue("Expected silver emblem subtle alpha in 1..25, got $silverAlpha", silverAlpha in 1..25)
  }

  @Test
  fun `buildSharePdfIntent creates chooser without restricted wording`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val dummyPdf = File(exportsDir, "invoice_WO_1.pdf").apply { writeText("pdf") }
    val pdfUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dummyPdf)
    val intent = InvoicePdfGenerator.buildSharePdfIntent(
      context = context,
      pdfUri = pdfUri,
      orderCode = "WO-1",
      workshopName = "ورشة الإتقان"
    )
    assertEquals(Intent.ACTION_CHOOSER, intent.action)
    val inner = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
    assertNotNull(inner)
    val subject = inner?.getStringExtra(Intent.EXTRA_SUBJECT) ?: ""
    assertTrue(subject.contains("WO-1"))
    assertTrue(!subject.contains("احتراف"))
  }

  @Test
  fun `invoice pdf helpers multiply quantities and trigger continuation pages for 18+ items`() {
    val taskQty3 = RepairTaskItem(
      id = "task-2",
      title = "بواجي إيريديوم أصلية",
      cost = 45.0,
      isDone = true,
      quantity = 3
    )
    assertEquals(135.0, InvoicePdfGenerator.computeTaskRowTotal(taskQty3), 0.001)
    assertEquals("✓ بواجي إيريديوم أصلية (×3)", InvoicePdfGenerator.formatTaskRowTitle(taskQty3))

    // Simulate vertical cursor from first item start (around y=410) through 20 rows
    var y = 410f
    var pageTransitions = 0
    repeat(20) {
      if (InvoicePdfGenerator.shouldStartContinuationPage(y, reserveSummaryBox = false)) {
        pageTransitions++
        y = 90f
      }
      y += 20f
    }
    assertTrue("Expected at least 1 page continuation for 20 rows", pageTransitions >= 1)
    assertTrue(InvoicePdfGenerator.shouldStartContinuationPage(700f, reserveSummaryBox = true))
  }

  @Test
  fun `repository prevents duplicate catalog seeding and syncs stock on estimate conversion and delete`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)

      repo.seedHyundaiFordCatalogDefaults()
      val countAfterFirst = repo.activeInventoryParts.first().size
      val packagesAfterFirst = repo.activeServicePackages.first().size
      val techsAfterFirst = repo.activeTechnicians.first().size
      repo.seedHyundaiFordCatalogDefaults()
      assertEquals(countAfterFirst, repo.activeInventoryParts.first().size)
      assertEquals(packagesAfterFirst, repo.activeServicePackages.first().size)
      assertEquals(techsAfterFirst, repo.activeTechnicians.first().size)

      val testPart = InventoryPartEntity(
        syncUuid = "part-stock-test",
        partNumber = "TEST-500",
        name = "فلتر اختبار",
        brand = "Motorcraft",
        quantityOnHand = 10,
        minStockLevel = 2,
        costPrice = 20.0,
        sellingPrice = 40.0
      )
      repo.saveInventoryPart(testPart)

      val estimateId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "EST-500",
          orderType = OrderType.ESTIMATE,
          customerName = "ماجد",
          customerPhone = "0500001111",
          vehicleMakeModel = "فورد توروس",
          plateNumber = "س د 500",
          issueSummary = "تغيير فلتر"
        )
      )
      val savedEstimate = repo.activeRepairOrders.first().first { it.id == estimateId }
      repo.addInventoryPartTaskToOrder(savedEstimate, testPart, quantity = 3)

      // Stock remains 10 while order is still an ESTIMATE
      assertEquals(10, db.inventoryPartDao().findByPartNumber("TEST-500")?.quantityOnHand)

      // Converting ESTIMATE -> REPAIR_ORDER deducts 3 units => 7
      val updatedEstimate = repo.activeRepairOrders.first().first { it.id == estimateId }
      repo.convertEstimateToRepairOrder(updatedEstimate)
      assertEquals(7, db.inventoryPartDao().findByPartNumber("TEST-500")?.quantityOnHand)

      // Soft-deleting active REPAIR_ORDER restores 3 units => 10
      repo.deleteRepairOrder(estimateId)
      assertEquals(10, db.inventoryPartDao().findByPartNumber("TEST-500")?.quantityOnHand)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository manages staff permissions password suspend delete`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val staffId = repo.saveStaffMember(
        StaffMemberEntity(
          fullName = "سامي القحطاني",
          phone = "0551112233",
          role = UserRole.INVENTORY_MANAGER,
          password = "1122",
          permissionsJson = PermissionsCodec.encode(
            listOf(WorkshopPermission.MANAGE_INVENTORY, WorkshopPermission.VIEW_FINANCIALS_INVOICES)
          )
        )
      )

      var staffList = repo.activeStaffMembers.first()
      assertEquals(1, staffList.size)
      assertEquals("سامي القحطاني", staffList.first().fullName)
      assertEquals(UserRole.INVENTORY_MANAGER, staffList.first().role)
      assertFalse(staffList.first().isSuspended)

      repo.updateStaffPassword(staffId, "9988")
      repo.setStaffSuspended(staffId, true)
      staffList = repo.activeStaffMembers.first()
      assertEquals("9988", staffList.first().password)
      assertTrue(staffList.first().isSuspended)

      repo.setStaffSuspended(staffId, false)
      assertFalse(repo.activeStaffMembers.first().first().isSuspended)

      repo.deleteStaffMember(staffId)
      assertTrue(repo.activeStaffMembers.first().isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository mergeIntoOpenRepairOrder appends work tasks labor and keeps order code`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val existingId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "WO-777",
          customerName = "سلطان الحربي",
          customerPhone = "0507778899",
          vehicleMakeModel = "فورد إكسبلورر 2021",
          plateNumber = "أ م ن 777",
          vinNumber = "1FM5K8DH8LGA77777",
          mileageKm = 80_000,
          stage = RepairStage.IN_PROGRESS,
          issueSummary = "تغيير زيت المحرك",
          laborCost = 100.0,
          partsJson = TaskItemsCodec.encode(
            listOf(RepairTaskItem("t1", "فلتر زيت", cost = 50.0, isDone = true))
          )
        )
      )
      val existing = repo.activeRepairOrders.first().first { it.id == existingId }

      val mergedDraft = RepairOrderEntity(
        orderCode = "",
        customerName = "سلطان الحربي",
        customerPhone = "0507778899",
        vehicleMakeModel = "فورد إكسبلورر 2021",
        plateNumber = "أ م ن 777",
        mileageKm = 80_500,
        priority = RepairPriority.URGENT,
        issueSummary = "فحص وتبديل فحمات أمامية",
        mechanicNotes = "صوت صفير عند الفرملة",
        laborCost = 150.0,
        partsJson = TaskItemsCodec.encode(
          listOf(RepairTaskItem("t2", "فحمات أمامية", cost = 350.0, isDone = false))
        )
      )

      val returnedId = repo.mergeIntoOpenRepairOrder(existing, mergedDraft)
      assertEquals(existingId, returnedId)

      val updated = repo.activeRepairOrders.first().first { it.id == existingId }
      assertEquals("WO-777", updated.orderCode)
      assertEquals(250.0, updated.laborCost, 0.01)
      assertEquals(80_500, updated.mileageKm)
      assertEquals(RepairPriority.URGENT, updated.priority)
      assertTrue(updated.issueSummary.contains("تغيير زيت المحرك"))
      assertTrue(updated.issueSummary.contains("فحص وتبديل فحمات أمامية"))
      assertEquals(3, TaskItemsCodec.decode(updated.partsJson).size)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository generates sequential order codes starting at 1000 across saves soft deletes and conversions`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)

      val id1 = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "عميل 1",
          customerPhone = "0500000001",
          vehicleMakeModel = "هيونداي سوناتا",
          plateNumber = "أ ب ج 1000",
          issueSummary = "صيانة 1"
        )
      )
      val id2 = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "عميل 2",
          customerPhone = "0500000002",
          vehicleMakeModel = "فورد توروس",
          plateNumber = "د هـ و 1001",
          issueSummary = "صيانة 2"
        )
      )
      val estId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          orderType = OrderType.ESTIMATE,
          customerName = "عميل 3",
          customerPhone = "0500000003",
          vehicleMakeModel = "فورد إكسبلورر",
          plateNumber = "س ص ع 1002",
          issueSummary = "كشف مبدئي"
        )
      )

      val orders = repo.activeRepairOrders.first()
      assertEquals("WO-1000", orders.first { it.id == id1 }.orderCode)
      assertEquals("WO-1001", orders.first { it.id == id2 }.orderCode)
      val estOrder = orders.first { it.id == estId }
      assertEquals("EST-1000", estOrder.orderCode)

      // Soft-delete WO-1001; next WO code should still advance to WO-1002 (no reuse)
      repo.deleteRepairOrder(id2)
      val id4 = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "عميل 4",
          customerPhone = "0500000004",
          vehicleMakeModel = "هيونداي أزيرا",
          plateNumber = "ط ظ ع 1004",
          issueSummary = "صيانة 4"
        )
      )
      assertEquals("WO-1002", repo.activeRepairOrders.first().first { it.id == id4 }.orderCode)

      // Converting EST-1000 -> REPAIR_ORDER assigns next sequential WO-1003 without collision
      repo.convertEstimateToRepairOrder(estOrder)
      assertEquals("WO-1003", repo.activeRepairOrders.first().first { it.id == estId }.orderCode)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository converts odometer unit on saved order and OdometerConverter roundtrips`() = runBlocking {
    val miles = com.example.model.OdometerConverter.convert(
      value = 160_934,
      from = com.example.model.DistanceUnit.KM,
      to = com.example.model.DistanceUnit.MILES
    )
    assertEquals(100_000, miles)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val orderId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "عبدالله",
          customerPhone = "0501231234",
          vehicleMakeModel = "فورد إكسبلورر",
          plateNumber = "أ ب ت 1122",
          mileageKm = 160_934,
          nextServiceKm = 170_934,
          odometerUnit = com.example.model.DistanceUnit.KM,
          issueSummary = "صيانة دورية"
        )
      )
      val saved = repo.activeRepairOrders.first().first { it.id == orderId }
      val (newMileage, newNext) = repo.convertOrderOdometerUnit(
        order = saved,
        currentMileage = saved.mileageKm,
        currentNextService = saved.nextServiceKm,
        targetUnit = com.example.model.DistanceUnit.MILES
      )
      assertEquals(100_000, newMileage)
      assertEquals(106_214, newNext)

      val updated = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(com.example.model.DistanceUnit.MILES, updated.odometerUnit)
      assertEquals(100_000, updated.mileageKm)
      assertEquals(106_214, updated.nextServiceKm)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository supports multiple partial payments and migrates legacy paidAmount`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val orderId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "ناصر",
          customerPhone = "0509876543",
          vehicleMakeModel = "هيونداي سوناتا",
          plateNumber = "ح م د 2020",
          issueSummary = "توضيب قير",
          laborCost = 1000.0,
          taxRatePercent = 0.0,
          paidAmount = 200.0
        )
      )
      var order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(com.example.model.PaymentStatus.PARTIAL, order.paymentStatus)

      repo.addOrderPayment(
        order = order,
        amount = 300.0,
        method = com.example.model.PaymentMethod.CARD_MADA,
        note = "دفعة ثانية",
        recordedBy = "سعيد"
      )
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      val paymentsAfterAdd = com.example.data.local.PaymentRecordsCodec.decode(order.paymentsJson)
      assertEquals(2, paymentsAfterAdd.size)
      assertEquals(500.0, order.paidAmount, 0.01)
      assertEquals(com.example.model.PaymentStatus.PARTIAL, order.paymentStatus)

      repo.addOrderPayment(
        order = order,
        amount = 500.0,
        method = com.example.model.PaymentMethod.BANK_TRANSFER,
        note = "سداد نهائي",
        recordedBy = "سعيد"
      )
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(1000.0, order.paidAmount, 0.01)
      assertEquals(com.example.model.PaymentStatus.PAID, order.paymentStatus)

      val secondPaymentId = paymentsAfterAdd[1].id
      repo.removeOrderPayment(order, secondPaymentId)
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(700.0, order.paidAmount, 0.01)
      assertEquals(com.example.model.PaymentStatus.PARTIAL, order.paymentStatus)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository stage transition updates technician and bay and logs work timer sessions`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val orderId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "فيصل",
          customerPhone = "0552223344",
          vehicleMakeModel = "فورد توروس",
          plateNumber = "ع س ص 4040",
          bayNumber = "رافعة 1",
          technicianName = "أحمد",
          stage = RepairStage.INTAKE,
          issueSummary = "فحص كمبيوتر"
        )
      )
      var order = repo.activeRepairOrders.first().first { it.id == orderId }

      repo.toggleWorkTimer(order, technicianName = "خالد الميكانيكي")
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertNotNull(order.activeTimerStartedAt)
      assertEquals("خالد الميكانيكي", order.activeTimerStaffName)

      repo.toggleWorkTimer(order)
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(null, order.activeTimerStartedAt)
      assertEquals("", order.activeTimerStaffName)
      val firstSessions = com.example.data.local.WorkTimerSessionsCodec.decode(order.timerLogsJson)
      assertEquals(1, firstSessions.size)
      assertEquals("خالد الميكانيكي", firstSessions.first().technicianName)

      repo.updateRepairStage(
        order = order,
        newStage = RepairStage.IN_PROGRESS,
        technicianName = "سامي الكهربائي",
        bayNumber = "قسم الكهرباء"
      )
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(RepairStage.IN_PROGRESS, order.stage)
      assertEquals("سامي الكهربائي", order.technicianName)
      assertEquals("قسم الكهرباء", order.bayNumber)

      repo.toggleWorkTimer(order, technicianName = "سامي الكهربائي")
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      repo.updateRepairStage(order, RepairStage.DELIVERED)
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      assertEquals(RepairStage.DELIVERED, order.stage)
      assertEquals(null, order.activeTimerStartedAt)
      assertEquals(2, com.example.data.local.WorkTimerSessionsCodec.decode(order.timerLogsJson).size)
    } finally {
      db.close()
    }
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `repository saves dtc codes and notes and renders car body schematic with damage pins`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = WorkshopRepository(db)
      val orderId = repo.saveRepairOrder(
        RepairOrderEntity(
          orderCode = "",
          customerName = "طارق",
          customerPhone = "0553334455",
          vehicleMakeModel = "هيونداي إلنترا 2023",
          plateNumber = "ر ق ط 7070",
          technicianName = "فهد الفني",
          issueSummary = "فحص لمبة المكينة والهيكل",
          laborCost = 200.0,
          partsJson = TaskItemsCodec.encode(
            listOf(RepairTaskItem("p1", "حساس شكمان خلفي", cost = 320.0, isDone = true))
          )
        )
      )
      var order = repo.activeRepairOrders.first().first { it.id == orderId }
      repo.addOrderPayment(order, 250.0, com.example.model.PaymentMethod.CASH, "دفعة استلام", "طارق الاستقبال")
      order = repo.activeRepairOrders.first().first { it.id == orderId }

      val markers = listOf(
        com.example.model.VehicleDamageMarker(
          id = "m1",
          zoneId = com.example.model.VehicleZone.FRONT_BUMPER.zoneId,
          zoneLabel = com.example.model.VehicleZone.FRONT_BUMPER.arabicLabel,
          severity = com.example.model.DamageSeverity.BROKEN,
          note = "كسر بالصدام الأمامي"
        ),
        com.example.model.VehicleDamageMarker(
          id = "m2",
          zoneId = com.example.model.VehicleZone.REAR_TRUNK.zoneId,
          zoneLabel = com.example.model.VehicleZone.REAR_TRUNK.arabicLabel,
          severity = com.example.model.DamageSeverity.PAINT,
          note = "رش بالشنطة"
        )
      )
      repo.updateRepairDviAndDamage(
        order = order,
        dviItems = com.example.model.DefaultDviChecklist.standardPoints(),
        damageMarkers = markers,
        dtcCodes = listOf(
          com.example.model.DtcCodeItem("d1", "P0420", "انخفاض كفاءة دبة التلوث")
        ),
        inspectionNotes = "المركبة سليمة ميكانيكياً ويوصى بفحص الحساس."
      )
      order = repo.activeRepairOrders.first().first { it.id == orderId }
      val decodedDtc = com.example.data.local.DtcCodesCodec.decode(order.dtcCodesJson)
      assertEquals(1, decodedDtc.size)
      assertEquals("P0420", decodedDtc.first().code)
      assertEquals("المركبة سليمة ميكانيكياً ويوصى بفحص الحساس.", order.inspectionNotes)

      val payments = com.example.data.local.PaymentRecordsCodec.decode(order.paymentsJson)
      assertEquals(250.0, com.example.model.InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount), 0.01)

      // Render top-down car body schematic onto an ARGB bitmap canvas
      val bitmap = Bitmap.createBitmap(260, 220, Bitmap.Config.ARGB_8888)
      bitmap.eraseColor(Color.TRANSPARENT)
      val canvas = android.graphics.Canvas(bitmap)
      InvoicePdfGenerator.drawCarBodySchematicOnPdf(
        canvas = canvas,
        boxLeft = 10f,
        boxTop = 10f,
        boxWidth = 240f,
        boxHeight = 200f,
        markers = markers,
        labelTypeface = android.graphics.Typeface.DEFAULT
      )
      val pixels = IntArray(bitmap.width * bitmap.height)
      bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
      val drawnPixels = pixels.count { Color.alpha(it) > 0 }
      assertTrue("Expected car schematic to render onto canvas", drawnPixels > 500)
    } finally {
      db.close()
    }
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun `workshop settings provide exact contact footer defaults and branded footer renders across documents`() {
    val settings = com.example.model.WorkshopSettings()
    assertEquals("لصيانة وفحص السيارات بأحدث الأجهزة الإلكترونية", settings.workshopTagline)
    assertEquals("صنعاء - بيت معياد - شارع 45 - قبل مطعم الخطيب", settings.workshopAddress)
    assertEquals("775008077", settings.workshopPrimaryPhone)
    assertEquals("775254589 - 775001082", settings.workshopSecondaryPhones)
    assertEquals("khobara.hy@gmail.com", settings.workshopEmail)

    // Verify pagination thresholds reserve space for the 74pt branded footer band
    assertFalse(InvoicePdfGenerator.shouldStartContinuationPage(500f, reserveSummaryBox = true))
    assertTrue(InvoicePdfGenerator.shouldStartContinuationPage(570f, reserveSummaryBox = true))
    assertFalse(InvoicePdfGenerator.shouldStartContinuationPage(700f, reserveSummaryBox = false))
    assertTrue(InvoicePdfGenerator.shouldStartContinuationPage(725f, reserveSummaryBox = false))

    val sampleLogo = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.rgb(25, 118, 210))
    }
    val pageBitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.WHITE)
    }
    val canvas = android.graphics.Canvas(pageBitmap)
    InvoicePdfGenerator.drawWorkshopBrandedFooter(
      canvas = canvas,
      logoBitmap = sampleLogo,
      workshopName = settings.workshopName,
      settings = settings,
      cairoTypeface = android.graphics.Typeface.DEFAULT,
      pageNumber = 1,
      captionText = "تقرير الفحص وعرض السعر والفاتورة"
    )

    val navyBg = Color.parseColor("#0A1D33")
    // Verify dark navy card interior exists in the footer band
    assertEquals(navyBg, pageBitmap.getPixel(270, 770))

    // Verify clear workshop logo was drawn inside left logo box (46..102, 763..819)
    val logoCenterPixel = pageBitmap.getPixel(74, 791)
    assertTrue("Expected workshop logo pixels inside footer", logoCenterPixel != navyBg && logoCenterPixel != Color.WHITE)

    // Verify contact badges & contact text pixels appear in right half (x = 290..545, y = 760..825)
    var rightHalfNonBgPixels = 0
    for (x in 290..545) {
      for (y in 760..825) {
        if (pageBitmap.getPixel(x, y) != navyBg) {
          rightHalfNonBgPixels++
        }
      }
    }
    assertTrue("Expected contact badges and text in footer right half", rightHalfNonBgPixels > 100)
  }
}



