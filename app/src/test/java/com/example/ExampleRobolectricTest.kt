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
}


