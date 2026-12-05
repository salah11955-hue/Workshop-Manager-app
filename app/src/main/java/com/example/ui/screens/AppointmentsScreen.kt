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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import com.example.data.local.AppointmentEntity
import com.example.model.AppointmentStatus
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.appointmentStatusColors
import com.example.util.ArabicFormatters
import java.util.Calendar

@Composable
fun AppointmentsScreen(
    uiState: WorkshopUiState,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (AppointmentStatus?) -> Unit,
    onNewAppointment: () -> Unit,
    onEditAppointment: (AppointmentEntity) -> Unit,
    onUpdateStatus: (AppointmentEntity, AppointmentStatus) -> Unit,
    onConvertToRepair: (AppointmentEntity) -> Unit,
    onDeleteAppointment: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(
        uiState.appointments,
        uiState.appointmentSearchQuery,
        uiState.appointmentStatusFilter
    ) {
        val q = uiState.appointmentSearchQuery.trim().lowercase()
        uiState.appointments.filter { appt ->
            val matchesFilter = uiState.appointmentStatusFilter == null ||
                appt.status == uiState.appointmentStatusFilter
            val matchesQuery = q.isBlank() ||
                appt.customerName.lowercase().contains(q) ||
                appt.customerPhone.contains(q) ||
                appt.vehicleMakeModel.lowercase().contains(q) ||
                appt.plateNumber.lowercase().contains(q) ||
                appt.serviceType.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val canManageAppointments = uiState.hasPermission(com.example.model.WorkshopPermission.MANAGE_APPOINTMENTS)
    val canCreateRepairs = uiState.hasPermission(com.example.model.WorkshopPermission.CREATE_EDIT_REPAIRS)
    val canDelete = uiState.hasPermission(com.example.model.WorkshopPermission.DELETE_RECORDS)
    val showFinancials = uiState.hasPermission(com.example.model.WorkshopPermission.VIEW_FINANCIALS_INVOICES)

    Column(modifier = modifier.fillMaxSize()) {
        // Search & Filter Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.appointmentSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث باسم العميل، اللوحة، السيارة...") },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (uiState.appointmentSearchQuery.isNotEmpty()) {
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
                    .testTag("appointment_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.appointmentStatusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    label = { Text("الكل (${uiState.appointments.size})") },
                    modifier = Modifier.testTag("appt_filter_all")
                )
                AppointmentStatus.entries.forEach { status ->
                    val count = uiState.appointments.count { it.status == status }
                    FilterChip(
                        selected = uiState.appointmentStatusFilter == status,
                        onClick = {
                            onStatusFilterChange(if (uiState.appointmentStatusFilter == status) null else status)
                        },
                        label = { Text("${status.arabicLabel} ($count)") },
                        modifier = Modifier.testTag("appt_filter_${status.name}")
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
                    title = stringResource(R.string.empty_appointments_title),
                    description = stringResource(R.string.empty_appointments_desc),
                    primaryActionLabel = if (canManageAppointments) stringResource(R.string.action_new_appointment) else null,
                    onPrimaryAction = if (canManageAppointments) onNewAppointment else null,
                    icon = Icons.Rounded.CalendarMonth
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { appointment ->
                    AppointmentCard(
                        appointment = appointment,
                        currency = uiState.settings.currencyLabel,
                        canEdit = canManageAppointments,
                        canDelete = canDelete,
                        canConvert = canCreateRepairs,
                        showFinancials = showFinancials,
                        onEdit = { onEditAppointment(appointment) },
                        onUpdateStatus = { onUpdateStatus(appointment, it) },
                        onConvertToRepair = { onConvertToRepair(appointment) },
                        onDelete = { onDeleteAppointment(appointment.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppointmentCard(
    appointment: AppointmentEntity,
    currency: String,
    canEdit: Boolean,
    canDelete: Boolean,
    canConvert: Boolean,
    showFinancials: Boolean,
    onEdit: () -> Unit,
    onUpdateStatus: (AppointmentStatus) -> Unit,
    onConvertToRepair: () -> Unit,
    onDelete: () -> Unit
) {
    val (fg, bg) = appointmentStatusColors(appointment.status)
    var showStatusMenu by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appointment_card_${appointment.id}")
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
                Box {
                    Surface(
                        onClick = { if (canEdit) showStatusMenu = true },
                        shape = MaterialTheme.shapes.small,
                        color = androidx.compose.ui.graphics.Color.Transparent
                    ) {
                        StatusBadgePill(
                            label = if (canEdit) "${appointment.status.arabicLabel} ▾" else appointment.status.arabicLabel,
                            fgColor = fg,
                            bgColor = bg
                        )
                    }
                    DropdownMenu(
                        expanded = showStatusMenu,
                        onDismissRequest = { showStatusMenu = false }
                    ) {
                        AppointmentStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.arabicLabel) },
                                onClick = {
                                    showStatusMenu = false
                                    onUpdateStatus(st)
                                }
                            )
                        }
                    }
                }

                LicensePlateBadge(appointment.plateNumber)
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = appointment.vehicleMakeModel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appointment.customerName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (appointment.customerPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = appointment.customerPhone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = appointment.serviceType,
                        style = MaterialTheme.typography.titleSmall
                    )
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
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = ArabicFormatters.formatDateTime(appointment.scheduledAtMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (showFinancials && appointment.estimatedCost > 0) {
                            Text(
                                text = "تقديري: ${ArabicFormatters.formatCurrency(appointment.estimatedCost, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (appointment.notes.isNotBlank()) {
                        Text(
                            text = appointment.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canEdit) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_appt_${appointment.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_appt_${appointment.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (canConvert &&
                    appointment.status != AppointmentStatus.IN_SERVICE &&
                    appointment.status != AppointmentStatus.COMPLETED &&
                    appointment.status != AppointmentStatus.CANCELLED
                ) {
                    FilledTonalButton(
                        onClick = onConvertToRepair,
                        modifier = Modifier.testTag("convert_appt_${appointment.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_convert_to_repair))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentEditorDialog(
    initial: AppointmentEntity?,
    onDismiss: () -> Unit,
    onSave: (AppointmentEntity) -> Unit
) {
    val draftKey = initial?.id ?: -1L
    var customerName by rememberSaveable(draftKey) { mutableStateOf(initial?.customerName ?: "") }
    var customerPhone by rememberSaveable(draftKey) { mutableStateOf(initial?.customerPhone ?: "") }
    var vehicleMakeModel by rememberSaveable(draftKey) { mutableStateOf(initial?.vehicleMakeModel ?: "") }
    var plateNumber by rememberSaveable(draftKey) { mutableStateOf(initial?.plateNumber ?: "") }
    var serviceType by rememberSaveable(draftKey) { mutableStateOf(initial?.serviceType ?: "") }
    var estimatedCost by rememberSaveable(draftKey) {
        mutableStateOf(
            if (initial != null && initial.estimatedCost > 0.0) initial.estimatedCost.toLong().toString() else ""
        )
    }
    var notes by rememberSaveable(draftKey) { mutableStateOf(initial?.notes ?: "") }
    var scheduledMillis by rememberSaveable(draftKey) {
        mutableStateOf(initial?.scheduledAtMillis ?: (System.currentTimeMillis() + 3600_000L))
    }
    var showDatePicker by rememberSaveable(draftKey) { mutableStateOf(false) }
    var showTimePicker by rememberSaveable(draftKey) { mutableStateOf(false) }
    var validationError by rememberSaveable(draftKey) { mutableStateOf<String?>(null) }

    val quickServices = listOf("صيانة دورية", "فحص كمبيوتر", "فرامل", "تكييف", "تبديل زيت", "كهرباء")

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        ),
        title = {
            Text(if (initial == null) "حجز موعد صيانة جديد" else "تعديل الموعد")
        },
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
                        .testTag("appt_customer_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("رقم الجوال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appt_phone_input")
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
                            .testTag("appt_vehicle_input")
                    )
                    OutlinedTextField(
                        value = plateNumber,
                        onValueChange = { plateNumber = it },
                        label = { Text("اللوحة") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("appt_plate_input")
                    )
                }

                Text(
                    text = "نوع الخدمة السريع:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickServices.forEach { preset ->
                        FilterChip(
                            selected = serviceType == preset,
                            onClick = { serviceType = preset; validationError = null },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = serviceType,
                    onValueChange = { serviceType = it; validationError = null },
                    label = { Text("الخدمة المطلوبة *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appt_service_input")
                )

                // Date & Time selection row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(ArabicFormatters.formatShortDate(scheduledMillis), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(ArabicFormatters.formatTimeOnly(scheduledMillis), maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = estimatedCost,
                    onValueChange = { estimatedCost = it },
                    label = { Text("التكلفة التقديرية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إضافية") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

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
                    if (customerName.isBlank() || vehicleMakeModel.isBlank() || serviceType.isBlank()) {
                        validationError = "يرجى إدخال اسم العميل والسيارة ونوع الخدمة"
                        return@Button
                    }
                    val cost = estimatedCost.toDoubleOrNull() ?: 0.0
                    val entity = (initial ?: AppointmentEntity(
                        customerName = "",
                        customerPhone = "",
                        vehicleMakeModel = "",
                        plateNumber = "",
                        serviceType = "",
                        scheduledAtMillis = scheduledMillis
                    )).copy(
                        customerName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        vehicleMakeModel = vehicleMakeModel.trim(),
                        plateNumber = plateNumber.trim(),
                        serviceType = serviceType.trim(),
                        scheduledAtMillis = scheduledMillis,
                        estimatedCost = cost,
                        notes = notes.trim()
                    )
                    onSave(entity)
                },
                modifier = Modifier.testTag("save_appointment_button")
            ) {
                Text("حفظ الموعد")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = scheduledMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { pickedDate ->
                        val oldCal = Calendar.getInstance().apply { timeInMillis = scheduledMillis }
                        val newCal = Calendar.getInstance().apply { timeInMillis = pickedDate }
                        newCal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                        newCal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                        scheduledMillis = newCal.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("اختيار") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduledMillis }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("تحديد وقت الموعد") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    cal.set(Calendar.HOUR_OF_DAY, timeState.hour)
                    cal.set(Calendar.MINUTE, timeState.minute)
                    scheduledMillis = cal.timeInMillis
                    showTimePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("إلغاء") }
            }
        )
    }
}
