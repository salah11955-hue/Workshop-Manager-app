package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TechnicianEntity
import com.example.data.local.WorkTimerSessionsCodec
import com.example.ui.components.AvatarPickerRow
import com.example.ui.components.ProfileAvatar

@Composable
fun TeamAndExpensesPanel(
    technicians: List<TechnicianEntity>,
    orders: List<RepairOrderEntity>,
    currency: String,
    isAdmin: Boolean,
    nowMillis: Long,
    onSaveTechnician: (TechnicianEntity) -> Unit,
    onDeleteTechnician: (Long) -> Unit,
    onOpenFinanceScreen: () -> Unit = {}
) {
    var showTechDialog by rememberSaveable { mutableStateOf(false) }
    var editingTechId by rememberSaveable { mutableStateOf<Long?>(null) }

    val editingTech = remember(technicians, editingTechId) {
        technicians.find { it.id == editingTechId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                Icon(Icons.Rounded.Engineering, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "فريق الفنيين وإنتاجية العمل (${technicians.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (isAdmin) {
                FilledTonalButton(
                    onClick = {
                        editingTechId = null
                        showTechDialog = true
                    },
                    modifier = Modifier.testTag("add_technician_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("فني")
                }
            }
        }

        if (technicians.isEmpty()) {
            Text(
                text = "لا يوجد فنيون مسجلون بعد.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            technicians.forEach { tech ->
                val techOrders = orders.filter { it.technicianName.contains(tech.name, ignoreCase = true) }
                val loggedMillisFromSessions = orders.sumOf { o ->
                    val sessions = WorkTimerSessionsCodec.decode(o.timerLogsJson)
                    val matchingSessionsMillis = sessions
                        .filter { it.technicianName.contains(tech.name, ignoreCase = true) }
                        .sumOf { it.durationMillis }
                    val legacyMillis = if (sessions.isEmpty() && o.technicianName.contains(tech.name, ignoreCase = true)) {
                        o.trackedWorkMillis
                    } else 0L
                    val activeOwner = o.activeTimerStaffName.ifBlank { o.technicianName }
                    val runningMillis = if (o.activeTimerStartedAt != null && activeOwner.contains(tech.name, ignoreCase = true)) {
                        (nowMillis - o.activeTimerStartedAt).coerceAtLeast(0L)
                    } else 0L
                    matchingSessionsMillis + legacyMillis + runningMillis
                }
                val trackedHours = loggedMillisFromSessions / 3_600_000.0

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("technician_card_${tech.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            photoPath = tech.photoPath,
                            displayName = tech.name,
                            size = 44.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(tech.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${tech.specialty} • ${tech.phone.ifBlank { "بدون هاتف" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "الأوامر: ${techOrders.size} • الساعات المسجلة: ${String.format(java.util.Locale.US, "%.1f", trackedHours)} س",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = {
                                    editingTechId = tech.id
                                    showTechDialog = true
                                },
                                modifier = Modifier.testTag("edit_technician_${tech.id}")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل الفني", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteTechnician(tech.id) },
                                modifier = Modifier.testTag("delete_technician_${tech.id}")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الفني", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        OutlinedButton(
            onClick = onOpenFinanceScreen,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ops_open_finance_btn")
        ) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("انتقل إلى صفحة المالية للأرباح والمصروفات والفواتير")
        }
    }

    if (showTechDialog) {
        TechnicianEditorDialog(
            initial = editingTech,
            currency = currency,
            onDismiss = { showTechDialog = false },
            onSave = { tech ->
                onSaveTechnician(tech)
                showTechDialog = false
            }
        )
    }
}

@Composable
private fun TechnicianEditorDialog(
    initial: TechnicianEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (TechnicianEntity) -> Unit
) {
    val key = initial?.id ?: -1L
    var name by rememberSaveable(key) { mutableStateOf(initial?.name ?: "") }
    var specialty by rememberSaveable(key) { mutableStateOf(initial?.specialty ?: "ميكانيكا وكهرباء") }
    var phone by rememberSaveable(key) { mutableStateOf(initial?.phone ?: "") }
    var hourly by rememberSaveable(key) {
        mutableStateOf(
            if (initial != null && initial.hourlyCost > 0.0) initial.hourlyCost.toInt().toString()
            else "40"
        )
    }
    var photoPath by rememberSaveable(key) { mutableStateOf(initial?.photoPath ?: "") }
    var validationError by rememberSaveable(key) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text(if (initial == null) "إضافة فني للورشة" else "تعديل بيانات ${initial.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AvatarPickerRow(
                    photoPath = photoPath,
                    displayName = name.ifBlank { "فني" },
                    onPhotoSaved = { photoPath = it },
                    onClearPhoto = { photoPath = "" },
                    testTagPrefix = "tech"
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("اسم الفني *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tech_name_input")
                )
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("التخصص (هونداي / فورد / تكييف)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الجوال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hourly,
                    onValueChange = { hourly = it },
                    label = { Text("تكلفة الساعة ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        validationError = "يرجى إدخال اسم الفني"
                    } else {
                        onSave(
                            (initial ?: TechnicianEntity(name = name.trim())).copy(
                                name = name.trim(),
                                specialty = specialty.trim(),
                                phone = phone.trim(),
                                hourlyCost = hourly.toDoubleOrNull() ?: 0.0,
                                photoPath = photoPath
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_technician_btn")
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
