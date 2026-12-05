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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DamageMarkersCodec
import com.example.data.local.DviItemsCodec
import com.example.data.local.InventoryPartEntity
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.DefaultDviChecklist
import com.example.model.DistanceUnit
import com.example.model.DviCheckItem
import com.example.model.InvoiceCalculator
import com.example.model.OrderType
import com.example.model.PhotoPhase
import com.example.model.RepairStage
import com.example.model.VehicleDamageMarker
import com.example.model.WorkshopPermission
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.paymentStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters
import com.example.util.VinDecoder
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepairOrderDetailSheet(
    order: RepairOrderEntity,
    currency: String,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    activePermissions: Set<WorkshopPermission> = WorkshopPermission.entries.toSet(),
    inventoryParts: List<InventoryPartEntity> = emptyList(),
    servicePackages: List<ServicePackageEntity> = emptyList(),
    nowMillis: Long,
    vehicleVisitCount: Int,
    onDismiss: () -> Unit,
    onSetStage: (RepairStage) -> Unit,
    onToggleWorkTimer: () -> Unit,
    onConvertEstimateToOrder: () -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (String, Double) -> Unit,
    onAddInventoryPart: (InventoryPartEntity, Int) -> Unit,
    onApplyServicePackage: (ServicePackageEntity) -> Unit,
    onRemoveTask: (String) -> Unit,
    onAttachPhotos: (List<android.net.Uri>, PhotoPhase) -> Unit,
    onReplacePhoto: (photoId: String, android.net.Uri) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSaveDviAndDamage: (List<DviCheckItem>, List<VehicleDamageMarker>) -> Unit,
    onGenerateDviPdf: () -> Unit,
    onSaveBillingAndDetails: (
        notes: String,
        laborCost: Double,
        discountAmount: Double,
        taxRatePercent: Double,
        paidAmount: Double,
        vinNumber: String,
        mileageKm: Int,
        nextServiceKm: Int,
        warrantyDays: Int
    ) -> Unit,
    onGeneratePdfInvoice: () -> Unit,
    onShareStatus: () -> Unit,
    onViewVehicleHistory: () -> Unit,
    onDeleteOrder: () -> Unit
) {
    val tasks = remember(order.partsJson) { TaskItemsCodec.decode(order.partsJson) }
    val photos = remember(order.photosJson) { PhotoItemsCodec.decode(order.photosJson) }
    val savedDviBase = remember(order.dviJson) {
        val decoded = DviItemsCodec.decode(order.dviJson)
        if (decoded.isNotEmpty()) decoded else DefaultDviChecklist.standardPoints()
    }
    val savedDamageMarkers = remember(order.damageMarkersJson) { DamageMarkersCodec.decode(order.damageMarkersJson) }

    var sheetTab by rememberSaveable(order.id) { mutableStateOf(0) } // 0 = Work & Invoice, 1 = DVI & Body
    var draftDviList by remember(order.id, order.dviJson) { mutableStateOf(savedDviBase) }
    var draftDamageMarkers by remember(order.id, order.damageMarkersJson) { mutableStateOf(savedDamageMarkers) }
    var newTaskTitle by rememberSaveable(order.id) { mutableStateOf("") }
    var newTaskCost by rememberSaveable(order.id) { mutableStateOf("") }
    var selectedPhotoPhase by rememberSaveable(order.id) { mutableStateOf(PhotoPhase.BEFORE) }
    var previewPhotoId by rememberSaveable(order.id) { mutableStateOf<String?>(null) }
    var replacingPhotoId by rememberSaveable(order.id) { mutableStateOf<String?>(null) }
    var showInventoryPicker by rememberSaveable(order.id) { mutableStateOf(false) }

    var mechanicNotes by rememberSaveable(order.id) { mutableStateOf(order.mechanicNotes) }
    var laborText by rememberSaveable(order.id) {
        mutableStateOf(if (order.laborCost > 0.0) formatNumInput(order.laborCost) else "")
    }
    var discountText by rememberSaveable(order.id) {
        mutableStateOf(if (order.discountAmount > 0.0) formatNumInput(order.discountAmount) else "")
    }
    var taxText by rememberSaveable(order.id) {
        mutableStateOf(formatNumInput(order.taxRatePercent))
    }
    var paidText by rememberSaveable(order.id) {
        mutableStateOf(if (order.paidAmount > 0.0) formatNumInput(order.paidAmount) else "")
    }
    var vinText by rememberSaveable(order.id) { mutableStateOf(order.vinNumber) }
    var mileageText by rememberSaveable(order.id) {
        mutableStateOf(if (order.mileageKm > 0) order.mileageKm.toString() else "")
    }
    var nextServiceText by rememberSaveable(order.id) {
        mutableStateOf(if (order.nextServiceKm > 0) order.nextServiceKm.toString() else "")
    }
    var warrantyText by rememberSaveable(order.id) {
        mutableStateOf(order.warrantyDays.toString())
    }
    var showDeleteConfirm by rememberSaveable(order.id) { mutableStateOf(false) }
    var showUnsavedChangesDialog by rememberSaveable(order.id) { mutableStateOf(false) }

    val previewPhoto = remember(photos, previewPhotoId) { photos.find { it.id == previewPhotoId } }
    val decodedVin = remember(vinText) { VinDecoder.decode(vinText) }

    val laborVal = laborText.toDoubleOrNull() ?: 0.0
    val discountVal = discountText.toDoubleOrNull() ?: 0.0
    val taxVal = taxText.toDoubleOrNull() ?: order.taxRatePercent
    val paidVal = paidText.toDoubleOrNull() ?: 0.0

    val hasUnsavedDviChanges = draftDviList != savedDviBase || draftDamageMarkers != savedDamageMarkers
    val hasUnsavedBillingChanges = mechanicNotes != order.mechanicNotes ||
        kotlin.math.abs(laborVal - order.laborCost) > 0.01 ||
        kotlin.math.abs(discountVal - order.discountAmount) > 0.01 ||
        kotlin.math.abs(taxVal - order.taxRatePercent) > 0.01 ||
        kotlin.math.abs(paidVal - order.paidAmount) > 0.01 ||
        vinText != order.vinNumber ||
        (mileageText.toIntOrNull() ?: 0) != order.mileageKm ||
        (nextServiceText.toIntOrNull() ?: 0) != order.nextServiceKm ||
        (warrantyText.toIntOrNull() ?: order.warrantyDays) != order.warrantyDays ||
        newTaskTitle.isNotBlank()
    val hasUnsavedChanges = hasUnsavedBillingChanges || hasUnsavedDviChanges

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && hasUnsavedChanges) {
                showUnsavedChangesDialog = true
                false
            } else {
                true
            }
        }
    )

    val totals = InvoiceCalculator.calculate(
        tasks = tasks,
        laborCost = laborVal,
        discountAmount = discountVal,
        taxRatePercent = taxVal,
        paidAmount = paidVal
    )
    val (payFg, payBg) = paymentStatusColors(totals.computedPaymentStatus)
    val showFinancials = WorkshopPermission.VIEW_FINANCIALS_INVOICES in activePermissions
    val canDelete = WorkshopPermission.DELETE_RECORDS in activePermissions
    val canManageInventory = WorkshopPermission.MANAGE_INVENTORY in activePermissions
    val canUpdateProgress = WorkshopPermission.UPDATE_REPAIR_PROGRESS in activePermissions
    val totalTimerMillis = order.trackedWorkMillis +
        (order.activeTimerStartedAt?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L)
    val timerRunning = order.activeTimerStartedAt != null

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAttachPhotos(uris, selectedPhotoPhase)
        }
    }

    val replacePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { newUri ->
        val targetId = replacingPhotoId
        replacingPhotoId = null
        if (newUri != null && targetId != null) {
            onReplacePhoto(targetId, newUri)
            previewPhotoId = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (hasUnsavedChanges) showUnsavedChangesDialog = true else onDismiss()
        },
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
                    Text("${order.orderCode} • ${order.vehicleMakeModel}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${order.customerName} • ${order.customerPhone}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LicensePlateBadge(order.plateNumber)
            }

            if (order.orderType == OrderType.ESTIMATE) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusBlueBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("وضع عرض السعر / الكشف", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StatusBlue)
                            Text("عند موافقة العميل حوّله إلى أمر إصلاح فعلي", style = MaterialTheme.typography.bodySmall, color = StatusBlue)
                        }
                        Button(
                            onClick = onConvertEstimateToOrder,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusBlue, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("اعتماد")
                        }
                    }
                }
            }

            // Segmented Tabs: Work & Invoice vs DVI & Body
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sheetTab == 0,
                    onClick = { sheetTab = 0 },
                    label = { Text("العمل والقطع والفاتورة") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = sheetTab == 1,
                    onClick = { sheetTab = 1 },
                    label = { Text("فحص DVI وهيكل السيارة (${draftDamageMarkers.size})") },
                    modifier = Modifier.weight(1f)
                )
            }

            if (sheetTab == 1) {
                DviAndBodyDiagramPanel(
                    dviList = draftDviList,
                    markers = draftDamageMarkers,
                    onDviChange = { draftDviList = it },
                    onMarkersChange = { draftDamageMarkers = it },
                    onSaveDviAndDamage = onSaveDviAndDamage,
                    onExportDviPdf = onGenerateDviPdf
                )
                Spacer(modifier = Modifier.height(18.dp))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "بدء العمل: ${ArabicFormatters.formatRelativeElapsed(order.startedAt, nowMillis)} • ${order.bayNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(
                        onClick = onViewVehicleHistory,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("سجل المركبة ($vehicleVisitCount)")
                    }
                }

                // Technician Time Clock Bar
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (timerRunning) StatusEmeraldBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (timerRunning) Color(0xFF065F46) else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (timerRunning) "مؤقت الفني يعمل الآن" else "مؤقت ساعات العمل (Time Clock)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (timerRunning) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "الوقت المسجل: ${formatTimerDuration(totalTimerMillis)} (ساعة:دقيقة)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (timerRunning) Color(0xFF065F46) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canUpdateProgress) {
                            FilledTonalButton(
                                onClick = onToggleWorkTimer,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("toggle_work_timer_btn")
                            ) {
                                Icon(
                                    if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (timerRunning) "إيقاف" else "بدء")
                            }
                        }
                    }
                }

                // Instant Stage Switcher
                if (canUpdateProgress) {
                    Text("تحديث المرحلة الفوري", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RepairStage.entries.forEach { stage ->
                            FilterChip(
                                selected = order.stage == stage,
                                onClick = { onSetStage(stage) },
                                label = { Text(stage.shortLabel) },
                                modifier = Modifier.testTag("sheet_stage_${stage.name}")
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Inspection Photos (Body, Odometer, Fuel Gauge, After)
                Text("صور الاستلام والفحص والعداد والوقود (${photos.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhotoPhase.entries.forEach { phase ->
                        FilterChip(
                            selected = selectedPhotoPhase == phase,
                            onClick = { selectedPhotoPhase = phase },
                            label = { Text(phase.shortLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("attach_inspection_photos_btn")
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("إرفاق صور (${selectedPhotoPhase.arabicLabel})")
                }

                if (photos.isNotEmpty()) {
                    Text(
                        "اضغط على أي صورة للاستعراض أو التغيير إذا لم تكن جيدة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        items(photos, key = { it.id }) { photo ->
                            Box(
                                modifier = Modifier
                                    .size(108.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { previewPhotoId = photo.id }
                            ) {
                                AsyncImage(
                                    model = File(photo.filePath),
                                    contentDescription = photo.phase.arabicLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                                ) {
                                    Text(
                                        text = photo.phase.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    onClick = { onRemovePhoto(photo.id) },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_delete), tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Canned Service Packages Quick Apply
                if (servicePackages.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RacingOrange, modifier = Modifier.size(16.dp))
                        Text("تطبيق باقة صيانة جاهزة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        servicePackages.forEach { pkg ->
                            OutlinedButton(
                                onClick = { onApplyServicePackage(pkg) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(pkg.title, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Parts & Checklist + Inventory Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "القطع والأعمال المطلوبة (${tasks.count { it.isDone }}/${tasks.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (inventoryParts.isNotEmpty() && canManageInventory) {
                        FilledTonalButton(
                            onClick = { showInventoryPicker = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("pick_from_inventory_btn")
                        ) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("من المخزون", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (tasks.isEmpty()) {
                    Text("لا توجد قطع أو بنود مضافة بعد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tasks.forEach { item ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = item.isDone, onCheckedChange = { onToggleTask(item.id) })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (item.quantity > 1) "${item.title} ×${item.quantity}" else item.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                        )
                                        if (item.inventoryPartUuid != null) {
                                            Text("مخصوم من المخزون", style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                                        }
                                    }
                                    if (showFinancials) {
                                        Text(
                                            text = ArabicFormatters.formatCurrency(item.cost * item.quantity, currency),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRemoveTask(item.id) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_delete), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTaskTitle,
                        onValueChange = { newTaskTitle = it },
                        label = { Text("قطعة أو عمل يدوي") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                    if (showFinancials) {
                        OutlinedTextField(
                            value = newTaskCost,
                            onValueChange = { newTaskCost = it },
                            label = { Text("السعر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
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

                // Vehicle Technical Data & Warranty
                Text("بيانات العداد والضمان والشاسيه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = vinText,
                    onValueChange = { vinText = it.uppercase() },
                    label = { Text("رقم الشاسيه (VIN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (decodedVin != null) {
                    StatusBadgePill(
                        label = "${decodedVin.summaryLabel} • ${decodedVin.regionArabic}",
                        fgColor = StatusEmerald,
                        bgColor = StatusEmeraldBg
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mileageText,
                        onValueChange = { mileageText = it },
                        label = { Text("العداد (${distanceUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = nextServiceText,
                        onValueChange = { nextServiceText = it },
                        label = { Text("القادمة (${distanceUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = warrantyText,
                        onValueChange = { warrantyText = it },
                        label = { Text("الضمان (يوم)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                OutlinedTextField(
                    value = mechanicNotes,
                    onValueChange = { mechanicNotes = it },
                    label = { Text("ملاحظات وتقرير الفني") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (showFinancials) {
                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الفاتورة والمدفوعات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusBadgePill(label = totals.computedPaymentStatus.arabicLabel, fgColor = payFg, bgColor = payBg)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = laborText,
                            onValueChange = { laborText = it },
                            label = { Text("أجور اليد ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text("الخصم") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = taxText,
                            onValueChange = { taxText = it },
                            label = { Text("الضريبة %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it },
                            label = { Text("المبلغ المدفوع ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { paidText = formatNumInput(totals.grandTotal) },
                            modifier = Modifier.testTag("pay_full_invoice_btn")
                        ) {
                            Text("سداد كامل")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("القطع + اليد:", style = MaterialTheme.typography.bodySmall)
                                Text(ArabicFormatters.formatCurrency(totals.subtotalBeforeDiscount, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("الضريبة (${totals.taxRatePercent.toInt()}%):", style = MaterialTheme.typography.bodySmall)
                                Text(ArabicFormatters.formatCurrency(totals.taxAmount, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("الإجمالي النهائي", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    ArabicFormatters.formatCurrency(totals.grandTotal, currency),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (totals.remainingAmount > 0.01) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("المتبقي على العميل:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                                    Text(
                                        ArabicFormatters.formatCurrency(totals.remainingAmount, currency),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (newTaskTitle.isNotBlank()) {
                            onAddTask(newTaskTitle, newTaskCost.toDoubleOrNull() ?: 0.0)
                            newTaskTitle = ""
                            newTaskCost = ""
                        }
                        if (hasUnsavedDviChanges) {
                            onSaveDviAndDamage(draftDviList, draftDamageMarkers)
                        }
                        onSaveBillingAndDetails(
                            mechanicNotes,
                            laborVal,
                            discountVal,
                            taxVal,
                            paidVal,
                            vinText,
                            mileageText.toIntOrNull() ?: 0,
                            nextServiceText.toIntOrNull() ?: 0,
                            warrantyText.toIntOrNull() ?: 30
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_order_details_btn")
                ) {
                    Text("حفظ التقرير والفاتورة وإغلاق")
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showFinancials) {
                        OutlinedButton(
                            onClick = onGeneratePdfInvoice,
                            modifier = Modifier.weight(1f).testTag("share_pdf_invoice_btn")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = RacingOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (order.orderType == OrderType.ESTIMATE) "عرض سعر PDF" else "فاتورة PDF")
                        }
                    }
                    OutlinedButton(
                        onClick = onShareStatus,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إرسال الحالة")
                    }
                }

                if (canDelete) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حذف أمر الإصلاح", color = MaterialTheme.colorScheme.error)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showInventoryPicker) {
        InventoryPartPickerDialog(
            parts = inventoryParts,
            currency = currency,
            onDismiss = { showInventoryPicker = false },
            onSelect = { part, qty ->
                onAddInventoryPart(part, qty)
                showInventoryPicker = false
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
                        modifier = Modifier.fillMaxWidth().height(380.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                replacingPhotoId = photo.id
                                replacePhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تغيير الصورة")
                        }
                        OutlinedButton(
                            onClick = {
                                onRemovePhoto(photo.id)
                                previewPhotoId = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("حذف", color = Color(0xFFF87171))
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("تأكيد الحذف") },
            text = { Text("هل تريد حذف ${order.orderCode} نهائياً؟") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteOrder()
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") } }
        )
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = { Text("تعديلات غير محفوظة") },
            text = { Text("لديك بيانات أو فحص لم يُحفظ بعد في ${order.orderCode}. هل تريد الحفظ قبل الإغلاق؟") },
            confirmButton = {
                Button(onClick = {
                    if (newTaskTitle.isNotBlank()) {
                        onAddTask(newTaskTitle, newTaskCost.toDoubleOrNull() ?: 0.0)
                        newTaskTitle = ""
                        newTaskCost = ""
                    }
                    if (hasUnsavedDviChanges) {
                        onSaveDviAndDamage(draftDviList, draftDamageMarkers)
                    }
                    if (hasUnsavedBillingChanges) {
                        onSaveBillingAndDetails(
                            mechanicNotes,
                            laborVal,
                            discountVal,
                            taxVal,
                            paidVal,
                            vinText,
                            mileageText.toIntOrNull() ?: 0,
                            nextServiceText.toIntOrNull() ?: 0,
                            warrantyText.toIntOrNull() ?: 30
                        )
                    }
                    showUnsavedChangesDialog = false
                    onDismiss()
                }) { Text("حفظ وإغلاق") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        showUnsavedChangesDialog = false
                        onDismiss()
                    }) { Text("تجاهل", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { showUnsavedChangesDialog = false }) { Text("العودة") }
                }
            }
        )
    }
}

@Composable
private fun InventoryPartPickerDialog(
    parts: List<InventoryPartEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onSelect: (InventoryPartEntity, Int) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var qtyText by rememberSaveable { mutableStateOf("1") }
    val filtered = remember(parts, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) parts
        else parts.filter {
            it.name.lowercase().contains(q) || it.partNumber.lowercase().contains(q) || it.brand.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("صرف قطعة من المخزون") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("بحث برقم أو اسم القطعة") },
                        singleLine = true,
                        modifier = Modifier.weight(1.6f)
                    )
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("الكمية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Column(
                    modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filtered.forEach { part ->
                        Surface(
                            onClick = { onSelect(part, (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)) },
                            enabled = part.quantityOnHand > 0,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(part.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${part.partNumber} • المتاح: ${part.quantityOnHand}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(ArabicFormatters.formatCurrency(part.sellingPrice, currency), style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

private fun formatNumInput(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value)
}
