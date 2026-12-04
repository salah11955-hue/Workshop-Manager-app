package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.DistanceUnit
import com.example.model.InvoiceCalculator
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.WorkshopBays
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StagePipelineIndicator
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.paymentStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.ArabicFormatters

@Composable
fun RepairsScreen(
    uiState: WorkshopUiState,
    onSearchQueryChange: (String) -> Unit,
    onStageFilterChange: (RepairStage?) -> Unit,
    onNewRepairOrder: () -> Unit,
    onSelectOrder: (RepairOrderEntity) -> Unit,
    onAdvanceStage: (RepairOrderEntity) -> Unit,
    onShareCustomerStatus: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(
        uiState.repairOrders,
        uiState.repairSearchQuery,
        uiState.repairStageFilter
    ) {
        val q = uiState.repairSearchQuery.trim().lowercase()
        uiState.repairOrders.filter { order ->
            val matchesStage = uiState.repairStageFilter == null || order.stage == uiState.repairStageFilter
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

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.repairSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث برقم الأمر، اللوحة، الشاسيه، الفني...") },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (uiState.repairSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("repair_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.repairStageFilter == null,
                    onClick = { onStageFilterChange(null) },
                    label = { Text("الكل (${uiState.repairOrders.size})") },
                    modifier = Modifier.testTag("repair_filter_all")
                )
                RepairStage.entries.forEach { stage ->
                    val count = uiState.repairOrders.count { it.stage == stage }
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

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                EmptyWorkshopState(
                    title = stringResource(R.string.empty_repairs_title),
                    description = stringResource(R.string.empty_repairs_desc),
                    primaryActionLabel = stringResource(R.string.action_new_repair),
                    onPrimaryAction = onNewRepairOrder,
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
                    RepairOrderCard(
                        order = order,
                        currency = uiState.settings.currencyLabel,
                        nowMillis = uiState.nowMillis,
                        onClick = { onSelectOrder(order) },
                        onAdvance = { onAdvanceStage(order) },
                        onShareStatus = { onShareCustomerStatus(order) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RepairOrderCard(
    order: RepairOrderEntity,
    currency: String,
    nowMillis: Long,
    onClick: () -> Unit,
    onAdvance: () -> Unit,
    onShareStatus: () -> Unit
) {
    val tasks = remember(order.partsJson) { TaskItemsCodec.decode(order.partsJson) }
    val photos = remember(order.photosJson) { PhotoItemsCodec.decode(order.photosJson) }
    val doneCount = tasks.count { it.isDone }
    val totals = remember(tasks, order.laborCost, order.discountAmount, order.taxRatePercent, order.paidAmount) {
        InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = order.paidAmount
        )
    }
    val (payFg, payBg) = paymentStatusColors(totals.computedPaymentStatus)
    val nextStage = order.stage.nextStage()

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    PriorityBadge(order.priority)
                    StatusBadgePill(
                        label = totals.computedPaymentStatus.arabicLabel,
                        fgColor = payFg,
                        bgColor = payBg
                    )
                }
                LicensePlateBadge(order.plateNumber)
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = order.vehicleMakeModel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Engineering,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buildString {
                            append(order.bayNumber.ifBlank { "الورشة" })
                            if (order.technicianName.isNotBlank()) {
                                append(" • ")
                                append(order.technicianName)
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (photos.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = photos.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (tasks.isNotEmpty()) {
                        Text(
                            text = "المهام: $doneCount/${tasks.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            StagePipelineIndicator(currentStage = order.stage)

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ArabicFormatters.formatRelativeElapsed(order.stageUpdatedAt, nowMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "الإجمالي: ${ArabicFormatters.formatCurrency(totals.grandTotal, currency)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onShareStatus,
                        modifier = Modifier.testTag("share_repair_status_${order.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share_customer_status),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (nextStage != null) {
                        FilledTonalButton(
                            onClick = onAdvance,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("advance_repair_${order.id}")
                        ) {
                            Text(nextStage.shortLabel, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    "مكتمل",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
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
    onDismiss: () -> Unit,
    onSave: (RepairOrderEntity) -> Unit
) {
    var customerName by rememberSaveable { mutableStateOf("") }
    var customerPhone by rememberSaveable { mutableStateOf("") }
    var vehicleMakeModel by rememberSaveable { mutableStateOf("") }
    var plateNumber by rememberSaveable { mutableStateOf("") }
    var vinNumber by rememberSaveable { mutableStateOf("") }
    var mileageText by rememberSaveable { mutableStateOf("") }
    var bayNumber by rememberSaveable { mutableStateOf(WorkshopBays.standardBays.first()) }
    var technicianName by rememberSaveable { mutableStateOf("") }
    var issueSummary by rememberSaveable { mutableStateOf("") }
    var laborCost by rememberSaveable { mutableStateOf("") }
    var isUrgent by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        ),
        title = { Text("فتح أمر إصلاح جديد") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; validationError = null },
                    label = { Text("اسم العميل *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repair_customer_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("رقم الجوال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = vehicleMakeModel,
                        onValueChange = { vehicleMakeModel = it; validationError = null },
                        label = { Text("السيارة والموديل *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("repair_vehicle_input")
                    )
                    OutlinedTextField(
                        value = plateNumber,
                        onValueChange = { plateNumber = it },
                        label = { Text("اللوحة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = vinNumber,
                        onValueChange = { vinNumber = it },
                        label = { Text("الشاسيه VIN") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = mileageText,
                        onValueChange = { mileageText = it },
                        label = { Text("العداد (${distanceUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("موقع العمل (الرافعة):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorkshopBays.standardBays.forEach { bay ->
                        FilterChip(
                            selected = bayNumber == bay,
                            onClick = { bayNumber = bay },
                            label = { Text(bay) }
                        )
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repair_issue_input")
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

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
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
                    val order = RepairOrderEntity(
                        orderCode = "",
                        customerName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        vehicleMakeModel = vehicleMakeModel.trim(),
                        plateNumber = plateNumber.trim(),
                        vinNumber = vinNumber.trim(),
                        mileageKm = km,
                        nextServiceKm = if (km > 0) km + distanceUnit.defaultServiceInterval else 0,
                        bayNumber = bayNumber,
                        technicianName = technicianName.trim(),
                        stage = RepairStage.INTAKE,
                        priority = if (isUrgent) RepairPriority.URGENT else RepairPriority.NORMAL,
                        issueSummary = issueSummary.trim(),
                        laborCost = laborCost.toDoubleOrNull() ?: 0.0
                    )
                    onSave(order)
                },
                modifier = Modifier.testTag("save_new_repair_btn")
            ) {
                Text("إنشاء أمر الإصلاح")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
