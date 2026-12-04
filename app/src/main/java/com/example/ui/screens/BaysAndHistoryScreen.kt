package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.local.RepairOrderEntity
import com.example.model.DistanceUnit
import com.example.ui.BayOccupancyItem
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
import com.example.util.ArabicFormatters

@Composable
fun BaysAndHistoryScreen(
    uiState: WorkshopUiState,
    onVehicleQueryChange: (String) -> Unit,
    onOpenRepairOrder: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = uiState.settings.currencyLabel
    val distanceUnit = uiState.settings.distanceUnit
    val analytics = uiState.revenueAnalytics

    val filteredVehicles = remember(uiState.vehicleHistories, uiState.vehicleSearchQuery) {
        val q = uiState.vehicleSearchQuery.trim().lowercase()
        if (q.isBlank()) {
            uiState.vehicleHistories
        } else {
            uiState.vehicleHistories.filter { v ->
                v.plateNumber.lowercase().contains(q) ||
                    v.vinNumber.lowercase().contains(q) ||
                    v.vehicleMakeModel.lowercase().contains(q) ||
                    v.customerName.lowercase().contains(q) ||
                    v.customerPhone.contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Revenue & Payments Summary
        item {
            Text(
                text = "ملخص الإيرادات والتحصيل",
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
                        title = "المستحقات المتبقية",
                        value = ArabicFormatters.formatCurrency(analytics.totalPendingReceivables, currency),
                        subtext = "${analytics.unpaidOrPartialCount} فاتورة مفتوحة",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = StatusAmber,
                        accentBg = StatusAmberBg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تحصيل اليوم: ${ArabicFormatters.formatCurrency(analytics.todayCollectedTotal, currency)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusEmerald
                        )
                        Text(
                            text = "فواتير مسددة بالكامل: ${analytics.paidOrdersCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Workshop Bay Board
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
                if (bayPair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Vehicle History & Warranties Section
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
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (uiState.vehicleSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onVehicleQueryChange("") }) {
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
                    .testTag("vehicle_history_search_input")
            )
        }

        if (filteredVehicles.isEmpty()) {
            item {
                Text(
                    text = "لا يوجد سجل مركبات مطابق حالياً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(filteredVehicles, key = { it.normalizedKey }) { group ->
                VehicleHistoryCard(
                    group = group,
                    currency = currency,
                    distanceUnit = distanceUnit,
                    onOpenOrder = onOpenRepairOrder
                )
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
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BayCard(
    bay: BayOccupancyItem,
    onOpenOrder: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstOrder = bay.activeOrders.firstOrNull()
    val isOccupied = firstOrder != null

    Card(
        onClick = { firstOrder?.let(onOpenOrder) },
        enabled = isOccupied,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isOccupied) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOccupied) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = modifier.testTag("bay_card_${bay.bayName}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bay.bayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isOccupied) StatusAmber else StatusEmerald)
                )
            }

            if (firstOrder != null) {
                val (fg, bg) = repairStageColors(firstOrder.stage)
                Text(
                    text = firstOrder.vehicleMakeModel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${firstOrder.plateNumber.ifBlank { firstOrder.orderCode }} • ${firstOrder.technicianName.ifBlank { "بدون فني" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusBadgePill(
                    label = firstOrder.stage.shortLabel,
                    fgColor = fg,
                    bgColor = bg
                )
                if (bay.activeOrders.size > 1) {
                    Text(
                        text = "+${bay.activeOrders.size - 1} سيارة أخرى",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StatusEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "شاغرة ومتاحة",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleHistoryCard(
    group: VehicleHistoryGroup,
    currency: String,
    distanceUnit: DistanceUnit,
    onOpenOrder: (RepairOrderEntity) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_history_${group.normalizedKey}")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column {
                        Text(
                            text = group.vehicleMakeModel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${group.customerName} • ${group.customerPhone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LicensePlateBadge(group.plateNumber)
            }

            if (group.vinNumber.isNotBlank() || group.latestMileageKm > 0 || group.nextServiceKm > 0) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (group.vinNumber.isNotBlank()) {
                            Text(
                                text = "رقم الشاسيه (VIN): ${group.vinNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (group.latestMileageKm > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "آخر عداد: ${group.latestMileageKm} ${distanceUnit.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            if (group.nextServiceKm > 0) {
                                Text(
                                    text = "الصيانة القادمة: ${group.nextServiceKm} ${distanceUnit.shortLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "الزيارات: ${group.orders.size} إصلاح • ${group.appointmentsCount} موعد",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "إجمالي الفواتير: ${ArabicFormatters.formatCurrency(group.totalSpent, currency)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.orders.take(4).forEach { order ->
                    val (fg, bg) = repairStageColors(order.stage)
                    Surface(
                        onClick = { onOpenOrder(order) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Build,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${order.orderCode} • ${ArabicFormatters.formatShortDate(order.startedAt)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                    )
                                }
                                Text(
                                    text = order.issueSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (order.warrantyDays > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = StatusEmerald
                                        )
                                        Text(
                                            text = "ضمان ${order.warrantyDays} يوم",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusEmerald
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusBadgePill(label = order.stage.shortLabel, fgColor = fg, bgColor = bg)
                        }
                    }
                }
            }
        }
    }
}
