package com.example

import com.example.data.local.AppointmentEntity
import com.example.data.local.PermissionsCodec
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.InspectionPhotoItem
import com.example.model.InvoiceCalculator
import com.example.model.OrderType
import com.example.model.PaymentStatus
import com.example.model.PhotoPhase
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncScope
import com.example.model.UserRole
import com.example.model.WorkshopOrderCodeGenerator
import com.example.model.WorkshopOrderMatcher
import com.example.model.WorkshopPermission
import com.example.sync.SyncBundleCodec
import com.example.sync.SyncBundleCodec.toDto
import com.example.sync.WorkshopSyncBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
            InspectionPhotoItem("p1", "/tmp/a.jpg", PhotoPhase.BEFORE, "خدش أمامي", 1234L),
            InspectionPhotoItem("p2", "/tmp/odo.jpg", PhotoPhase.ODOMETER, "صورة العداد", 1235L),
            InspectionPhotoItem("p3", "/tmp/fuel.jpg", PhotoPhase.FUEL_GAUGE, "مؤشر الوقود", 1236L)
        )
        val encoded = PhotoItemsCodec.encode(photos)
        val decoded = PhotoItemsCodec.decode(encoded)
        assertEquals(3, decoded.size)
        assertEquals(PhotoPhase.BEFORE, decoded[0].phase)
        assertEquals(PhotoPhase.ODOMETER, decoded[1].phase)
        assertEquals(PhotoPhase.FUEL_GAUGE, decoded[2].phase)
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

    @Test
    fun syncBundleV3_preservesInventoryCrmExpensesEstimatesAndDvi() {
        val partDto = com.example.data.local.InventoryPartEntity(
            syncUuid = "part-1",
            partNumber = "FL-500S",
            name = "فلتر زيت موتركرافت",
            brand = "Motorcraft",
            quantityOnHand = 12,
            minStockLevel = 4,
            costPrice = 28.0,
            sellingPrice = 55.0
        ).toDto()
        val custDto = com.example.data.local.CustomerEntity(
            syncUuid = "cust-1",
            name = "ماجد الحربي",
            phone = "0559998877"
        ).toDto()
        val expDto = com.example.data.local.ExpenseEntity(
            syncUuid = "exp-1",
            title = "شراء فلاتر",
            category = com.example.model.ExpenseCategory.PARTS_PURCHASE,
            amount = 450.0
        ).toDto()
        val estOrder = RepairOrderEntity(
            syncUuid = "est-1",
            orderCode = "EST-201",
            orderType = com.example.model.OrderType.ESTIMATE,
            customerName = "ماجد الحربي",
            customerPhone = "0559998877",
            vehicleMakeModel = "فورد توروس 2023",
            plateNumber = "ح س 2023",
            issueSummary = "صيانة 60 ألف",
            partsJson = TaskItemsCodec.encode(
                listOf(
                    RepairTaskItem("t1", "فلتر زيت", cost = 55.0, isDone = false, inventoryPartUuid = "part-1", quantity = 2, unitCostBasis = 28.0)
                )
            ),
            dviJson = com.example.data.local.DviItemsCodec.encode(
                listOf(com.example.model.DviCheckItem("dvi_oil", "المحرك", "زيت المحرك", com.example.model.DviCondition.URGENT, "ناقص"))
            ),
            damageMarkersJson = com.example.data.local.DamageMarkersCodec.encode(
                listOf(com.example.model.VehicleDamageMarker("dmg1", "front_bumper", "الصدام الأمامي", com.example.model.DamageSeverity.SCRATCH, "خدش خفيف"))
            ),
            trackedWorkMillis = 90_000L,
            partsCostTotal = 56.0
        ).toDto()

        val bundle = WorkshopSyncBundle(
            workshopName = "خبراء هونداي وفورد",
            appointments = emptyList(),
            repairOrders = listOf(estOrder),
            customers = listOf(custDto),
            inventoryParts = listOf(partDto),
            expenses = listOf(expDto)
        )

        val encoded = SyncBundleCodec.encode(bundle)
        val decoded = SyncBundleCodec.decode(encoded).getOrThrow()

        assertEquals(4, decoded.schemaVersion)
        assertEquals(1, decoded.customers.size)
        assertEquals("FL-500S", decoded.inventoryParts.first().partNumber)
        assertEquals(450.0, decoded.expenses.first().amount, 0.01)
        assertEquals(com.example.model.OrderType.ESTIMATE.name, decoded.repairOrders.first().orderType)
        assertEquals(90_000L, decoded.repairOrders.first().trackedWorkMillis)

        val decodedDvi = com.example.data.local.DviItemsCodec.decode(decoded.repairOrders.first().dviJson)
        assertEquals(1, decodedDvi.size)
        assertEquals(com.example.model.DviCondition.URGENT, decodedDvi.first().condition)

        val decodedDamage = com.example.data.local.DamageMarkersCodec.decode(decoded.repairOrders.first().damageMarkersJson)
        assertEquals(1, decodedDamage.size)
        assertEquals(com.example.model.DamageSeverity.SCRATCH, decodedDamage.first().severity)
    }

    @Test
    fun syncBundleV4_preservesPaymentsOdometerUnitDtcNotesTimersAndAvatars() {
        val order = RepairOrderEntity(
            syncUuid = "order-v4-1",
            orderCode = "WO-1055",
            customerName = "بدر السبيعي",
            customerPhone = "0504445566",
            vehicleMakeModel = "هونداي أزيرا 2022",
            plateNumber = "ح ب د 1055",
            issueSummary = "تقطيع بالمحرك",
            mileageKm = 42_500,
            odometerUnit = DistanceUnit.MILES,
            paymentsJson = com.example.data.local.PaymentRecordsCodec.encode(
                listOf(
                    com.example.model.PaymentRecord(
                        id = "pay-1",
                        amount = 350.0,
                        method = com.example.model.PaymentMethod.CARD_MADA,
                        note = "دفعة أولى",
                        recordedAt = 1_700_000_000_000L,
                        recordedBy = "أحمد"
                    )
                )
            ),
            dtcCodesJson = com.example.data.local.DtcCodesCodec.encode(
                listOf(com.example.model.DtcCodeItem("dtc-1", "P0300", "تقطيع عشوائي بالاحتراق"))
            ),
            inspectionNotes = "ملاحظة فحص: الإطار الخلفي يحتاج تبديل",
            activeTimerStaffName = "خالد الفني",
            timerLogsJson = com.example.data.local.WorkTimerSessionsCodec.encode(
                listOf(
                    com.example.model.WorkTimerSession(
                        id = "tm-1",
                        technicianName = "خالد الفني",
                        startedAt = 1000L,
                        endedAt = 61_000L,
                        durationMillis = 60_000L
                    )
                )
            )
        )
        val tech = com.example.data.local.TechnicianEntity(
            syncUuid = "tech-v4-1",
            name = "خالد الفني",
            photoPath = "/files/avatars/tech1.jpg"
        )
        val staff = StaffMemberEntity(
            syncUuid = "staff-v4-1",
            fullName = "صالح المدير",
            photoPath = "/files/avatars/staff1.jpg"
        )

        val bundle = WorkshopSyncBundle(
            workshopName = "ورشة خبراء هونداي",
            repairOrders = listOf(order.toDto()),
            technicians = listOf(tech.toDto()),
            staffMembers = listOf(staff.toDto())
        )
        val encoded = SyncBundleCodec.encode(bundle)
        val decoded = SyncBundleCodec.decode(encoded).getOrThrow()

        assertEquals(4, decoded.schemaVersion)
        val decodedOrderDto = decoded.repairOrders.first()
        assertEquals(DistanceUnit.MILES.name, decodedOrderDto.odometerUnit)
        assertEquals("ملاحظة فحص: الإطار الخلفي يحتاج تبديل", decodedOrderDto.inspectionNotes)
        assertEquals("خالد الفني", decodedOrderDto.activeTimerStaffName)

        val decodedPayments = com.example.data.local.PaymentRecordsCodec.decode(decodedOrderDto.paymentsJson)
        assertEquals(1, decodedPayments.size)
        assertEquals(350.0, decodedPayments.first().amount, 0.01)

        val decodedDtc = com.example.data.local.DtcCodesCodec.decode(decodedOrderDto.dtcCodesJson)
        assertEquals("P0300", decodedDtc.first().code)

        val decodedTimers = com.example.data.local.WorkTimerSessionsCodec.decode(decodedOrderDto.timerLogsJson)
        assertEquals(60_000L, decodedTimers.first().durationMillis)

        assertEquals("/files/avatars/tech1.jpg", decoded.technicians.first().photoPath)
        assertEquals("/files/avatars/staff1.jpg", decoded.staffMembers.first().photoPath)
    }

    @Test
    fun invoiceCalculator_multipliesQuantityAndComputesPartsCostBasis() {
        val tasks = listOf(
            RepairTaskItem(
                id = "1",
                title = "زيت 5W-30",
                cost = 60.0,
                isDone = true,
                quantity = 5,
                unitCostBasis = 32.0
            )
        )
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = 100.0,
            discountAmount = 0.0,
            taxRatePercent = 15.0,
            paidAmount = 460.0
        )

        assertEquals(300.0, totals.partsSubtotal, 0.01)
        assertEquals(160.0, totals.partsCostBasis, 0.01)
        assertEquals(400.0, totals.taxableAmount, 0.01)
        assertEquals(460.0, totals.grandTotal, 0.01)
        assertEquals(PaymentStatus.PAID, totals.computedPaymentStatus)
    }

    @Test
    fun orderMatcher_detectsOpenRepairOrderByVinPlateOrPhoneAndIgnoresDeliveredOrEstimates() {
        val openOrder = RepairOrderEntity(
            syncUuid = "open-1",
            orderCode = "WO-101",
            orderType = OrderType.REPAIR_ORDER,
            customerName = "فهد",
            customerPhone = "0501234567",
            vehicleMakeModel = "هيونداي سوناتا 2022",
            plateNumber = "أ ب ج 1234",
            vinNumber = "KMHL14JA5MA102938",
            stage = RepairStage.IN_PROGRESS,
            issueSummary = "فحص دوري"
        )
        val deliveredOrder = openOrder.copy(
            syncUuid = "delivered-1",
            orderCode = "WO-099",
            plateNumber = "د هـ و 5555",
            vinNumber = "1FM5K8DH8LGA48210",
            customerPhone = "0559990000",
            stage = RepairStage.DELIVERED
        )
        val estimateOrder = openOrder.copy(
            syncUuid = "est-1",
            orderCode = "EST-202",
            orderType = OrderType.ESTIMATE,
            plateNumber = "س ص ع 7777",
            vinNumber = "3FA6P0HD1NR204911",
            customerPhone = "0548881111",
            stage = RepairStage.DIAGNOSIS
        )
        val orders = listOf(deliveredOrder, estimateOrder, openOrder)

        // Match by normalized VIN (ignoring spaces/lowercase)
        val matchedVin = WorkshopOrderMatcher.findOpenOrderForVehicle(
            orders = orders,
            plateNumber = "",
            vinNumber = " kmhl14ja5ma102938 ",
            customerPhone = "",
            vehicleMakeModel = ""
        )
        assertNotNull(matchedVin)
        assertEquals("WO-101", matchedVin?.orderCode)

        // Match by normalized plate
        val matchedPlate = WorkshopOrderMatcher.findOpenOrderForVehicle(
            orders = orders,
            plateNumber = "أبج1234",
            vinNumber = "",
            customerPhone = "",
            vehicleMakeModel = ""
        )
        assertEquals("WO-101", matchedPlate?.orderCode)

        // Match by phone + vehicle make/model
        val matchedPhoneModel = WorkshopOrderMatcher.findOpenOrderForVehicle(
            orders = orders,
            plateNumber = "",
            vinNumber = "",
            customerPhone = "050-123-4567",
            vehicleMakeModel = " هيونداي سوناتا 2022 "
        )
        assertEquals("WO-101", matchedPhoneModel?.orderCode)

        // Ignores DELIVERED and ESTIMATE orders
        assertNull(
            WorkshopOrderMatcher.findOpenOrderForVehicle(
                orders = orders,
                plateNumber = "د هـ و 5555",
                vinNumber = "1FM5K8DH8LGA48210",
                customerPhone = "0559990000",
                vehicleMakeModel = "هيونداي سوناتا 2022"
            )
        )
        assertNull(
            WorkshopOrderMatcher.findOpenOrderForVehicle(
                orders = orders,
                plateNumber = "س ص ع 7777",
                vinNumber = "3FA6P0HD1NR204911",
                customerPhone = "0548881111",
                vehicleMakeModel = "هيونداي سوناتا 2022"
            )
        )
    }

    @Test
    fun workshopPermission_defaultForRole_assignsExpectedCapabilities() {
        val adminPerms = WorkshopPermission.defaultForRole(UserRole.ADMIN)
        assertEquals(WorkshopPermission.entries.toSet(), adminPerms)

        val techPerms = WorkshopPermission.defaultForRole(UserRole.TECHNICIAN)
        assertTrue(techPerms.contains(WorkshopPermission.UPDATE_REPAIR_PROGRESS))
        assertFalse(techPerms.contains(WorkshopPermission.DELETE_RECORDS))
        assertFalse(techPerms.contains(WorkshopPermission.VIEW_FINANCIALS_INVOICES))

        val receptionPerms = WorkshopPermission.defaultForRole(UserRole.RECEPTION)
        assertTrue(receptionPerms.contains(WorkshopPermission.MANAGE_APPOINTMENTS))
        assertTrue(receptionPerms.contains(WorkshopPermission.CREATE_EDIT_REPAIRS))
        assertFalse(receptionPerms.contains(WorkshopPermission.MANAGE_BACKUP_SYNC))

        val inventoryPerms = WorkshopPermission.defaultForRole(UserRole.INVENTORY_MANAGER)
        assertTrue(inventoryPerms.contains(WorkshopPermission.MANAGE_INVENTORY))
        assertFalse(inventoryPerms.contains(WorkshopPermission.MANAGE_EXPENSES_PROFITS))
    }

    @Test
    fun syncBundle_preservesStaffMembersAndDefaultsEmptyWhenOmitted() {
        val staff = StaffMemberEntity(
            syncUuid = "staff-1",
            fullName = "أحمد الفني",
            phone = "0503334444",
            role = UserRole.TECHNICIAN,
            password = "pass123",
            permissionsJson = PermissionsCodec.encode(
                listOf(WorkshopPermission.UPDATE_REPAIR_PROGRESS, WorkshopPermission.MANAGE_INVENTORY)
            ),
            isSuspended = true
        )
        val bundle = WorkshopSyncBundle(
            workshopName = "خبراء هونداي وفورد لصيانة السيارات",
            staffMembers = listOf(staff.toDto())
        )
        val encoded = SyncBundleCodec.encode(bundle)
        val decoded = SyncBundleCodec.decode(encoded).getOrThrow()
        assertEquals(1, decoded.staffMembers.size)
        val decodedStaff = decoded.staffMembers.first()
        assertEquals("أحمد الفني", decodedStaff.fullName)
        assertEquals(UserRole.TECHNICIAN.name, decodedStaff.role)
        assertTrue(decodedStaff.isSuspended)
        assertEquals(2, PermissionsCodec.decode(decodedStaff.permissionsJson).size)

        // Legacy JSON without staffMembers field should decode safely with empty list
        val legacyJson = """
            {
              "format": "workshop_manager_sync_v1",
              "schemaVersion": 3,
              "workshopName": "ورشة",
              "appointments": [],
              "repairOrders": []
            }
        """.trimIndent()
        val decodedLegacy = SyncBundleCodec.decode(legacyJson).getOrThrow()
        assertTrue(decodedLegacy.staffMembers.isEmpty())
    }

    @Test
    fun orderCodeGenerator_startsAt1000AndIncrementsSequentiallyPerPrefix() {
        assertEquals("WO-1000", WorkshopOrderCodeGenerator.nextCode(emptyList(), "WO"))
        assertEquals("EST-1000", WorkshopOrderCodeGenerator.nextCode(emptyList(), "EST"))

        // Sub-1000 or other-prefix codes do not pull sequence below 1000 or mix prefixes
        assertEquals(
            "WO-1000",
            WorkshopOrderCodeGenerator.nextCode(listOf("WO-999", "EST-1050", "WO-abc"), "WO")
        )

        // Increments strictly above highest existing matching prefix code
        assertEquals(
            "WO-1003",
            WorkshopOrderCodeGenerator.nextCode(listOf("WO-1000", "WO-1002", "EST-1099"), "WO")
        )
        assertEquals(
            "EST-1100",
            WorkshopOrderCodeGenerator.nextCode(listOf("WO-1000", "EST-1099"), "EST")
        )
    }
}



