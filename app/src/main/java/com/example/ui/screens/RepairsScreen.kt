package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentRecordsCodec
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.media.PhotoStorageManager
import com.example.model.DistanceUnit
import com.example.model.InvoiceCalculator
import com.example.model.OdometerConverter
import com.example.model.OrderType
import com.example.model.PhotoPhase
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.WorkshopBays
import com.example.model.WorkshopOrderMatcher
import com.example.model.WorkshopPermission
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.StagePipelineIndicator
import com.example.ui.components.StageTransitionDialog
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.paymentStatusColors
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters
import com.example.util.VinDecoder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RepairsScreen(
    uiState: WorkshopUiState,
    onSearchQueryChange: (String) -> Unit,
    onStageFilterChange: (RepairStage?) -> Unit,
    onOrderTypeFilterChange: (OrderType) -> Unit,
    onNewRepairOrder: () -> Unit,
    onSelectOrder: (RepairOrderEntity) -> Unit,
    onAdvanceStage: (RepairOrderEntity, RepairStage, String, String) -> Unit,
    onConvertEstimateToOrder: (RepairOrderEntity) -> Unit,
    onShareCustomerStatus: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeType = uiState.repairOrderTypeFilter
    val typeOrders = remember(uiState.repairOrders, activeType) {
        uiState.repairOrders.filter { it.orderType == activeType }
    }
    val filtered = remember(typeOrders, uiState.repairSearchQuery, uiState.repairStageFilter, activeType) {
        val q = uiState.repairSearchQuery.trim().lowercase()
        typeOrders.filter { order ->
            val matchesStage = activeType == OrderType.ESTIMATE ||
                uiState.repairStageFilter == null ||
                order.stage == uiState.repairStageFilter
            val matchesQuery = q.isBlank() ||
                order.orderCode.lowercase().contains(q) ||
                order.customerName.lowercase().contains(q) ||
                order.vehicleMakeModel.lowercase().contains(q) ||
                order.plateNumber.lowercase().contains(q) ||
                order.vinNumber.lowercase().contains(q) ||
                order.technicianName.lowercase().contains(q) ||
                order.issueSummary.lowercase().contains(q)
            matchesStage && matchesQuery
        }
    }
    val showFinancials = uiState.hasPermission(WorkshopPermission.VIEW_FINANCIALS_INVOICES)
    val canCreateRepairs = uiState.hasPermission(WorkshopPermission.CREATE_EDIT_REPAIRS)
    val canUpdateProgress = uiState.hasPermission(WorkshopPermission.UPDATE_REPAIR_PROGRESS)
    var stageTransitionOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    val stageTransitionOrder = remember(uiState.repairOrders, stageTransitionOrderId) {
        uiState.repairOrders.find { it.id == stageTransitionOrderId }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Orders vs Estimates Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrderType.entries.forEach { type ->
                    val count = uiState.repairOrders.count { it.orderType == type }
                    FilterChip(
                        selected = activeType == type,
                        onClick = { onOrderTypeFilterChange(type) },
                        label = { Text("${type.arabicLabel} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_type_${type.name}")
                    )
                }
            }

            OutlinedTextField(
                value = uiState.repairSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث برقم الأمر، اللوحة، الشاسيه، الفني...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = MaterialTheme.colorScheme.primary)
                },
                trailingIcon = {
                    if (uiState.repairSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("repair_search_input")
            )

            if (activeType == OrderType.REPAIR_ORDER) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.repairStageFilter == null,
                        onClick = { onStageFilterChange(null) },
                        label = { Text("الكل (${typeOrders.size})") },
                        modifier = Modifier.testTag("repair_filter_all")
                    )
                    RepairStage.entries.forEach { stage ->
                        val count = typeOrders.count { it.stage == stage }
                        FilterChip(
                            selected = uiState.repairStageFilter == stage,
                            onClick = {
                                onStageFilterChange(if (uiState.repairStageFilter == stage) null else stage)
                            },
                            label = { Text("${stage.shortLabel} ($count)") },
                            modifier = Modifier.testTag("repair_filter_${stage.name}")
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                EmptyWorkshopState(
                    title = if (activeType == OrderType.ESTIMATE) "لا توجد عروض أسعار مفتوحة" else stringResource(R.string.empty_repairs_title),
                    description = if (activeType == OrderType.ESTIMATE) "أنشئ عرض سعر / كشف مبدئي للعميل وحوّله لأمر إصلاح بعد الموافقة" else stringResource(R.string.empty_repairs_desc),
                    primaryActionLabel = if (!canCreateRepairs) null else if (activeType == OrderType.ESTIMATE) "إنشاء عرض سعر" else stringResource(R.string.action_new_repair),
                    onPrimaryAction = if (canCreateRepairs) onNewRepairOrder else null,
                    icon = Icons.Rounded.Build
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { order ->
                    val techPhoto = uiState.technicians.firstOrNull {
                        it.name.equals(order.technicianName, ignoreCase = true)
                    }?.photoPath ?: uiState.staffMembers.firstOrNull {
                        it.fullName.equals(order.technicianName, ignoreCase = true)
                    }?.photoPath ?: ""
                    RepairOrderCard(
                        order = order,
                        technicianPhotoPath = techPhoto,
                        currency = uiState.settings.currencyLabel,
                        showFinancials = showFinancials,
                        canCreateRepairs = canCreateRepairs,
                        canAdvanceStage = canUpdateProgress,
                        nowMillis = uiState.nowMillis,
                        onClick = { onSelectOrder(order) },
                        onAdvance = { stageTransitionOrderId = order.id },
                        onConvertEstimate = { onConvertEstimateToOrder(order) },
                        onShareStatus = { onShareCustomerStatus(order) }
                    )
                }
            }
        }
    }

    val pendingOrder = stageTransitionOrder
    val pendingTargetStage = pendingOrder?.stage?.nextStage()
    if (pendingOrder != null && pendingTargetStage != null) {
        StageTransitionDialog(
            order = pendingOrder,
            targetStage = pendingTargetStage,
            technicians = uiState.technicians,
            staffMembers = uiState.staffMembers,
            onDismiss = { stageTransitionOrderId = null },
            onConfirm = { stage, techName, bay ->
                onAdvanceStage(pendingOrder, stage, techName, bay)
                stageTransitionOrderId = null
            }
        )
    }
}

