package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.local.PermissionsCodec
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SyncLogEntity
import com.example.model.AppThemeMode
import com.example.model.DistanceUnit
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
import com.example.model.SyncScope
import com.example.ui.components.AvatarPickerRow
import com.example.ui.components.ProfileAvatar
import com.example.model.UserRole
import com.example.model.WorkshopPermission
import com.example.model.WorkshopSettings
import com.example.sync.SyncPreviewSummary
import com.example.ui.WorkshopUiState
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyMid
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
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
    onSwitchRole: (UserRole, String) -> Unit,
    onSwitchToStaff: (StaffMemberEntity, String) -> Unit,
    onSaveAppLockSettings: (Boolean, String) -> Unit,
    onLockAppNow: () -> Unit,
    onSaveStaffMember: (StaffMemberEntity) -> Unit,
    onUpdateStaffPassword: (Long, String) -> Unit,
    onSetStaffSuspended: (Long, Boolean) -> Unit,
    onDeleteStaffMember: (Long) -> Unit,
    onLoadDemoData: () -> Unit,
    onClearSyncLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScope by rememberSaveable { mutableStateOf(SyncScope.FULL) }
    var workshopName by rememberSaveable(uiState.settings.workshopName) {
        mutableStateOf(uiState.settings.workshopName)
    }
    var workshopTagline by rememberSaveable(uiState.settings.workshopTagline) {
        mutableStateOf(uiState.settings.workshopTagline)
    }
    var workshopAddress by rememberSaveable(uiState.settings.workshopAddress) {
        mutableStateOf(uiState.settings.workshopAddress)
    }
    var workshopPrimaryPhone by rememberSaveable(uiState.settings.workshopPrimaryPhone) {
        mutableStateOf(uiState.settings.workshopPrimaryPhone)
    }
    var workshopSecondaryPhones by rememberSaveable(uiState.settings.workshopSecondaryPhones) {
        mutableStateOf(uiState.settings.workshopSecondaryPhones)
    }
    var workshopEmail by rememberSaveable(uiState.settings.workshopEmail) {
        mutableStateOf(uiState.settings.workshopEmail)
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
    var appLockEnabledDraft by rememberSaveable(uiState.settings.appLockEnabled) {
        mutableStateOf(uiState.settings.appLockEnabled)
    }
    var adminPasswordInput by rememberSaveable { mutableStateOf("") }
    var adminPasswordConfirmInput by rememberSaveable { mutableStateOf("") }
    var showAdminPassword by rememberSaveable { mutableStateOf(false) }
    var passwordLockError by rememberSaveable { mutableStateOf<String?>(null) }

    var showPinPromptForAdmin by rememberSaveable { mutableStateOf(false) }
    var unlockAttemptPin by rememberSaveable { mutableStateOf("") }
    var showPinPromptPassword by rememberSaveable { mutableStateOf(false) }
    var staffToPromptPassword by remember { mutableStateOf<StaffMemberEntity?>(null) }
    var staffPromptPasswordText by remember { mutableStateOf("") }
    var showStaffPromptPassword by remember { mutableStateOf(false) }

    var showStaffEditorDialog by rememberSaveable { mutableStateOf(false) }
    var editingStaffMember by remember { mutableStateOf<StaffMemberEntity?>(null) }
    var staffForPasswordReset by remember { mutableStateOf<StaffMemberEntity?>(null) }
    var staffForDeleteConfirm by remember { mutableStateOf<StaffMemberEntity?>(null) }

    val canManageBackupAndSettings = uiState.hasPermission(WorkshopPermission.MANAGE_BACKUP_SYNC)
    val isAdmin = uiState.isAdminSession

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!canManageBackupAndSettings) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "الحساب الحالي (${uiState.activeDisplayName}) لا يملك صلاحية النسخ الاحتياطي وتعديل إعدادات الورشة. يمكنك تبديل الحساب من الأسفل.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Dedicated On-Device Backup & Restore Card (Direct Save to Chosen Location - No Share Sheet)
        if (canManageBackupAndSettings) {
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

        // App Lock Password & Roles Switcher Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = RacingOrange)
                            Column {
                                Text(
                                    text = "كلمة مرور التطبيق وتبديل الحسابات",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "الحساب الحالي: ${uiState.activeDisplayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        if (uiState.settings.appLockEnabled || uiState.staffMembers.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onLockAppNow,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("lock_app_now_btn")
                            ) {
                                Text("قفل الآن", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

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
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = uiState.activeStaffMember == null && uiState.settings.activeRole == role,
                                onClick = {
                                    if (role == UserRole.ADMIN &&
                                        !uiState.isAdminSession &&
                                        uiState.settings.effectiveAdminPassword.isNotBlank()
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

                    if (uiState.staffMembers.isNotEmpty()) {
                        Text(
                            text = "التبديل السريع لحساب موظف:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.staffMembers.forEach { staff ->
                                val isCurrent = uiState.activeStaffMember?.syncUuid == staff.syncUuid
                                FilterChip(
                                    selected = isCurrent,
                                    enabled = !staff.isSuspended,
                                    onClick = {
                                        if (staff.password.isNotBlank()) {
                                            staffPromptPasswordText = ""
                                            staffToPromptPassword = staff
                                        } else {
                                            onSwitchToStaff(staff, "")
                                        }
                                    },
                                    leadingIcon = {
                                        ProfileAvatar(
                                            photoPath = staff.photoPath,
                                            displayName = staff.fullName,
                                            size = 20.dp
                                        )
                                    },
                                    label = {
                                        Text(
                                            if (staff.isSuspended) "${staff.fullName} (معلّق)"
                                            else staff.fullName
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (isAdmin) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تفعيل قفل التطبيق عند التشغيل",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "يطلب كلمة مرور المدير أو الموظف عند فتح البرنامج",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appLockEnabledDraft,
                                onCheckedChange = { enabled ->
                                    appLockEnabledDraft = enabled
                                    passwordLockError = null
                                    if (!enabled) {
                                        onSaveAppLockSettings(false, adminPasswordInput)
                                    }
                                },
                                modifier = Modifier.testTag("app_lock_switch")
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = adminPasswordInput,
                                onValueChange = {
                                    adminPasswordInput = it
                                    passwordLockError = null
                                },
                                label = {
                                    Text(
                                        if (uiState.settings.effectiveAdminPassword.isBlank()) "تعيين كلمة مرور التطبيق *"
                                        else "كلمة مرور مفعّلة • أدخل جديدة للتغيير"
                                    )
                                },
                                visualTransformation = if (showAdminPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showAdminPassword = !showAdminPassword }) {
                                        Icon(
                                            imageVector = if (showAdminPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showAdminPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_password_input")
                            )

                            OutlinedTextField(
                                value = adminPasswordConfirmInput,
                                onValueChange = {
                                    adminPasswordConfirmInput = it
                                    passwordLockError = null
                                },
                                label = { Text("تكرار كلمة المرور للتأكيد") },
                                visualTransformation = if (showAdminPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showAdminPassword = !showAdminPassword }) {
                                        Icon(
                                            imageVector = if (showAdminPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showAdminPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_password_confirm_input")
                            )

                            if (!passwordLockError.isNullOrBlank()) {
                                Text(
                                    text = passwordLockError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanPass = adminPasswordInput.trim()
                                    val cleanConfirm = adminPasswordConfirmInput.trim()
                                    if (appLockEnabledDraft && cleanPass.isBlank() && uiState.settings.effectiveAdminPassword.isBlank()) {
                                        passwordLockError = "أدخل كلمة مرور أولاً"
                                        return@Button
                                    }
                                    if (cleanPass.isNotBlank() && cleanPass != cleanConfirm) {
                                        passwordLockError = "كلمتا المرور غير متطابقتين"
                                        return@Button
                                    }
                                    onSaveAppLockSettings(appLockEnabledDraft, cleanPass)
                                    adminPasswordInput = ""
                                    adminPasswordConfirmInput = ""
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_app_password_btn")
                            ) {
                                Text("حفظ كلمة مرور التطبيق")
                            }
                        }
                    }
                }
            }
        }

        // Staff & Permissions Management Card (Admin only)
        if (isAdmin) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(
                                        text = "إدارة الموظفين والصلاحيات (${uiState.staffMembers.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "إضافة فني / استقبال / مسؤول مخازن وتحديد صلاحياتهم",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingStaffMember = null
                                    showStaffEditorDialog = true
                                },
                                modifier = Modifier.testTag("add_staff_member_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("موظف")
                            }
                        }

                        if (uiState.staffMembers.isEmpty()) {
                            Text(
                                text = "لم يتم إضافة حسابات موظفين بعد. أضف موظفاً واختر دوره وصلاحياته وكلمة مروره.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            uiState.staffMembers.forEach { staff ->
                                val perms = PermissionsCodec.decode(staff.permissionsJson)
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (staff.isSuspended) StatusCrimson.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ProfileAvatar(
                                                photoPath = staff.photoPath,
                                                displayName = staff.fullName,
                                                size = 42.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = staff.fullName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${staff.role.arabicLabel.substringBefore(" (")} • ${perms.size} صلاحية" +
                                                        if (staff.phone.isNotBlank()) " • ${staff.phone}" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusBadgePill(
                                                label = if (staff.isSuspended) "معلّق مؤقتاً" else "نشط",
                                                fgColor = if (staff.isSuspended) Color(0xFF991B1B) else Color(0xFF065F46),
                                                bgColor = if (staff.isSuspended) StatusCrimsonBg else StatusEmeraldBg
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    editingStaffMember = staff
                                                    showStaffEditorDialog = true
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("edit_staff_${staff.id}")
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("الصلاحيات", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = { staffForPasswordReset = staff },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("password_staff_${staff.id}")
                                            ) {
                                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("كلمة المرور", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = { onSetStaffSuspended(staff.id, !staff.isSuspended) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("suspend_staff_${staff.id}")
                                            ) {
                                                Icon(
                                                    if (staff.isSuspended) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                                                    contentDescription = null,
                                                    tint = if (staff.isSuspended) StatusEmerald else StatusAmber,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (staff.isSuspended) "إلغاء التعليق" else "تعليق مؤقت",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            IconButton(
                                                onClick = { staffForDeleteConfirm = staff },
                                                modifier = Modifier.testTag("delete_staff_${staff.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "حذف الموظف",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Workshop Identity & App Settings
        if (canManageBackupAndSettings) {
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

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_workshop_brand_card),
                            contentDescription = stringResource(R.string.cd_workshop_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    }

                    OutlinedTextField(
                        value = workshopName,
                        onValueChange = { workshopName = it },
                        label = { Text("اسم الورشة (يظهر في الفواتير والمزامنة)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = workshopTagline,
                        onValueChange = { workshopTagline = it },
                        label = { Text("وصف الورشة (تذييل الفواتير والتقارير)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = workshopAddress,
                        onValueChange = { workshopAddress = it },
                        label = { Text("عنوان الورشة (تذييل الفواتير والتقارير)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = workshopPrimaryPhone,
                            onValueChange = { workshopPrimaryPhone = it },
                            label = { Text("الهاتف الرئيسي") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = workshopSecondaryPhones,
                            onValueChange = { workshopSecondaryPhones = it },
                            label = { Text("أرقام التواصل الإضافية") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }

                    OutlinedTextField(
                        value = workshopEmail,
                        onValueChange = { workshopEmail = it },
                        label = { Text("البريد الإلكتروني في التذييل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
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
                                        workshopTagline = workshopTagline,
                                        workshopAddress = workshopAddress,
                                        workshopPrimaryPhone = workshopPrimaryPhone,
                                        workshopSecondaryPhones = workshopSecondaryPhones,
                                        workshopEmail = workshopEmail,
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

        // Permanent Creator Attribution & About Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("creator_about_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = RacingOrange
                        )
                        Text(
                            text = "عن التطبيق والمؤسس",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text(
                        text = "ورشة خبراء هونداي • الإصدار ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "إعداد وتأسيس: صلاح السروري",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RacingOrange,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "نسألكم الدعاء له بالرحمة والمغفرة ودوام الأجر، وأن يجعل الله هذا العمل علماً نافعاً وصدقةً جاريةً لكل من يستخدمه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showPinPromptForAdmin) {
        AlertDialog(
            onDismissRequest = { showPinPromptForAdmin = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("كلمة مرور الإدارة") },
            text = {
                OutlinedTextField(
                    value = unlockAttemptPin,
                    onValueChange = { unlockAttemptPin = it },
                    label = { Text("أدخل كلمة مرور الإدارة") },
                    visualTransformation = if (showPinPromptPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPinPromptPassword = !showPinPromptPassword }) {
                            Icon(
                                imageVector = if (showPinPromptPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPinPromptPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSwitchRole(UserRole.ADMIN, unlockAttemptPin)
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

    staffToPromptPassword?.let { staff ->
        AlertDialog(
            onDismissRequest = { staffToPromptPassword = null },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("دخول ${staff.fullName}") },
            text = {
                OutlinedTextField(
                    value = staffPromptPasswordText,
                    onValueChange = { staffPromptPasswordText = it },
                    label = { Text("أدخل كلمة مرور الموظف") },
                    visualTransformation = if (showStaffPromptPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showStaffPromptPassword = !showStaffPromptPassword }) {
                            Icon(
                                imageVector = if (showStaffPromptPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showStaffPromptPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSwitchToStaff(staff, staffPromptPasswordText)
                    staffToPromptPassword = null
                }) {
                    Text("دخول")
                }
            },
            dismissButton = {
                TextButton(onClick = { staffToPromptPassword = null }) { Text("إلغاء") }
            }
        )
    }

    if (showStaffEditorDialog) {
        StaffMemberEditorDialog(
            initial = editingStaffMember,
            onDismiss = { showStaffEditorDialog = false },
            onSave = { staff ->
                onSaveStaffMember(staff)
                showStaffEditorDialog = false
            }
        )
    }

    staffForPasswordReset?.let { staff ->
        ChangeStaffPasswordDialog(
            staffName = staff.fullName,
            onDismiss = { staffForPasswordReset = null },
            onSave = { newPassword ->
                onUpdateStaffPassword(staff.id, newPassword)
                staffForPasswordReset = null
            }
        )
    }

    staffForDeleteConfirm?.let { staff ->
        AlertDialog(
            onDismissRequest = { staffForDeleteConfirm = null },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("حذف حساب موظف") },
            text = { Text("هل تريد حذف حساب «${staff.fullName}» نهائياً؟") },
            confirmButton = {
                Button(onClick = {
                    onDeleteStaffMember(staff.id)
                    staffForDeleteConfirm = null
                }) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { staffForDeleteConfirm = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun StaffMemberEditorDialog(
    initial: StaffMemberEntity?,
    onDismiss: () -> Unit,
    onSave: (StaffMemberEntity) -> Unit
) {
    val key = initial?.id ?: -1L
    var fullName by rememberSaveable(key) { mutableStateOf(initial?.fullName ?: "") }
    var phone by rememberSaveable(key) { mutableStateOf(initial?.phone ?: "") }
    var photoPath by rememberSaveable(key) { mutableStateOf(initial?.photoPath ?: "") }
    var role by rememberSaveable(key) { mutableStateOf(initial?.role ?: UserRole.TECHNICIAN) }
    var password by rememberSaveable(key) { mutableStateOf(initial?.password ?: "") }
    var confirmPassword by rememberSaveable(key) { mutableStateOf(initial?.password ?: "") }
    var showPassword by rememberSaveable(key) { mutableStateOf(false) }
    var selectedPermissions by remember(key) {
        mutableStateOf(
            if (initial != null) {
                PermissionsCodec.decode(initial.permissionsJson).toSet()
            } else {
                WorkshopPermission.defaultForRole(UserRole.TECHNICIAN)
            }
        )
    }
    var validationError by rememberSaveable(key) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = {
            Text(if (initial == null) "إضافة موظف جديد وتحديد الصلاحيات" else "تعديل بيانات وصلاحيات ${initial.fullName}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AvatarPickerRow(
                    photoPath = photoPath,
                    displayName = fullName.ifBlank { "موظف" },
                    onPhotoSaved = { photoPath = it },
                    onClearPhoto = { photoPath = "" },
                    testTagPrefix = "staff"
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; validationError = null },
                    label = { Text("اسم الموظف *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الجوال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; validationError = null },
                        label = { Text("كلمة المرور للدخول *") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; validationError = null },
                        label = { Text("تكرار كلمة المرور للتأكيد *") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_confirm_password_input")
                    )
                }

                Text("الدور الوظيفي:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                selectedPermissions = WorkshopPermission.defaultForRole(r)
                            },
                            label = { Text(r.arabicLabel.substringBefore(" (")) },
                            modifier = Modifier.testTag("staff_role_${r.name}")
                        )
                    }
                }

                HorizontalDivider()
                Text("الصلاحيات الممنوحة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                WorkshopPermission.entries.forEach { perm ->
                    val checked = perm in selectedPermissions
                    Surface(
                        onClick = {
                            selectedPermissions = if (checked) selectedPermissions - perm else selectedPermissions + perm
                        },
                        shape = MaterialTheme.shapes.small,
                        color = if (checked) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedPermissions = if (isChecked) selectedPermissions + perm else selectedPermissions - perm
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(perm.arabicLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(perm.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    if (fullName.isBlank()) {
                        validationError = "يرجى إدخال اسم الموظف"
                        return@Button
                    }
                    if (initial == null && password.isBlank()) {
                        validationError = "يرجى تعيين كلمة مرور للموظف"
                        return@Button
                    }
                    if (initial == null && password.trim() != confirmPassword.trim()) {
                        validationError = "كلمتا المرور غير متطابقتين"
                        return@Button
                    }
                    val updated = (initial ?: StaffMemberEntity(fullName = fullName.trim())).copy(
                        fullName = fullName.trim(),
                        phone = phone.trim(),
                        role = role,
                        photoPath = photoPath,
                        password = if (initial == null) password.trim() else initial.password,
                        permissionsJson = PermissionsCodec.encode(selectedPermissions.toList())
                    )
                    onSave(updated)
                },
                modifier = Modifier.testTag("save_staff_member_btn")
            ) {
                Text("حفظ الموظف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun ChangeStaffPasswordDialog(
    staffName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("تغيير كلمة مرور $staffName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; error = null },
                    label = { Text("كلمة المرور الجديدة *") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_staff_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = { Text("تكرار كلمة المرور الجديدة *") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("confirm_new_staff_password_input")
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPassword.isBlank()) {
                        error = "أدخل كلمة المرور الجديدة"
                        return@Button
                    }
                    if (newPassword.trim() != confirmPassword.trim()) {
                        error = "كلمتا المرور غير متطابقتين"
                        return@Button
                    }
                    onSave(newPassword.trim())
                },
                modifier = Modifier.testTag("confirm_staff_password_btn")
            ) {
                Text("حفظ كلمة المرور")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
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
