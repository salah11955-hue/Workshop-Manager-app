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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SyncLogEntity
import com.example.model.AppThemeMode
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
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
    onShareViaQuickShareOrBluetooth: () -> Unit,
    onImportSyncFile: () -> Unit,
    onSaveBackupFile: () -> Unit,
    onExportCsvReport: () -> Unit,
    onSaveSettings: (WorkshopSettings) -> Unit,
    onLoadDemoData: () -> Unit,
    onClearSyncLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var workshopName by remember(uiState.settings.workshopName) {
        mutableStateOf(uiState.settings.workshopName)
    }
    var deviceLabel by remember(uiState.settings.deviceLabel) {
        mutableStateOf(uiState.settings.deviceLabel)
    }
    var currencyLabel by remember(uiState.settings.currencyLabel) {
        mutableStateOf(uiState.settings.currencyLabel)
    }
    var themeMode by remember(uiState.settings.themeMode) {
        mutableStateOf(uiState.settings.themeMode)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Primary Local Sync Card (Quick Share / Bluetooth)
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
                                    text = "مزامنة فورية بين أجهزة الورشة دون إنترنت",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Text(
                            text = "أرسل ملف المزامنة الذكي عبر Quick Share أو البلوتوث إلى جهاز الفني أو الاستقبال. عند استلام الملف، افتحه مباشرة لتطبيق الدمج الذكي حسب أحدث تعديل.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "المواعيد المحلية: ${uiState.appointments.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "أوامر الإصلاح: ${uiState.repairOrders.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }

                        Button(
                            onClick = onShareViaQuickShareOrBluetooth,
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_quickshare_bluetooth_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_share_sync),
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

        // Local File Backup & CSV Export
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
                        text = "النسخ الاحتياطي وتصدير التقارير",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSaveBackupFile,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_local_backup_btn")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخة JSON")
                        }
                        OutlinedButton(
                            onClick = onExportCsvReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_report_btn")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تقرير CSV")
                        }
                    }
                }
            }
        }

        // Workshop Identity & App Settings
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
                            text = "إعدادات الورشة والجهاز",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = workshopName,
                        onValueChange = { workshopName = it },
                        label = { Text("اسم الورشة (يظهر في التقارير والمزامنة)") },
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
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = currencyLabel,
                            onValueChange = { currencyLabel = it },
                            label = { Text("العملة") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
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
                                    WorkshopSettings(
                                        workshopName = workshopName,
                                        deviceLabel = deviceLabel,
                                        currencyLabel = currencyLabel,
                                        themeMode = themeMode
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
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(20.dp))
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
    var selectedMode by remember { mutableStateOf(SyncMergeMode.SMART_LATEST_WINS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Sync, contentDescription = null) },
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
                    Text(
                        "• سجلات متطابقة/أقدم سيتم تخطيها: ${preview.skippedOlderOrSame}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text("طريقة الدمج:", style = MaterialTheme.typography.labelLarge)
                SyncMergeMode.entries.forEach { mode ->
                    Surface(
                        onClick = { selectedMode = mode },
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
                                onClick = { selectedMode = mode }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.arabicLabel, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
