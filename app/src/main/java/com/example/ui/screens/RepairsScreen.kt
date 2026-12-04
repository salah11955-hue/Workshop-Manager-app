package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StagePipelineIndicator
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
                placeholder = { Text("ابحث برقم الأمر، اللوحة، الفني، السيارة...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
                trailingIcon = {
                    if (uiState.repairSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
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
    val doneCount = tasks.count { it.isDone }
    val totalCost = tasks.sumOf { it.cost } + order.laborCost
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                if (tasks.isNotEmpty()) {
                    Text(
                        text = "المهام: $doneCount/${tasks.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                        text = "الإجمالي: ${ArabicFormatters.formatCurrency(totalCost, currency)}",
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
                            contentDescription = stringResource(R.string.action_share_customer_status)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepairOrderDetailSheet(
    order: RepairOrderEntity,
    currency: String,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onSetStage: (RepairStage) -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (String, Double) -> Unit,
    onRemoveTask: (String) -> Unit,
    onSaveNotesAndLabor: (String, Double) -> Unit,
    onShareStatus: () -> Unit,
    onDeleteOrder: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tasks = remember(order.partsJson) { TaskItemsCodec.decode(order.partsJson) }
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskCost by remember { mutableStateOf("") }
    var mechanicNotes by remember(order.id, order.mechanicNotes) { mutableStateOf(order.mechanicNotes) }
    var laborText by remember(order.id, order.laborCost) {
        mutableStateOf(if (order.laborCost > 0.0) order.laborCost.toLong().toString() else "")
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val partsTotal = tasks.sumOf { it.cost }
    val laborVal = laborText.toDoubleOrNull() ?: order.laborCost
    val grandTotal = partsTotal + laborVal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.orderCode} • ${order.vehicleMakeModel}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${order.customerName} • ${order.customerPhone}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LicensePlateBadge(order.plateNumber)
            }

            Text(
                text = "بدء العمل: ${ArabicFormatters.formatRelativeElapsed(order.startedAt, nowMillis)} • ${order.bayNumber} • ${order.technicianName.ifBlank { "بدون فني" }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            // Instant Stage Switcher
            Text(
                text = "تحديث المرحلة الفوري",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RepairStage.entries.forEach { stage ->
                    FilterChip(
                        selected = order.stage == stage,
                        onClick = { onSetStage(stage) },
                        label = { Text(stage.shortLabel) },
                        modifier = Modifier.testTag("sheet_stage_${stage.name}")
                    )
                }
            }

            HorizontalDivider()

            // Parts & Checklist
            Text(
                text = "القطع والأعمال المطلوبة (${tasks.count { it.isDone }}/${tasks.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (tasks.isEmpty()) {
                Text(
                    text = "لا توجد قطع أو بنود مضافة بعد",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tasks.forEach { item ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isDone,
                                    onCheckedChange = { onToggleTask(item.id) }
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = ArabicFormatters.formatCurrency(item.cost, currency),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = { onRemoveTask(item.id) }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Add new part/task inline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTaskTitle,
                    onValueChange = { newTaskTitle = it },
                    label = { Text("قطعة أو عمل جديد") },
                    singleLine = true,
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = newTaskCost,
                    onValueChange = { newTaskCost = it },
                    label = { Text("السعر") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                FilledTonalButton(
                    onClick = {
                        if (newTaskTitle.isNotBlank()) {
                            onAddTask(newTaskTitle, newTaskCost.toDoubleOrNull() ?: 0.0)
                            newTaskTitle = ""
                            newTaskCost = ""
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("add_task_item_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_item))
                }
            }

            HorizontalDivider()

            // Labor & Mechanic Notes
            OutlinedTextField(
                value = laborText,
                onValueChange = { laborText = it },
                label = { Text("أجور اليد / المصنعية ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = mechanicNotes,
                onValueChange = { mechanicNotes = it },
                label = { Text("ملاحظات وتقرير الفني") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "التكلفة الإجمالية التقديرية",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = ArabicFormatters.formatCurrency(grandTotal, currency),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveNotesAndLabor(mechanicNotes, laborVal)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_order_details_btn")
                ) {
                    Text("حفظ التقرير")
                }
                OutlinedButton(
                    onClick = onShareStatus,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إرسال للعميل")
                }
            }

            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("حذف أمر الإصلاح", color = MaterialTheme.colorScheme.error)
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("تأكيد الحذف") },
            text = { Text("هل تريد حذف أمر الإصلاح ${order.orderCode} نهائياً؟") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteOrder()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun CreateRepairOrderDialog(
    onDismiss: () -> Unit,
    onSave: (RepairOrderEntity) -> Unit
) {
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var vehicleMakeModel by remember { mutableStateOf("") }
    var plateNumber by remember { mutableStateOf("") }
    var bayNumber by remember { mutableStateOf("رافعة 1") }
    var technicianName by remember { mutableStateOf("") }
    var issueSummary by remember { mutableStateOf("") }
    var laborCost by remember { mutableStateOf("") }
    var isUrgent by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val bays = listOf("رافعة 1", "رافعة 2", "رافعة 3", "قسم الكهرباء", "الفحص السريع")

    AlertDialog(
        onDismissRequest = onDismiss,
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

                Text("موقع العمل (الرافعة):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bays.forEach { bay ->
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
                    val order = RepairOrderEntity(
                        orderCode = "",
                        customerName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        vehicleMakeModel = vehicleMakeModel.trim(),
                        plateNumber = plateNumber.trim(),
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