@Composable
private fun RepairOrderCard(
    order: RepairOrderEntity,
    technicianPhotoPath: String,
    currency: String,
    showFinancials: Boolean,
    canCreateRepairs: Boolean,
    canAdvanceStage: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    onAdvance: () -> Unit,
    onConvertEstimate: () -> Unit,
    onShareStatus: () -> Unit
) {
    val tasks = remember(order.partsJson) { TaskItemsCodec.decode(order.partsJson) }
    val photos = remember(order.photosJson) { PhotoItemsCodec.decode(order.photosJson) }
    val payments = remember(order.paymentsJson) { PaymentRecordsCodec.decode(order.paymentsJson) }
    val resolvedPaid = remember(payments, order.paidAmount) {
        InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount)
    }
    val doneCount = tasks.count { it.isDone }
    val totals = remember(tasks, order.laborCost, order.discountAmount, order.taxRatePercent, resolvedPaid) {
        InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = resolvedPaid
        )
    }
    val (payFg, payBg) = paymentStatusColors(totals.computedPaymentStatus)
    val nextStage = order.stage.nextStage()
    val totalTimerMillis = order.trackedWorkMillis +
        (order.activeTimerStartedAt?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L)
    val timerRunning = order.activeTimerStartedAt != null

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (timerRunning) StatusEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = order.orderCode,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (order.orderType == OrderType.ESTIMATE) {
                        StatusBadgePill(label = "عرض سعر", fgColor = StatusBlue, bgColor = StatusBlueBg)
                    } else {
                        PriorityBadge(order.priority)
                        if (showFinancials) {
                            StatusBadgePill(label = totals.computedPaymentStatus.arabicLabel, fgColor = payFg, bgColor = payBg)
                        }
                    }
                }
                LicensePlateBadge(order.plateNumber)
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(order.vehicleMakeModel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${order.customerName} • ${order.issueSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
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
                        text = "الفني: ${order.technicianName.ifBlank { "غير معين" }} • ${order.bayNumber.ifBlank { "الورشة" }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (totalTimerMillis > 0L || timerRunning) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (timerRunning) StatusEmerald else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (timerRunning) {
                                    "${formatTimerDuration(totalTimerMillis)} (${order.activeTimerStaffName.ifBlank { order.technicianName.ifBlank { "يعمل" } }})"
                                } else {
                                    formatTimerDuration(totalTimerMillis)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = if (timerRunning) StatusEmerald else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (photos.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text(photos.size.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    if (tasks.isNotEmpty()) {
                        Text("المهام: $doneCount/${tasks.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (order.orderType == OrderType.REPAIR_ORDER) {
                StagePipelineIndicator(currentStage = order.stage)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.HourglassTop, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ArabicFormatters.formatRelativeElapsed(order.stageUpdatedAt, nowMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (showFinancials) {
                        Text(
                            text = "الإجمالي: ${ArabicFormatters.formatCurrency(totals.grandTotal, currency)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShareStatus, modifier = Modifier.testTag("share_repair_status_${order.id}")) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share_customer_status), tint = MaterialTheme.colorScheme.secondary)
                    }
                    if (order.orderType == OrderType.ESTIMATE) {
                        if (canCreateRepairs) {
                            FilledTonalButton(
                                onClick = onConvertEstimate,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("convert_estimate_${order.id}")
                            ) {
                                Text("اعتماد كأمر", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else if (nextStage != null) {
                        if (canAdvanceStage) {
                            FilledTonalButton(
                                onClick = onAdvance,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("advance_repair_${order.id}")
                            ) {
                                Text(nextStage.shortLabel, style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                                Text("مكتمل", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateRepairOrderDialog(
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    initialOrderType: OrderType = OrderType.REPAIR_ORDER,
    customers: List<CustomerEntity> = emptyList(),
    vehicles: List<VehicleEntity> = emptyList(),
    technicians: List<TechnicianEntity> = emptyList(),
    staffMembers: List<StaffMemberEntity> = emptyList(),
    existingOrders: List<RepairOrderEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (RepairOrderEntity) -> Unit,
    onMergeIntoExisting: (RepairOrderEntity, RepairOrderEntity) -> Unit = { _, _ -> }
) {
    var orderType by rememberSaveable { mutableStateOf(initialOrderType) }
    var customerName by rememberSaveable { mutableStateOf("") }
    var customerPhone by rememberSaveable { mutableStateOf("") }
    var vehicleMakeModel by rememberSaveable { mutableStateOf("") }
    var plateNumber by rememberSaveable { mutableStateOf("") }
    var vinNumber by rememberSaveable { mutableStateOf("") }
    var mileageText by rememberSaveable { mutableStateOf("") }
    var selectedOdometerUnit by rememberSaveable { mutableStateOf(distanceUnit) }
    var bayNumber by rememberSaveable { mutableStateOf(WorkshopBays.standardBays.first()) }
    var technicianName by rememberSaveable { mutableStateOf("") }
    var issueSummary by rememberSaveable { mutableStateOf("") }
    var laborCost by rememberSaveable { mutableStateOf("") }
    var isUrgent by rememberSaveable { mutableStateOf(false) }
    var fuelLevelLabel by rememberSaveable { mutableStateOf("") }
    var draftPhotosJson by rememberSaveable { mutableStateOf("[]") }
    var activePickPhase by rememberSaveable { mutableStateOf(PhotoPhase.BEFORE) }
    var replacingPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    var previewPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDraftForConflict by remember { mutableStateOf<RepairOrderEntity?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draftPhotos = remember(draftPhotosJson) { PhotoItemsCodec.decode(draftPhotosJson) }
    val previewPhoto = remember(draftPhotos, previewPhotoId) { draftPhotos.find { it.id == previewPhotoId } }
    val decodedVin = remember(vinNumber) { VinDecoder.decode(vinNumber) }
    val assigneeOptions = remember(technicians, staffMembers) {
        val seen = linkedSetOf<String>()
        buildList<Pair<String, String>> {
            technicians.filter { it.isActive }.forEach { tech ->
                val clean = tech.name.trim()
                if (clean.isNotBlank() && seen.add(clean.lowercase())) add(clean to tech.photoPath)
            }
            staffMembers.filter { !it.isSuspended }.forEach { staff ->
                val clean = staff.fullName.trim()
                if (clean.isNotBlank() && seen.add(clean.lowercase())) add(clean to staff.photoPath)
            }
        }
    }
    val matchingOpenOrder = remember(
        existingOrders,
        orderType,
        plateNumber,
        vinNumber,
        customerPhone,
        vehicleMakeModel
    ) {
        if (orderType != OrderType.REPAIR_ORDER) null
        else WorkshopOrderMatcher.findOpenOrderForVehicle(
            orders = existingOrders,
            plateNumber = plateNumber,
            vinNumber = vinNumber,
            customerPhone = customerPhone,
            vehicleMakeModel = vehicleMakeModel
        )
    }

    val saveSinglePhotoUri: (android.net.Uri, PhotoPhase) -> Unit = { uri, phase ->
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                PhotoStorageManager.savePickedPhoto(context, uri, phase).getOrNull()
            }
            if (saved != null) {
                val current = PhotoItemsCodec.decode(draftPhotosJson)
                draftPhotosJson = PhotoItemsCodec.encode(current + saved)
            }
        }
    }

    val replacePhotoWithUri: (android.net.Uri) -> Unit = { newUri ->
        val targetId = replacingPhotoId
        replacingPhotoId = null
        if (targetId != null) {
            scope.launch {
                val current = PhotoItemsCodec.decode(draftPhotosJson)
                val target = current.find { it.id == targetId } ?: return@launch
                val replacement = withContext(Dispatchers.IO) {
                    PhotoStorageManager.savePickedPhoto(context, newUri, target.phase, target.caption).getOrNull()
                }
                if (replacement != null) {
                    draftPhotosJson = PhotoItemsCodec.encode(
                        current.map { if (it.id == targetId) replacement else it }
                    )
                    if (previewPhotoId == targetId) {
                        previewPhotoId = replacement.id
                    }
                    withContext(Dispatchers.IO) {
                        PhotoStorageManager.deletePhotoFile(target.filePath)
                    }
                }
            }
        }
    }

    val launchAddCamera = rememberCameraCaptureLauncher { uri ->
        saveSinglePhotoUri(uri, activePickPhase)
    }

    val launchReplaceCamera = rememberCameraCaptureLauncher { newUri ->
        replacePhotoWithUri(newUri)
    }

    val addPhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val phase = activePickPhase
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        PhotoStorageManager.savePickedPhoto(context, uri, phase).getOrNull()
                    }
                }
                if (saved.isNotEmpty()) {
                    val current = PhotoItemsCodec.decode(draftPhotosJson)
                    draftPhotosJson = PhotoItemsCodec.encode(current + saved)
                }
            }
        }
    }

    val replacePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { newUri ->
        if (newUri != null) {
            replacePhotoWithUri(newUri)
        } else {
            replacingPhotoId = null
        }
    }

    val cleanupAndDismiss: () -> Unit = {
        val toClean = PhotoItemsCodec.decode(draftPhotosJson)
        if (toClean.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                toClean.forEach { PhotoStorageManager.deletePhotoFile(it.filePath) }
            }
        }
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = cleanupAndDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = {
            Text(if (orderType == OrderType.ESTIMATE) "إنشاء عرض سعر / كشف" else "فتح أمر إصلاح جديد")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrderType.entries.forEach { t ->
                        FilterChip(
                            selected = orderType == t,
                            onClick = { orderType = t },
                            label = { Text(t.badgeLabel) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (customers.isNotEmpty()) {
                    Text("اختيار سريع من العملاء المسجلين:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customers.take(10).forEach { cust ->
                            OutlinedButton(
                                onClick = {
                                    customerName = cust.name
                                    customerPhone = cust.phone
                                    vehicles.firstOrNull { it.customerSyncUuid == cust.syncUuid }?.let { v ->
                                        vehicleMakeModel = v.makeModel
                                        plateNumber = v.plateNumber
                                        vinNumber = v.vinNumber
                                        if (v.lastMileageKm > 0) {
                                            val displayMileage = OdometerConverter.convert(
                                                v.lastMileageKm,
                                                DistanceUnit.KM,
                                                selectedOdometerUnit
                                            )
                                            mileageText = displayMileage.toString()
                                        }
                                    }
                                    validationError = null
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(cust.name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; validationError = null },
                    label = { Text("اسم العميل *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("repair_customer_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("رقم الجوال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vinNumber,
                    onValueChange = { input ->
                        vinNumber = input.uppercase()
                        val d = VinDecoder.decode(input)
                        if (d != null && vehicleMakeModel.isBlank()) {
                            vehicleMakeModel = d.summaryLabel
                        }
                    },
                    label = { Text("رقم الشاسيه (VIN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = mileageText,
                        onValueChange = { mileageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("قراءة العداد (${selectedOdometerUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("create_mileage_input")
                    )
                    DistanceUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = selectedOdometerUnit == unit,
                            onClick = {
                                if (selectedOdometerUnit != unit) {
                                    val curr = mileageText.toIntOrNull() ?: 0
                                    if (curr > 0) {
                                        mileageText = OdometerConverter.convert(curr, selectedOdometerUnit, unit).toString()
                                    }
                                    selectedOdometerUnit = unit
                                }
                            },
                            label = { Text(unit.shortLabel) },
                            modifier = Modifier.testTag("create_odometer_unit_${unit.name}")
                        )
                    }
                }
                if (decodedVin != null) {
                    StatusBadgePill(
                        label = "VIN: ${decodedVin.summaryLabel} • ${decodedVin.regionArabic}",
                        fgColor = StatusEmerald,
                        bgColor = StatusEmeraldBg
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vehicleMakeModel,
                        onValueChange = { vehicleMakeModel = it; validationError = null },
                        label = { Text("السيارة والموديل *") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("repair_vehicle_input")
                    )
                    OutlinedTextField(
                        value = plateNumber,
                        onValueChange = { plateNumber = it },
                        label = { Text("اللوحة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                matchingOpenOrder?.let { existing ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StatusAmberBg,
                        border = BorderStroke(1.dp, StatusAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_order_inline_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFF92400E), modifier = Modifier.size(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "تنبيه: لهذه السيارة أمر إصلاح مفتوح (${existing.orderCode})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "المرحلة: ${existing.stage.arabicLabel} • ${existing.issueSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0F172A),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text("موقع العمل (الرافعة):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorkshopBays.standardBays.forEach { bay ->
                        FilterChip(selected = bayNumber == bay, onClick = { bayNumber = bay }, label = { Text(bay) })
                    }
                }

                if (assigneeOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assigneeOptions.forEach { (name, photo) ->
                            FilterChip(
                                selected = technicianName.equals(name, ignoreCase = true),
                                onClick = { technicianName = name },
                                leadingIcon = {
                                    ProfileAvatar(
                                        photoPath = photo,
                                        displayName = name,
                                        size = 20.dp
                                    )
                                },
                                label = { Text(name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = technicianName,
                    onValueChange = { technicianName = it },
                    label = { Text("اسم الفني المسؤول") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = issueSummary,
                    onValueChange = { issueSummary = it; validationError = null },
                    label = { Text("وصف العطل أو الصيانة *") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("repair_issue_input")
                )
                OutlinedTextField(
                    value = laborCost,
                    onValueChange = { laborCost = it },
                    label = { Text("أجور اليد الأولية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حالة عاجلة (أولوية قصوى)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isUrgent, onCheckedChange = { isUrgent = it })
                }

                HorizontalDivider()

                // Intake Fuel Level + Photos (Car Body, Odometer, Fuel Gauge)
                Text("مؤشر الوقود وصور الاستلام:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("فارغ E", "ربع 1/4", "نصف 1/2", "¾", "ممتلئ F").forEach { lvl ->
                        FilterChip(
                            selected = fuelLevelLabel == lvl,
                            onClick = { fuelLevelLabel = if (fuelLevelLabel == lvl) "" else lvl },
                            label = { Text(lvl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(PhotoPhase.BEFORE, PhotoPhase.ODOMETER, PhotoPhase.FUEL_GAUGE).forEach { phase ->
                        FilterChip(
                            selected = activePickPhase == phase,
                            onClick = { activePickPhase = phase },
                            label = { Text(phase.shortLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = launchAddCamera,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("create_camera_photo_btn")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp), tint = RacingOrange)
                        Spacer(Modifier.width(4.dp))
                        Text("التقاط بالكاميرا", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            addPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("create_pick_body_photos")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusBlue)
                        Spacer(Modifier.width(4.dp))
                        Text("من المعرض", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (draftPhotos.isNotEmpty()) {
                    Text(
                        "اضغط على أي صورة للاستعراض أو التغيير إذا لم تكن واضحة (${draftPhotos.size}):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(draftPhotos, key = { it.id }) { photo ->
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { previewPhotoId = photo.id }
                            ) {
                                AsyncImage(
                                    model = File(photo.filePath),
                                    contentDescription = photo.phase.arabicLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.68f),
                                    shape = RoundedCornerShape(5.dp),
                                    modifier = Modifier.align(Alignment.BottomStart).padding(3.dp)
                                ) {
                                    Text(
                                        text = photo.phase.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        val updated = draftPhotos.filterNot { it.id == photo.id }
                                        draftPhotosJson = PhotoItemsCodec.encode(updated)
                                        scope.launch(Dispatchers.IO) {
                                            PhotoStorageManager.deletePhotoFile(photo.filePath)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Close, contentDescription = "حذف", tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customerName.isBlank() || vehicleMakeModel.isBlank() || issueSummary.isBlank()) {
                        validationError = "يرجى إدخال اسم العميل والسيارة ووصف العطل"
                        return@Button
                    }
                    val km = mileageText.toIntOrNull() ?: 0
                    val intakeFuelNote = if (fuelLevelLabel.isNotBlank()) "مستوى الوقود عند الاستلام: $fuelLevelLabel" else ""
                    val draftOrder = RepairOrderEntity(
                        orderCode = "",
                        orderType = orderType,
                        customerName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        vehicleMakeModel = vehicleMakeModel.trim(),
                        plateNumber = plateNumber.trim(),
                        vinNumber = vinNumber.trim().uppercase(),
                        mileageKm = km,
                        nextServiceKm = if (km > 0) km + selectedOdometerUnit.defaultServiceInterval else 0,
                        odometerUnit = selectedOdometerUnit,
                        bayNumber = bayNumber,
                        technicianName = technicianName.trim(),
                        stage = if (orderType == OrderType.ESTIMATE) RepairStage.DIAGNOSIS else RepairStage.INTAKE,
                        priority = if (isUrgent) RepairPriority.URGENT else RepairPriority.NORMAL,
                        issueSummary = issueSummary.trim(),
                        mechanicNotes = intakeFuelNote,
                        photosJson = draftPhotosJson,
                        laborCost = laborCost.toDoubleOrNull() ?: 0.0
                    )
                    if (orderType == OrderType.REPAIR_ORDER && matchingOpenOrder != null) {
                        pendingDraftForConflict = draftOrder
                    } else {
                        onSave(draftOrder)
                    }
                },
                modifier = Modifier.testTag("save_new_repair_btn")
            ) {
                Text(if (orderType == OrderType.ESTIMATE) "حفظ عرض السعر" else "إنشاء أمر الإصلاح")
            }
        },
        dismissButton = { TextButton(onClick = cleanupAndDismiss) { Text("إلغاء") } }
    )

    val conflictExisting = matchingOpenOrder
    val pendingDraft = pendingDraftForConflict
    if (conflictExisting != null && pendingDraft != null) {
        AlertDialog(
            onDismissRequest = { pendingDraftForConflict = null },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber)
                    Text("تنبيه: يوجد أمر إصلاح مفتوح للسيارة", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "السيارة «${conflictExisting.vehicleMakeModel}» لديها أمر إصلاح مفتوح حالياً قبل التسليم:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StatusAmberBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${conflictExisting.orderCode} • ${conflictExisting.stage.arabicLabel}",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                text = conflictExisting.issueSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }
                    Text(
                        text = "هل تريد إضافة هذا الإصلاح إلى الأمر السابق أم فتح أمر إصلاح جديد مستقل؟",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            pendingDraftForConflict = null
                            onMergeIntoExisting(conflictExisting, pendingDraft)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("conflict_merge_existing_btn")
                    ) {
                        Text("إضافة للأمر السابق (${conflictExisting.orderCode})")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingDraftForConflict = null
                                onSave(pendingDraft)
                            },
                            modifier = Modifier.weight(1f).testTag("conflict_create_new_btn")
                        ) {
                            Text("فتح أمر جديد مستقل")
                        }
                        TextButton(
                            onClick = { pendingDraftForConflict = null },
                            modifier = Modifier.weight(0.6f)
                        ) {
                            Text("تراجع")
                        }
                    }
                }
            }
        )
    }

    previewPhoto?.let { photo ->
        Dialog(onDismissRequest = { previewPhotoId = null }) {
            Surface(shape = MaterialTheme.shapes.large, color = Color(0xFF0F172A), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(photo.phase.arabicLabel, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        IconButton(onClick = { previewPhotoId = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = Color.White)
                        }
                    }
                    AsyncImage(
                        model = File(photo.filePath),
                        contentDescription = photo.phase.arabicLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(340.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                replacingPhotoId = photo.id
                                launchReplaceCamera()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("كاميرا", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = {
                                replacingPhotoId = photo.id
                                replacePhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("المعرض", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val updated = draftPhotos.filterNot { it.id == photo.id }
                                draftPhotosJson = PhotoItemsCodec.encode(updated)
                                previewPhotoId = null
                                scope.launch(Dispatchers.IO) {
                                    PhotoStorageManager.deletePhotoFile(photo.filePath)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(0.8f)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("حذف", color = Color(0xFFF87171), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

internal fun formatTimerDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return String.format(java.util.Locale.US, "%02d:%02d", hours, mins)
}
