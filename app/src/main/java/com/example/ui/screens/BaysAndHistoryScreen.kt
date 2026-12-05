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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.model.DistanceUnit
import com.example.model.UserRole
import com.example.ui.BayOccupancyItem
import com.example.ui.OpsSection
import com.example.ui.VehicleHistoryGroup
import com.example.ui.WorkshopUiState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.repairStageColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusCrimson
import com.example.util.ArabicFormatters

@Composable
fun BaysAndHistoryScreen(
    uiState: WorkshopUiState,
    onVehicleQueryChange: (String) -> Unit,
    onOpenRepairOrder: (RepairOrderEntity) -> Unit,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onSaveVehicle: (VehicleEntity) -> Unit,
    onSavePart: (InventoryPartEntity) -> Unit,
    onAdjustStock: (String, Int) -> Unit,
    onDeletePart: (Long) -> Unit,
    onSavePackage: (ServicePackageEntity) -> Unit,
    onDeletePackage: (Long) -> Unit,
    onSeedDefaults: () -> Unit,
    onSaveTechnician: (TechnicianEntity) -> Unit,
    onDeleteTechnician: (Long) -> Unit,
    onSaveExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf(OpsSection.BAYS_AND_PROFIT) }
    val currency = uiState.settings.currencyLabel
    val distanceUnit = uiState.settings.distanceUnit
    val analytics = uiState.revenueAnalytics
    val canManageExpenses = uiState.hasPermission(com.example.model.WorkshopPermission.MANAGE_EXPENSES_PROFITS)
    val canViewFinancials = uiState.hasPermission(com.example.model.WorkshopPermission.VIEW_FINANCIALS_INVOICES)
    val canDelete = uiState.hasPermission(com.example.model.WorkshopPermission.DELETE_RECORDS)
    val canManageInventory = uiState.hasPermission(com.example.model.WorkshopPermission.MANAGE_INVENTORY)
    val canManageCrm = uiState.hasPermission(com.example.model.WorkshopPermission.VIEW_CUSTOMERS_VEHICLES)

    val filteredVehicles = remember(uiState.vehicleHistories, uiState.vehicleSearchQuery) {
        val q = uiState.vehicleSearchQuery.trim().lowercase()
        if (q.isBlank()) uiState.vehicleHistories
        else uiState.vehicleHistories.filter { v ->
            v.plateNumber.lowercase().contains(q) ||
                v.vinNumber.lowercase().contains(q) ||
                v.vehicleMakeModel.lowercase().contains(q) ||
                v.customerName.lowercase().contains(q) ||
                v.customerPhone.contains(q)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OpsSection.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.arabicLabel) },
                    modifier = Modifier.testTag("ops_tab_${sec.name}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (activeSection) {
                OpsSection.BAYS_AND_PROFIT -> {
                    item {
                        if (canManageExpenses) {
                            Text(
                                text = "ملخص الإيرادات وصافي الربح",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RevenueMetricCard(
                                        title = "إيرادات الشهر",
                                        value = ArabicFormatters.formatCurrency(analytics.monthBilledTotal, currency),
                                        subtext = "محصّل: ${ArabicFormatters.formatCurrency(analytics.monthCollectedTotal, currency)}",
                                        icon = Icons.Rounded.Payments,
                                        accent = StatusBlue,
                                        accentBg = StatusBlueBg,
                                        modifier = Modifier.weight(1f)
                                    )
                                    RevenueMetricCard(
                                        title = "صافي الربح",
                                        value = ArabicFormatters.formatCurrency(analytics.monthNetProfit, currency),
                                        subtext = "مصاريف وقطع: ${ArabicFormatters.formatCurrency(analytics.monthExpenses + analytics.monthPartsCost, currency)}",
                                        icon = Icons.Rounded.TrendingUp,
                                        accent = if (analytics.monthNetProfit >= 0) StatusEmerald else StatusCrimson,
                                        accentBg = StatusEmeraldBg,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RevenueMetricCard(
                                        title = "المستحقات المتبقية",
                                        value = ArabicFormatters.formatCurrency(analytics.totalPendingReceivables, currency),
                                        subtext = "${analytics.unpaidOrPartialCount} فاتورة مفتوحة",
                                        icon = Icons.Rounded.AccountBalanceWallet,
                                        accent = StatusAmber,
                                        accentBg = StatusAmberBg,
                                        modifier = Modifier.weight(1f)
                                    )
                                    RevenueMetricCard(
                                        title = "تحصيل اليوم",
                                        value = ArabicFormatters.formatCurrency(analytics.todayCollectedTotal, currency),
                                        subtext = "فواتير مسددة: ${analytics.paidOrdersCount}",
                                        icon = Icons.Rounded.CheckCircle,
                                        accent = StatusEmerald,
                                        accentBg = StatusEmeraldBg,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Text(
                                        text = "التقارير المالية وصافي الأرباح مقيدة حسب صلاحيات حساب «${uiState.activeDisplayName}».",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    item {
                        val occupiedCount = uiState.bayOccupancy.count { it.isOccupied }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "لوحة إشغال الرافعات الحية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBadgePill(
                                label = "$occupiedCount / ${uiState.bayOccupancy.size} مشغولة",
                                fgColor = StatusBlue,
                                bgColor = StatusBlueBg
                            )
                        }
                    }

                    items(uiState.bayOccupancy.chunked(2), key = { row -> row.joinToString("_") { it.bayName } }) { bayPair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            bayPair.forEach { bay ->
                                BayCard(
                                    bay = bay,
                                    onOpenOrder = onOpenRepairOrder,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (bayPair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "سجل تاريخ المركبات والضمانات (${filteredVehicles.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = uiState.vehicleSearchQuery,
                            onValueChange = onVehicleQueryChange,
                            placeholder = { Text("ابحث برقم اللوحة، الشاسيه (VIN)، الموديل، العميل...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                if (uiState.vehicleSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onVehicleQueryChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vehicle_history_search_input")
                        )
                    }

                    if (filteredVehicles.isEmpty()) {
                        item {
                            Text(
                                text = "لا يوجد سجل مركبات مطابق حالياً.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(filteredVehicles, key = { it.normalizedKey }) { vehicle ->
                            VehicleHistoryCard(
                                vehicle = vehicle,
                                currency = currency,
                                distanceUnit = distanceUnit,
                                showFinancials = canViewFinancials,
                                nowMillis = uiState.nowMillis,
                                onOpenOrder = onOpenRepairOrder
                            )
                        }
                    }
                }

                OpsSection.CUSTOMERS_CRM -> {
                    item {
                        CustomersAndVehiclesPanel(
                            customers = uiState.customers,
                            vehicles = uiState.vehicles,
                            distanceUnit = distanceUnit,
                            canEdit = canManageCrm,
                            canDelete = canDelete,
                            onSaveCustomer = onSaveCustomer,
                            onDeleteCustomer = onDeleteCustomer,
                            onSaveVehicle = onSaveVehicle
                        )
                    }
                }

                OpsSection.INVENTORY_PACKAGES -> {
                    item {
                        InventoryAndPackagesPanel(
                            parts = uiState.inventoryParts,
                            packages = uiState.servicePackages,
                            currency = currency,
                            canManageInventory = canManageInventory,
                            canEditFinancials = canViewFinancials,
                            canDelete = canDelete,
                            onSavePart = onSavePart,
                            onAdjustStock = onAdjustStock,
                            onDeletePart = onDeletePart,
                            onSavePackage = onSavePackage,
                            onDeletePackage = onDeletePackage,
                            onSeedDefaults = onSeedDefaults
                        )
                    }
                }

                OpsSection.TEAM_EXPENSES -> {
                    item {
                        TeamAndExpensesPanel(
                            technicians = uiState.technicians,
                            expenses = uiState.expenses,
                            orders = uiState.repairOrders,
                            analytics = analytics,
                            currency = currency,
                            isAdmin = canManageExpenses,
                            nowMillis = uiState.nowMillis,
                            onSaveTechnician = onSaveTechnician,
                            onDeleteTechnician = onDeleteTechnician,
                            onSaveExpense = onSaveExpense,
                            onDeleteExpense = onDeleteExpense
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueMetricCard(
    title: String,
    value: String,
    subtext: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                }
            }
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold))
            Text(subtext, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BayCard(
    bay: BayOccupancyItem,
    onOpenOrder: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeOrder = bay.activeOrders.firstOrNull()
    val isOccupied = bay.isOccupied
    val borderColor = if (isOccupied) StatusAmber.copy(alpha = 0.65f) else StatusEmerald.copy(alpha = 0.55f)

    Card(
        onClick = { if (activeOrder != null) onOpenOrder(activeOrder) },
        enabled = activeOrder != null,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isOccupied) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier.testTag("bay_card_${bay.bayName}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(bay.bayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusBadgePill(
                    label = if (isOccupied) "مشغولة (${bay.activeOrders.size})" else "متاحة",
                    fgColor = if (isOccupied) StatusAmber else StatusEmerald,
                    bgColor = if (isOccupied) StatusAmberBg else StatusEmeraldBg
                )
            }

            if (activeOrder != null) {
                Text(activeOrder.vehicleMakeModel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${activeOrder.orderCode} • ${activeOrder.technicianName.ifBlank { "بدون فني" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val (fg, bg) = repairStageColors(activeOrder.stage)
                StatusBadgePill(label = activeOrder.stage.shortLabel, fgColor = fg, bgColor = bg)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(15.dp))
                    Text("جاهزة لاستقبال سيارة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun VehicleHistoryCard(
    vehicle: VehicleHistoryGroup,
    currency: String,
    distanceUnit: DistanceUnit,
    showFinancials: Boolean,
    nowMillis: Long,
    onOpenOrder: (RepairOrderEntity) -> Unit
) {
    val latestOrder = vehicle.orders.first()
    val warrantyEndMillis = latestOrder.updatedAt + latestOrder.warrantyDays * 24L * 60L * 60L * 1000L
    val underWarranty = latestOrder.warrantyDays > 0 && nowMillis <= warrantyEndMillis

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_history_${vehicle.normalizedKey}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column {
                        Text(vehicle.vehicleMakeModel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${vehicle.customerName} • ${vehicle.customerPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                LicensePlateBadge(vehicle.plateNumber)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (vehicle.latestMileageKm > 0) "${vehicle.latestMileageKm} ${distanceUnit.shortLabel}" else "العداد غير مسجل",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (vehicle.nextServiceKm > 0) {
                        Text("• القادم ${vehicle.nextServiceKm} ${distanceUnit.shortLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                if (underWarranty) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(15.dp))
                        Text("ضمان سارٍ", style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                    }
                }
            }

            if (vehicle.vinNumber.isNotBlank()) {
                Text("VIN: ${vehicle.vinNumber}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الزيارات: ${vehicle.orders.size} أمر إصلاح", style = MaterialTheme.typography.labelMedium)
                if (showFinancials) {
                    Text(
                        "إجمالي الصيانة: ${ArabicFormatters.formatCurrency(vehicle.totalSpent, currency)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            vehicle.orders.take(3).forEach { ord ->
                Surface(
                    onClick = { onOpenOrder(ord) },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("${ord.orderCode}: ${ord.issueSummary}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(ArabicFormatters.formatShortDate(ord.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
