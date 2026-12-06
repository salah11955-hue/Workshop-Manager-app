package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.model.AppointmentStatus
import com.example.model.OrderType
import com.example.model.WorkshopPermission
import com.example.ui.MaintenanceReminderItem
import com.example.ui.WorkshopTab
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.StagePipelineIndicator
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.WorkshopKpiCard
import com.example.ui.components.appointmentStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusPurpleBg
import com.example.ui.theme.StatusCrimson
import com.example.util.ArabicFormatters

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.model.RepairStage
import com.example.ui.components.StageTransitionDialog

@Composable
fun DashboardScreen(
    uiState: WorkshopUiState,
    onNavigateTab: (WorkshopTab) -> Unit,
    onOpenNewAppointment: () -> Unit,
    onOpenNewRepair: () -> Unit,
    onOpenRepairDetail: (RepairOrderEntity) -> Unit,
    onAdvanceRepairStage: (RepairOrderEntity, RepairStage, String, String) -> Unit,
    onConvertAppointment: (AppointmentEntity) -> Unit,
    onShareReminder: (MaintenanceReminderItem) -> Unit,
    onQuickShareSync: () -> Unit,
    onLoadDemoData: () -> Unit,
    onOpenAiDiagnosticLab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeRepairs = uiState.repairOrders.filter {
        it.orderType == OrderType.REPAIR_ORDER && it.stage.isActiveInBay()
    }
    val upcomingAppointments = uiState.appointments
        .filter { it.status == AppointmentStatus.CONFIRMED || it.status == AppointmentStatus.ARRIVED }
        .take(4)
    val canCreateRepairs = uiState.hasPermission(WorkshopPermission.CREATE_EDIT_REPAIRS)
    val canManageAppointments = uiState.hasPermission(WorkshopPermission.MANAGE_APPOINTMENTS)
    val canManageExpenses = uiState.hasPermission(WorkshopPermission.MANAGE_EXPENSES_PROFITS)
    val canSync = uiState.hasPermission(WorkshopPermission.MANAGE_BACKUP_SYNC)
    val canAdvanceStages = uiState.hasPermission(WorkshopPermission.UPDATE_REPAIR_PROGRESS)
    var stageTransitionOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    val stageTransitionOrder = remember(uiState.repairOrders, stageTransitionOrderId) {
        uiState.repairOrders.find { it.id == stageTransitionOrderId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Garage Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_workshop_hero_1796343120899),
                    contentDescription = stringResource(R.string.cd_workshop_hero),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    NavyDeep.copy(alpha = 0.94f),
                                    NavyDeep.copy(alpha = 0.72f),
                                    NavyDeep.copy(alpha = 0.42f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(50), color = RacingOrange) {
                                Text(
                                    text = "متابعة الورشة الفورية",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                onClick = { onNavigateTab(WorkshopTab.SYNC) },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = uiState.activeDisplayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                border = BorderStroke(1.8.dp, RacingOrange),
                                color = NavyDeep,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_workshop_logo_experts),
                                    contentDescription = stringResource(R.string.cd_workshop_logo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = uiState.settings.workshopName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.stats.activeRepairsCount} سيارة بالورشة • ${uiState.stats.openEstimatesCount} عروض أسعار • ${uiState.stats.readyForPickupCount} جاهزة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canCreateRepairs) {
                            Button(
                                onClick = onOpenNewRepair,
                                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("hero_new_repair_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("أمر / كشف", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (canManageAppointments) {
                            FilledTonalButton(
                                onClick = onOpenNewAppointment,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.20f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("hero_new_appt_btn")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("موعد", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (canSync) {
                            FilledTonalButton(
                                onClick = onQuickShareSync,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.20f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("hero_quick_sync_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share_sync), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkshopKpiCard(
                        title = stringResource(R.string.stat_active_repairs),
                        count = uiState.stats.activeRepairsCount,
                        icon = Icons.Rounded.Build,
                        accentColor = StatusBlue,
                        accentBg = StatusBlueBg,
                        onClick = { onNavigateTab(WorkshopTab.REPAIRS) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_active_repairs"
                    )
                    WorkshopKpiCard(
                        title = stringResource(R.string.stat_ready_pickup),
                        count = uiState.stats.readyForPickupCount,
                        icon = Icons.Rounded.CheckCircle,
                        accentColor = StatusEmerald,
                        accentBg = StatusEmeraldBg,
                        onClick = { onNavigateTab(WorkshopTab.REPAIRS) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_ready_pickup"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkshopKpiCard(
                        title = stringResource(R.string.stat_waiting_parts),
                        count = uiState.stats.waitingPartsCount,
                        icon = Icons.Rounded.Inventory2,
                        accentColor = StatusAmber,
                        accentBg = StatusAmberBg,
                        onClick = { onNavigateTab(WorkshopTab.REPAIRS) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_waiting_parts"
                    )
                    WorkshopKpiCard(
                        title = stringResource(R.string.stat_today_appointments),
                        count = uiState.stats.todayAppointmentsCount,
                        icon = Icons.Rounded.CalendarMonth,
                        accentColor = StatusPurple,
                        accentBg = StatusPurpleBg,
                        onClick = { onNavigateTab(WorkshopTab.APPOINTMENTS) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_today_appts"
                    )
                }

                // Live Bays, Stock Alert & Net Profit Snapshot Bar
                val occupiedBays = uiState.bayOccupancy.count { it.isOccupied }
                val totalBays = uiState.bayOccupancy.size.coerceAtLeast(1)
                Card(
                    onClick = { onNavigateTab(WorkshopTab.BAYS) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_bays_revenue_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الرافعات: $occupiedBays/$totalBays  •  العملاء: ${uiState.customers.size}  •  القطع: ${uiState.inventoryParts.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (canManageExpenses) {
                                Text(
                                    text = "صافي الشهر: ${ArabicFormatters.formatCurrency(uiState.revenueAnalytics.monthNetProfit, uiState.settings.currencyLabel)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.revenueAnalytics.monthNetProfit >= 0) StatusEmerald else StatusCrimson
                                )
                            }
                            if (uiState.stats.lowStockPartsCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${uiState.stats.lowStockPartsCount} قطعة وصلت للحد الأدنى",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusAmber
                                    )
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = { onNavigateTab(WorkshopTab.FINANCE) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("dashboard_open_finance_btn")
                        ) {
                            Text("المالية والفواتير", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Standalone Experimental AI Diagnostic & Wiring Diagrams Card
                Card(
                    onClick = onOpenAiDiagnosticLab,
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_ai_lab_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = RacingOrange.copy(alpha = 0.14f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = stringResource(R.string.cd_ai_lab),
                                        tint = RacingOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "المشخص الذكي والمخططات",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = StatusBlueBg
                                    ) {
                                        Text(
                                            text = "تجريبي مستقل",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusBlue,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "تحليل أكواد الأعطال (DTC) وفحص المخططات الكهربائية • صلاح السروري",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onOpenAiDiagnosticLab,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("dashboard_open_ai_lab_btn")
                        ) {
                            Text("فتح المختبر", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Maintenance & Warranty Reminders
        if (uiState.reminders.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "تذكيرات الصيانة والضمان (${uiState.reminders.size})",
                    actionText = "عرض السجل",
                    onAction = { onNavigateTab(WorkshopTab.BAYS) }
                )
            }
            items(uiState.reminders.take(3), key = { it.id }) { rem ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (rem.isUrgent) StatusAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (rem.isUrgent) RacingOrange else StatusBlue
                            )
                            Column {
                                Text(rem.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${rem.vehicleMakeModel} — ${rem.customerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onShareReminder(rem) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("تذكير", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (uiState.repairOrders.isEmpty() && uiState.appointments.isEmpty()) {
            item {
                EmptyWorkshopState(
                    title = "ابدأ تشغيل الورشة الآن",
                    description = "يمكنك إضافة موعد أو أمر إصلاح جديد، أو تحميل بيانات ورشة هونداي وفورد التجريبية الشاملة.",
                    primaryActionLabel = stringResource(R.string.action_load_demo),
                    onPrimaryAction = onLoadDemoData,
                    secondaryActionLabel = if (canCreateRepairs) stringResource(R.string.action_new_repair) else null,
                    onSecondaryAction = if (canCreateRepairs) onOpenNewRepair else null
                )
            }
        }

        if (activeRepairs.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "السيارات قيد العمل الآن",
                    actionText = "عرض الكل (${activeRepairs.size})",
                    onAction = { onNavigateTab(WorkshopTab.REPAIRS) }
                )
            }
            items(activeRepairs.take(4), key = { "dash_repair_${it.id}" }) { order ->
                val techPhoto = uiState.technicians.firstOrNull {
                    it.name.equals(order.technicianName, ignoreCase = true)
                }?.photoPath ?: uiState.staffMembers.firstOrNull {
                    it.fullName.equals(order.technicianName, ignoreCase = true)
                }?.photoPath ?: ""
                LiveRepairSnapshotCard(
                    order = order,
                    technicianPhotoPath = techPhoto,
                    nowMillis = uiState.nowMillis,
                    canAdvance = canAdvanceStages,
                    onOpen = { onOpenRepairDetail(order) },
                    onAdvance = { stageTransitionOrderId = order.id }
                )
            }
        }

        if (upcomingAppointments.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "المواعيد القادمة",
                    actionText = "إدارة المواعيد",
                    onAction = { onNavigateTab(WorkshopTab.APPOINTMENTS) }
                )
            }
            items(upcomingAppointments, key = { "dash_appt_${it.id}" }) { appt ->
                DashboardAppointmentCard(
                    appointment = appt,
                    canConvert = canCreateRepairs,
                    onConvertToRepair = { onConvertAppointment(appt) },
                    onOpenAppointments = { onNavigateTab(WorkshopTab.APPOINTMENTS) }
                )
            }
        }
    }

    val pendingOrder = stageTransitionOrder
    val pendingTarget = pendingOrder?.stage?.nextStage()
    if (pendingOrder != null && pendingTarget != null) {
        StageTransitionDialog(
            order = pendingOrder,
            targetStage = pendingTarget,
            technicians = uiState.technicians,
            staffMembers = uiState.staffMembers,
            onDismiss = { stageTransitionOrderId = null },
            onConfirm = { stage, techName, bay ->
                onAdvanceRepairStage(pendingOrder, stage, techName, bay)
                stageTransitionOrderId = null
            }
        )
    }
}

@Composable
private fun SectionHeaderRow(title: String, actionText: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        TextButton(onClick = onAction) { Text(actionText, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun LiveRepairSnapshotCard(
    order: RepairOrderEntity,
    technicianPhotoPath: String,
    nowMillis: Long,
    canAdvance: Boolean,
    onOpen: () -> Unit,
    onAdvance: () -> Unit
) {
    val nextStage = order.stage.nextStage()
    Card(
        onClick = onOpen,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dash_repair_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = order.orderCode,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(order.vehicleMakeModel, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PriorityBadge(order.priority)
                    LicensePlateBadge(order.plateNumber)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ProfileAvatar(
                        photoPath = technicianPhotoPath,
                        displayName = order.technicianName.ifBlank { "فني" },
                        size = 24.dp
                    )
                    Text(
                        text = "الفني: ${order.technicianName.ifBlank { "غير معين" }} • ${order.bayNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (order.activeTimerStartedAt != null) {
                    val actor = order.activeTimerStaffName.ifBlank { order.technicianName.ifBlank { "الفني" } }
                    StatusBadgePill(
                        label = "يعمل: $actor",
                        fgColor = StatusEmerald,
                        bgColor = StatusEmeraldBg
                    )
                }
            }

            Text(
                text = "${order.customerName} • ${order.issueSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            StagePipelineIndicator(currentStage = order.stage)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    Text("في المرحلة ${ArabicFormatters.formatRelativeElapsed(order.stageUpdatedAt, nowMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canAdvance && nextStage != null) {
                    FilledTonalButton(
                        onClick = onAdvance,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("dash_advance_btn_${order.id}")
                    ) {
                        Text("نقل لـ ${nextStage.shortLabel}", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardAppointmentCard(
    appointment: AppointmentEntity,
    canConvert: Boolean,
    onConvertToRepair: () -> Unit,
    onOpenAppointments: () -> Unit
) {
    val (fg, bg) = appointmentStatusColors(appointment.status)
    Card(
        onClick = onOpenAppointments,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadgePill(label = appointment.status.arabicLabel, fgColor = fg, bgColor = bg)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(3.dp))
                        Text(ArabicFormatters.formatDateTime(appointment.scheduledAtMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("${appointment.vehicleMakeModel} — ${appointment.customerName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(appointment.serviceType, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canConvert) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onConvertToRepair,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("dash_convert_appt_${appointment.id}")
                ) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("استلام", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
