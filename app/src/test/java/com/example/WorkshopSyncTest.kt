package com.example

import com.example.data.local.AppointmentEntity
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.InspectionPhotoItem
import com.example.model.InvoiceCalculator
import com.example.model.PaymentStatus
import com.example.model.PhotoPhase
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncScope
import com.example.sync.SyncBundleCodec
import com.example.sync.SyncBundleCodec.toDto
import com.example.sync.WorkshopSyncBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkshopSyncTest {

    @Test
    fun syncBundle_roundTripAndDiffAnalysis_detectsNewAndNewerRecords() {
        val localApptSame = AppointmentEntity(
            id = 1,
            syncUuid = "appt-1",
            customerName = "عميل قديم",
            customerPhone = "0500000001",
            vehicleMakeModel = "تويوتا يارس",
            plateNumber = "أ ب ج 1001",
            serviceType = "تغيير زيت",
            scheduledAtMillis = 1_700_000_000_000L,
            updatedAt = 5000L
        )
        val localApptOlder = AppointmentEntity(
            id = 2,
            syncUuid = "appt-2",
            customerName = "خالد",
            customerPhone = "0500000002",
            vehicleMakeModel = "كامري",
            plateNumber = "د هـ و 2002",
            serviceType = "فحص",
            scheduledAtMillis = 1_700_000_000_000L,
            updatedAt = 2000L
        )
        val localOrderOlder = RepairOrderEntity(
            id = 10,
            syncUuid = "order-1",
            orderCode = "WO-100",
            customerName = "فهد",
            customerPhone = "0500000003",
            vehicleMakeModel = "سوناتا",
            plateNumber = "س ص ع 3003",
            issueSummary = "فرامل",
            stage = RepairStage.INTAKE,
            updatedAt = 1000L
        )

        val incomingBundle = WorkshopSyncBundle(
            workshopName = "ورشة الإتقان",
            sourceDevice = "جهاز الاستقبال",
            exportedAt = 9000L,
            appointments = listOf(
                localApptSame.copy(updatedAt = 4000L).toDto(),
                localApptOlder.copy(status = AppointmentStatus.ARRIVED, updatedAt = 8000L).toDto(),
                localApptSame.copy(syncUuid = "appt-3", customerName = "جديد", updatedAt = 7000L).toDto()
            ),
            repairOrders = listOf(
                localOrderOlder.copy(stage = RepairStage.IN_PROGRESS, updatedAt = 6000L).toDto()
            )
        )

        val encoded = SyncBundleCodec.encode(incomingBundle)
        val decoded = SyncBundleCodec.decode(encoded).getOrThrow()

        val preview = SyncBundleCodec.analyzeDiff(
            bundle = decoded,
            localAppointments = listOf(localApptSame, localApptOlder),
            localOrders = listOf(localOrderOlder),
            channelLabel = "Quick Share"
        )

        assertEquals(1, preview.newAppointments)
        assertEquals(1, preview.updatedAppointments)
        assertEquals(0, preview.newRepairOrders)
        assertEquals(1, preview.updatedRepairOrders)
        assertEquals(1, preview.skippedOlderOrSame)
        assertEquals(3, preview.totalChangesInSmartMode)
    }

    @Test
    fun syncBundle_decodesWithBomNullsAndMissingOptionalFields() {
        val noisyJson = "\uFEFF  \n" + """
            {
              "workshopName": "ورشة أخرى",
              "appointments": [
                {
                  "syncUuid": "a-bom-1",
                  "customerName": "أحمد",
                  "customerPhone": null,
                  "vehicleMakeModel": "فورد توروس",
                  "plateNumber": null
                }
              ],
              "repairOrders": [
                {
                  "syncUuid": "o-bom-1",
                  "customerName": "سعيد",
                  "vehicleMakeModel": "هونداي أزيرا",
                  "mechanicNotes": null,
                  "vinNumber": null,
                  "mileageKm": 55000.0
                }
              ]
            }
        """.trimIndent() + "\u0000  "

        val decoded = SyncBundleCodec.decode(noisyJson).getOrThrow()
        assertEquals("ورشة أخرى", decoded.workshopName)
        assertEquals(1, decoded.appointments.size)
        assertEquals("أحمد", decoded.appointments.first().customerName)
        assertEquals("", decoded.appointments.first().customerPhone)
        assertEquals(1, decoded.repairOrders.size)
        assertEquals(55000, decoded.repairOrders.first().mileageKm)
        assertEquals("", decoded.repairOrders.first().mechanicNotes)
    }

    @Test
    fun syncBundle_rejectsUnrelatedJson() {
        val result = SyncBundleCodec.decode("""{"hello": "world"}""")
        assertTrue(result.isFailure)
    }

    @Test
    fun distanceUnit_providesCorrectLabelsAndIntervals() {
        assertEquals("كم", DistanceUnit.KM.shortLabel)
        assertEquals(10_000, DistanceUnit.KM.defaultServiceInterval)
        assertEquals("ميل", DistanceUnit.MILES.shortLabel)
        assertEquals(6_000, DistanceUnit.MILES.defaultServiceInterval)
    }

    @Test
    fun deltaSyncFilter_selectsOnlyModifiedAfterLastSync() {
        val oldAppt = AppointmentEntity(
            syncUuid = "a1",
            customerName = "قديم",
            customerPhone = "",
            vehicleMakeModel = "سيارة 1",
            plateNumber = "1",
            serviceType = "زيت",
            scheduledAtMillis = 1000L,
            updatedAt = 1000L
        )
        val newAppt = oldAppt.copy(syncUuid = "a2", customerName = "جديد", updatedAt = 5000L)
        val newOrder = RepairOrderEntity(
            syncUuid = "o1",
            orderCode = "WO-1",
            customerName = "عميل",
            customerPhone = "",
            vehicleMakeModel = "سيارة 2",
            plateNumber = "2",
            issueSummary = "فرامل",
            updatedAt = 6000L
        )

        val (appts, orders) = SyncBundleCodec.filterForScope(
            scope = SyncScope.DELTA_SINCE_LAST,
            appointments = listOf(oldAppt, newAppt),
            orders = listOf(newOrder),
            lastSyncTimestamp = 3000L
        )

        assertEquals(1, appts.size)
        assertEquals("a2", appts.first().syncUuid)
        assertEquals(1, orders.size)
    }

    @Test
    fun invoiceCalculator_computesDiscountTaxAndPaymentStatus() {
        val tasks = listOf(
            RepairTaskItem("1", "طقم فحمات", 400.0, true),
            RepairTaskItem("2", "فلتر", 100.0, true)
        )
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = 200.0,
            discountAmount = 100.0,
            taxRatePercent = 15.0,
            paidAmount = 300.0
        )

        assertEquals(500.0, totals.partsSubtotal, 0.01)
        assertEquals(700.0, totals.subtotalBeforeDiscount, 0.01)
        assertEquals(600.0, totals.taxableAmount, 0.01)
        assertEquals(90.0, totals.taxAmount, 0.01)
        assertEquals(690.0, totals.grandTotal, 0.01)
        assertEquals(390.0, totals.remainingAmount, 0.01)
        assertEquals(PaymentStatus.PARTIAL, totals.computedPaymentStatus)

        val paidFull = InvoiceCalculator.calculate(tasks, 200.0, 100.0, 15.0, 690.0)
        assertEquals(PaymentStatus.PAID, paidFull.computedPaymentStatus)
        assertEquals(0.0, paidFull.remainingAmount, 0.01)
    }

    @Test
    fun repairStage_andPhotoCodec_workCorrectly() {
        assertEquals(RepairStage.DIAGNOSIS, RepairStage.INTAKE.nextStage())
        assertEquals(RepairStage.DELIVERED, RepairStage.READY.nextStage())
        assertNull(RepairStage.DELIVERED.nextStage())

        val photos = listOf(
            InspectionPhotoItem("p1", "/tmp/a.jpg", PhotoPhase.BEFORE, "خدش أمامي", 1234L)
        )
        val encoded = PhotoItemsCodec.encode(photos)
        val decoded = PhotoItemsCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(PhotoPhase.BEFORE, decoded[0].phase)
    }

    @Test
    fun csvReport_containsArabicHeadersAndOrderCode() {
        val order = RepairOrderEntity(
            id = 1,
            orderCode = "WO-999",
            customerName = "سلطان",
            customerPhone = "0551234567",
            vehicleMakeModel = "لكزس",
            plateNumber = "ح ط ي 9999",
            issueSummary = "صيانة شاملة",
            laborCost = 300.0,
            taxRatePercent = 15.0,
            paidAmount = 345.0
        )
        val csv = SyncBundleCodec.buildCsvReport(emptyList(), listOf(order), "ر.س")
        assertTrue(csv.contains("WO-999"))
        assertTrue(csv.contains("سلطان"))
        assertTrue(csv.contains("345.00"))
    }
}
