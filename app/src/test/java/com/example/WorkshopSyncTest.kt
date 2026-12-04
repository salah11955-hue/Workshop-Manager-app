package com.example

import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppointmentStatus
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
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
                localApptSame.copy(updatedAt = 4000L).toDto(), // older than local -> skip
                localApptOlder.copy(status = AppointmentStatus.ARRIVED, updatedAt = 8000L).toDto(), // newer -> update
                localApptSame.copy(syncUuid = "appt-3", customerName = "جديد", updatedAt = 7000L).toDto() // new
            ),
            repairOrders = listOf(
                localOrderOlder.copy(stage = RepairStage.IN_PROGRESS, updatedAt = 6000L).toDto() // newer -> update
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
    fun repairStage_progressionAndTaskCodec_workCorrectly() {
        assertEquals(RepairStage.DIAGNOSIS, RepairStage.INTAKE.nextStage())
        assertEquals(RepairStage.DELIVERED, RepairStage.READY.nextStage())
        assertNull(RepairStage.DELIVERED.nextStage())

        val tasks = listOf(
            RepairTaskItem("1", "فحمات أمامية", 450.0, true),
            RepairTaskItem("2", "زيت فرامل", 50.0, false)
        )
        val json = TaskItemsCodec.encode(tasks)
        val decoded = TaskItemsCodec.decode(json)
        assertEquals(2, decoded.size)
        assertEquals("فحمات أمامية", decoded[0].title)
        assertTrue(decoded[0].isDone)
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
            laborCost = 300.0
        )
        val csv = SyncBundleCodec.buildCsvReport(emptyList(), listOf(order), "ر.س")
        assertTrue(csv.contains("WO-999"))
        assertTrue(csv.contains("سلطان"))
        assertTrue(csv.contains("300.00"))
    }
}
