package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SyncLogEntity
import com.example.model.AppThemeMode
import com.example.model.DistanceUnit
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
import com.example.model.SyncScope
import com.example.model.WorkshopSettings
import com.example.sync.SyncPreviewSummary
import com.example.ui.WorkshopUiState
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyMid
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters

@Composable
fun SyncAndSettingsScreen(
    uiState: WorkshopUiState,
    onShareViaQuickShareOrBluetooth: (SyncScope) -> Unit,
    onImportSyncFile: () -> Unit,
    onSaveBackupFile: () -> Unit,
    onExportCsvReport: () -> Unit,
    onSaveSettings: (WorkshopSettings) -> Unit,
    onSwitchRole: (com.example.model.UserRole, String) -> Unit,
    onSaveAdminPin: (String) -> Unit,
    onLoadDemoData: () -> Unit,
    onClearSyncLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScope by rememberSaveable { mutableStateOf(SyncScope.FULL) }
    var workshopName by rememberSaveable(uiState.settings.workshopName) {
        mutableStateOf(uiState.settings.workshopName)
    }
    var deviceLabel by rememberSaveable(uiState.settings.deviceLabel) {
        mutableStateOf(uiState.settings.deviceLabel)
    }
    var currencyLabel by rememberSaveable(uiState.settings.currencyLabel) {
        mutableStateOf(uiState.settings.currencyLabel)
    }
    var taxPercentText by rememberSaveable(uiState.settings.defaultTaxPercent) {
        mutableStateOf(uiState.settings.defaultTaxPercent.toInt().toString())
    }
    var themeMode by rememberSaveable(uiState.settings.themeMode) {
        mutableStateOf(uiState.settings.themeMode)
    }
    var distanceUnit by rememberSaveable(uiState.settings.distanceUnit) {
        mutableStateOf(uiState.settings.distanceUnit)
    }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var showPinPromptForAdmin by rememberSaveable { mutableStateOf(false) }
    var unlockAttemptPin by rememberSaveable { mutableStateOf("") }

    val isTechnician = uiState.settings.activeRole == com.example.model.UserRole.TECHNICIAN

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isTechnician) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "تم إخفاء النسخ الاحتياطي والمزامنة وإعدادات الورشة في وضع «الفني». يمكنك التبديل لوضع الإدارة من الأسفل.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Dedicated On-Device Backup & Restore Card (Direct Save to Chosen Location - No Share Sheet)
        if (!isTechnician) {
            item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Save,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = "النسخ الاحتياطي والاستعادة على الجهاز",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "حفظ النسخة في المجلد الذي تختاره مباشرة دون فتح قائمة المشاركة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onSaveBackupFile,
                        enabled = !uiState.isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_local_backup_btn")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("حفظ نسخة احتياطية على الجهاز (اختيار الموقع)")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onImportSyncFile,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_device_backup_btn")
                        ) {
                            Icon(
                                Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("استعادة من الجهاز")
                        }
                        OutlinedButton(
                            onClick = onExportCsvReport,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_report_btn")
                        ) {
                            Icon(
                                Icons.Rounded.TableChart,
                                contentDescription = null,
                                tint = StatusEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("تقرير CSV")
                        }
                    }
                }
            }
        }
        // Primary Local Sync Card (Quick Share / Bluetooth + Delta Sync)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(NavyDeep, NavyMid)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(RacingOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.sync_screen_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "إرسال واستلام بين الأجهزة عبر Quick Share والبلوتوث",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "المواعيد: ${uiState.appointments.size} • العملاء: ${uiState.customers.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "الأوامر: ${uiState.repairOrders.size} • القطع: ${uiState.inventoryParts.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = if (uiState.settings.lastSyncTimestamp > 0L) {
                                        "آخر مزامنة: ${ArabicFormatters.formatDateTime(uiState.settings.lastSyncTimestamp)}"
                                    } else {
                                        "لم تُجرَ مزامنة بعد على هذا الجهاز"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Text(
                            text = "نطاق التصدير للمشاركة:",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncScope.entries.forEach { scope ->
                                FilterChip(
                                    selected = selectedScope == scope,
                                    onClick = { selectedScope = scope },
                                    label = { Text(scope.arabicLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RacingOrange,
                                        selectedLabelColor = Color.White,
                                        labelColor = Color.White.copy(alpha = 0.85f)
                                    ),
                                    modifier = Modifier.testTag("sync_scope_${scope.name}")
                                )
                            }
                        }
                        Text(
                            text = selectedScope.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )

                        Button(
                            onClick = { onShareViaQuickShareOrBluetooth(selectedScope) },
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RacingOrange,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_quickshare_bluetooth_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "مشاركة لجهاز آخر (${selectedScope.arabicLabel})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        OutlinedButton(
                            onClick = onImportSyncFile,
                            enabled = !uiState.isBusy,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_sync_file_btn")
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_import_sync))
                        }
                    }
                }
            }
        }
        }

        // Local Role & PIN Lock Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "الصلاحيات وقفل الإدارة المحلي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.settings.activeRole.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.model.UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = uiState.settings.activeRole == role,
                                onClick = {
                                    if (role == com.example.model.UserRole.ADMIN &&
                                        uiState.settings.activeRole != com.example.model.UserRole.ADMIN &&
                                        uiState.settings.adminPin.isNotBlank()
                                    ) {
                                        unlockAttemptPin = ""
                                        showPinPromptForAdmin = true
                                    } else {
                                        onSwitchRole(role, "")
                                    }
                                },
                                label = { Text(role.arabicLabel.substringBefore(" (")) },
                                modifier = Modifier.testTag("role_chip_${role.name}")
                            )
                        }
                    }

                    if (uiState.settings.activeRole == com.example.model.UserRole.ADMIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                label = {
                                    Text(
                                        if (uiState.settings.adminPin.isBlank()) "تعيين رمز PIN للإدارة (أرقام)"
                                        else "رمز PIN مفعّل • أدخل رمزاً جديداً للتغيير"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                onSaveAdminPin(pinInput)
                                pinInput = ""
                            }) {
                                Text(if (pinInput.isBlank() && uiState.settings.adminPin.isNotBlank()) "إلغاء القفل" else "حفظ PIN")
                            }
                        }
                    }
                }
            }
        }

        // Workshop Identity & App Settings
        if (!isTechnician) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "إعدادات الورشة والفوترة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = workshopName,
                        onValueChange = { workshopName = it },
                        label = { Text("اسم الورشة (يظهر في الفواتير والمزامنة)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = deviceLabel,
                            onValueChange = { deviceLabel = it },
                            label = { Text("اسم هذا الجهاز") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = currencyLabel,
                            onValueChange = { currencyLabel = it },
                            label = { Text("العملة") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        OutlinedTextField(
                            value = taxPercentText,
                            onValueChange = { taxPercentText = it },
                            label = { Text("الضريبة %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("وحدة قياس العداد:", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DistanceUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = distanceUnit == unit,
                                onClick = { distanceUnit = unit },
                                label = { Text(unit.arabicLabel) },
                                modifier = Modifier.testTag("setting_distance_${unit.name}")
                            )
                        }
                    }

                    Text("مظهر التطبيق:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { themeMode = mode },
                                label = { Text(mode.arabicLabel) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveSettings(
                                    uiState.settings.copy(
                                        workshopName = workshopName,
                                        deviceLabel = deviceLabel,
                                        currencyLabel = currencyLabel,
                                        themeMode = themeMode,
                                        distanceUnit = distanceUnit,
                                        defaultTaxPercent = taxPercentText.toDoubleOrNull() ?: 15.0
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_settings_btn")
                        ) {
                            Text("حفظ الإعدادات")
                        }
                        OutlinedButton(
                            onClick = onLoadDemoData,
                            modifier = Modifier.testTag("load_demo_data_btn")
                        ) {
                            Text("بيانات تجريبية")
                        }
                    }
                }
            }
        }

        // Sync History Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "سجل المزامنة المحلية",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (uiState.syncLogs.isNotEmpty()) {
                    TextButton(onClick = onClearSyncLogs) {
                        Text("مسح السجل")
                    }
                }
            }
        }

        if (uiState.syncLogs.isEmpty()) {
            item {
                Text(
                    text = "لا توجد عمليات تصدير أو استيراد مسجلة بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            } else {
                items(uiState.syncLogs, key = { it.id }) { log ->
                    SyncLogCard(log = log)
                }
            }
        }
    }

    if (showPinPromptForAdmin) {
        AlertDialog(
            onDismissRequest = { showPinPromptForAdmin = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("رمز PIN للإدارة") },
            text = {
                OutlinedTextField(
                    value = unlockAttemptPin,
                    onValueChange = { unlockAttemptPin = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("أدخل رمز الإدارة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSwitchRole(com.example.model.UserRole.ADMIN, unlockAttemptPin)
                    showPinPromptForAdmin = false
                }) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinPromptForAdmin = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SyncLogCard(log: SyncLogEntity) {
    val isExport = log.direction == SyncDirection.EXPORT
    val accent = if (isExport) StatusBlue else StatusEmerald
    val bg = if (isExport) StatusBlueBg else StatusEmeraldBg

    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isExport) Icons.Rounded.Share else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${log.direction.arabicLabel} • ${log.channel}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${log.peerDeviceName} — ${log.detailsSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = ArabicFormatters.formatDateTime(log.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SyncPreviewDialog(
    preview: SyncPreviewSummary,
    onDismiss: () -> Unit,
    onConfirm: (SyncMergeMode) -> Unit
) {
    val isPartialBundle = preview.bundle.syncScope != SyncScope.FULL.name
    var selectedMode by rememberSaveable { mutableStateOf(SyncMergeMode.SMART_LATEST_WINS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        icon = {
            Icon(
                Icons.Rounded.Sync,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = { Text(stringResource(R.string.sync_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "المصدر: ${preview.bundle.sourceDevice} (${preview.bundle.workshopName})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "تاريخ التصدير: ${ArabicFormatters.formatDateTime(preview.bundle.exportedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "ملخص التغييرات المكتشفة:",
                    style = MaterialTheme.typography.labelLarge
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("• مواعيد جديدة: ${preview.newAppointments}", style = MaterialTheme.typography.bodyMedium)
                    Text("• مواعيد محدّثة: ${preview.updatedAppointments}", style = MaterialTheme.typography.bodyMedium)
                    Text("• أوامر إصلاح جديدة: ${preview.newRepairOrders}", style = MaterialTheme.typography.bodyMedium)
                    Text("• أوامر إصلاح محدّثة: ${preview.updatedRepairOrders}", style = MaterialTheme.typography.bodyMedium)
                    if (preview.additionalRecordsCount > 0) {
                        Text("• سجلات العملاء والمخزون والمصاريف: ${preview.additionalRecordsCount}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "• سجلات متطابقة/أقدم سيتم تخطيها: ${preview.skippedOlderOrSame}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isPartialBundle) {
                    Text(
                        text = "تنبيه: هذا ملف مزامنة جزئية، لذا يتم تطبيق «الدمج الذكي» فقط لحماية سجلات العملاء والمخزون.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                HorizontalDivider()

                Text("طريقة الدمج:", style = MaterialTheme.typography.labelLarge)
                SyncMergeMode.entries.forEach { mode ->
                    val modeAllowed = !isPartialBundle || mode == SyncMergeMode.SMART_LATEST_WINS
                    Surface(
                        onClick = { if (modeAllowed) selectedMode = mode },
                        enabled = modeAllowed,
                        shape = MaterialTheme.shapes.small,
                        color = if (selectedMode == mode) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        else Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedMode == mode,
                                enabled = modeAllowed,
                                onClick = { if (modeAllowed) selectedMode = mode }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    mode.arabicLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (modeAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (modeAllowed) 1f else 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                modifier = Modifier.testTag("confirm_sync_import_btn")
            ) {
                Text(stringResource(R.string.sync_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sync_cancel))
            }
        }
    )
}
