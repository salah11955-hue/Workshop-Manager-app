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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentRecordsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.ExpenseCategory
import com.example.model.InvoiceCalculator
import com.example.model.OrderType
import com.example.model.PaymentStatus
import com.example.model.WorkshopPermission
import com.example.ui.WorkshopUiState
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.paymentStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters

private enum class FinanceSectionFilter(val arabicLabel: String) {
    ALL("الكل"),
    PROFITS_EXPENSES("الأرباح والمصروفات"),
    INVOICES_ARCHIVE("الفواتير وإعادة الطباعة")
}

private enum class InvoiceArchiveFilter(val arabicLabel: String) {
    ALL("كل الفواتير"),
    PAID("مدفوع بالكامل"),
    PARTIAL("دفع جزئي"),
    UNPAID("غير مدفوع"),
    ESTIMATES("عروض الأسعار")
}

@Composable
fun FinanceAndInvoicesScreen(
    uiState: WorkshopUiState,
    onOpenOrder: (RepairOrderEntity) -> Unit,
    onReprintInvoicePdf: (RepairOrderEntity) -> Unit,
    onReprintDviPdf: (RepairOrderEntity) -> Unit,
    onSaveExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf(FinanceSectionFilter.ALL) }
    var invoiceFilter by rememberSaveable { mutableStateOf(InvoiceArchiveFilter.ALL) }
    var invoiceQuery by rememberSaveable { mutableStateOf("") }
    var showAddExpense by rememberSaveable { mutableStateOf(false) }

    val canManageExpenses = uiState.hasPermission(WorkshopPermission.MANAGE_EXPENSES_PROFITS)
    val canViewFinancials = uiState.hasPermission(WorkshopPermission.VIEW_FINANCIALS_INVOICES)
    val canDelete = uiState.hasPermission(WorkshopPermission.DELETE_RECORDS)
    val currency = uiState.settings.currencyLabel
    val analytics = uiState.revenueAnalytics

    val filteredInvoices = remember(uiState.repairOrders, invoiceFilter, invoiceQuery) {
        val q = invoiceQuery.trim().lowercase()
        uiState.repairOrders
            .sortedByDescending { it.startedAt }
            .filter { order ->
                val payments = PaymentRecordsCodec.decode(order.paymentsJson)
                val resolvedPaid = InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount)
                val totals = InvoiceCalculator.calculate(
                    tasks = TaskItemsCodec.decode(order.partsJson),
                    laborCost = order.laborCost,
                    discountAmount = order.discountAmount,
                    taxRatePercent = order.taxRatePercent,
                    paidAmount = resolvedPaid
                )
                val matchesFilter = when (invoiceFilter) {
                    InvoiceArchiveFilter.ALL -> true
                    InvoiceArchiveFilter.PAID -> order.orderType == OrderType.REPAIR_ORDER && totals.computedPaymentStatus == PaymentStatus.PAID
                    InvoiceArchiveFilter.PARTIAL -> order.orderType == OrderType.REPAIR_ORDER && totals.computedPaymentStatus == PaymentStatus.PARTIAL
                    InvoiceArchiveFilter.UNPAID -> order.orderType == OrderType.REPAIR_ORDER && totals.computedPaymentStatus == PaymentStatus.UNPAID
                    InvoiceArchiveFilter.ESTIMATES -> order.orderType == OrderType.ESTIMATE
                }
                val matchesQuery = q.isBlank() ||
                    order.orderCode.lowercase().contains(q) ||
                    order.customerName.lowercase().contains(q) ||
                    order.customerPhone.contains(q) ||
                    order.plateNumber.lowercase().contains(q) ||
                    order.vehicleMakeModel.lowercase().contains(q)
                matchesFilter && matchesQuery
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
            FinanceSectionFilter.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.arabicLabel) },
                    modifier = Modifier.testTag("finance_sec_${sec.name}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeSection == FinanceSectionFilter.ALL || activeSection == FinanceSectionFilter.PROFITS_EXPENSES) {
                item {
                    if (!canManageExpenses) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "ملف الأرباح والمصروفات مقيد حسب صلاحيات حساب «${uiState.activeDisplayName}».",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "ملف الأرباح والتدفق المالي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FinanceMetricCard(
                                    title = "إيرادات الشهر",
                                    value = ArabicFormatters.formatCurrency(analytics.monthBilledTotal, currency),
                                    subtext = "المحصّل: ${ArabicFormatters.formatCurrency(analytics.monthCollectedTotal, currency)}",
                                    icon = Icons.Rounded.Payments,
                                    accent = StatusBlue,
                                    accentBg = StatusBlueBg,
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMetricCard(
                                    title = "صافي الربح",
                                    value = ArabicFormatters.formatCurrency(analytics.monthNetProfit, currency),
                                    subtext = "قطع ومصاريف: ${ArabicFormatters.formatCurrency(analytics.monthPartsCost + analytics.monthExpenses, currency)}",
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
                                FinanceMetricCard(
                                    title = "المستحقات الآجلة",
                                    value = ArabicFormatters.formatCurrency(analytics.totalPendingReceivables, currency),
                                    subtext = "${analytics.unpaidOrPartialCount} فاتورة مفتوحة",
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    accent = StatusAmber,
                                    accentBg = StatusAmberBg,
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMetricCard(
                                    title = "تحصيل اليوم",
                                    value = ArabicFormatters.formatCurrency(analytics.todayCollectedTotal, currency),
                                    subtext = "فواتير مسددة: ${analytics.paidOrdersCount}",
                                    icon = Icons.Rounded.CheckCircle,
                                    accent = StatusEmerald,
                                    accentBg = StatusEmeraldBg,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("تفصيل صافي ربح الشهر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("إجمالي التحصيل:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            ArabicFormatters.formatCurrency(analytics.monthCollectedTotal, currency),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("تكلفة القطع المصروفة:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "- ${ArabicFormatters.formatCurrency(analytics.monthPartsCost, currency)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("المصروفات التشغيلية:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "- ${ArabicFormatters.formatCurrency(analytics.monthExpenses, currency)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                        )
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("صافي الربح:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = ArabicFormatters.formatCurrency(analytics.monthNetProfit, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = if (analytics.monthNetProfit >= 0) StatusEmerald else StatusCrimson
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (canManageExpenses) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = StatusCrimson)
                                Text(
                                    text = "سجل المصروفات (${uiState.expenses.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            FilledTonalButton(
                                onClick = { showAddExpense = true },
                                modifier = Modifier.testTag("finance_add_expense_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مصروف")
                            }
                        }
                    }

                    if (uiState.expenses.isEmpty()) {
                        item {
                            Text(
                                text = "لا توجد مصروفات مسجلة حالياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(uiState.expenses.sortedByDescending { it.incurredAt }, key = { "exp_${it.id}" }) { exp ->
                            Card(
                                shape = MaterialTheme.shapes.small,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("finance_expense_card_${exp.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${exp.category.arabicLabel} • ${ArabicFormatters.formatShortDate(exp.incurredAt)}" +
                                                if (exp.supplierOrNote.isNotBlank()) " • ${exp.supplierOrNote}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "- ${ArabicFormatters.formatCurrency(exp.amount, currency)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = StatusCrimson
                                    )
                                    if (canDelete) {
                                        IconButton(
                                            onClick = { onDeleteExpense(exp.id) },
                                            modifier = Modifier.testTag("finance_delete_expense_${exp.id}")
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف المصروف", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (activeSection == FinanceSectionFilter.ALL || activeSection == FinanceSectionFilter.INVOICES_ARCHIVE) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "أرشيف الفواتير وإعادة الطباعة (${filteredInvoices.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (!canViewFinancials) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "استعراض الفواتير وإعادة الطباعة مقيد حسب صلاحيات حساب «${uiState.activeDisplayName}».",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = invoiceQuery,
                                onValueChange = { invoiceQuery = it },
                                placeholder = { Text("ابحث برقم الفاتورة، العميل، اللوحة، السيارة...") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    if (invoiceQuery.isNotEmpty()) {
                                        IconButton(onClick = { invoiceQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("finance_invoice_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InvoiceArchiveFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = invoiceFilter == f,
                                        onClick = { invoiceFilter = f },
                                        label = { Text(f.arabicLabel) },
                                        modifier = Modifier.testTag("finance_inv_filter_${f.name}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredInvoices.isEmpty()) {
                        item {
                            EmptyWorkshopState(
                                title = "لا توجد فواتير مطابقة",
                                description = "جرب تغيير كلمات البحث أو فلتر حالة الدفع لعرض الفواتير السابقة."
                            )
                        }
                    } else {
                        items(filteredInvoices, key = { "inv_${it.id}" }) { order ->
                            val techPhoto = remember(order.technicianName, uiState.technicians, uiState.staffMembers) {
                                uiState.technicians.firstOrNull { it.name.equals(order.technicianName, ignoreCase = true) }?.photoPath
                                    ?: uiState.staffMembers.firstOrNull { it.fullName.equals(order.technicianName, ignoreCase = true) }?.photoPath
                                    ?: ""
                            }
                            InvoiceArchiveCard(
                                order = order,
                                technicianPhotoPath = techPhoto,
                                currency = currency,
                                onOpenOrder = { onOpenOrder(order) },
                                onReprintInvoicePdf = { onReprintInvoicePdf(order) },
                                onReprintDviPdf = { onReprintDviPdf(order) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        FinanceAddExpenseDialog(
            currency = currency,
            onDismiss = { showAddExpense = false },
            onSave = { exp ->
                onSaveExpense(exp)
                showAddExpense = false
            }
        )
    }
}

@Composable
private fun FinanceMetricCard(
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
private fun InvoiceArchiveCard(
    order: RepairOrderEntity,
    technicianPhotoPath: String,
    currency: String,
    onOpenOrder: () -> Unit,
    onReprintInvoicePdf: () -> Unit,
    onReprintDviPdf: () -> Unit
) {
    val tasks = remember(order.partsJson) { TaskItemsCodec.decode(order.partsJson) }
    val payments = remember(order.paymentsJson) { PaymentRecordsCodec.decode(order.paymentsJson) }
    val resolvedPaid = InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount)
    val totals = remember(tasks, order.laborCost, order.discountAmount, order.taxRatePercent, resolvedPaid) {
        InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = resolvedPaid
        )
    }
    val (payFg, payBg) = paymentStatusColors(totals.computedPaymentStatus)

    Card(
        onClick = onOpenOrder,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_invoice_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Text(
                        text = order.orderCode,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusBadgePill(
                        label = order.orderType.badgeLabel,
                        fgColor = MaterialTheme.colorScheme.secondary,
                        bgColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    StatusBadgePill(
                        label = totals.computedPaymentStatus.arabicLabel,
                        fgColor = payFg,
                        bgColor = payBg
                    )
                }
                Text(
                    text = ArabicFormatters.formatShortDate(order.startedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.vehicleMakeModel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${order.customerName} • ${order.customerPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LicensePlateBadge(order.plateNumber)
            }

            if (order.technicianName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProfileAvatar(
                        photoPath = technicianPhotoPath,
                        displayName = order.technicianName,
                        size = 24.dp
                    )
                    Text(
                        text = "الفني: ${order.technicianName} (${order.bayNumber})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الإجمالي شامل الضريبة:", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = ArabicFormatters.formatCurrency(totals.grandTotal, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المدفوع (${if (payments.isNotEmpty()) "${payments.size} دفعات" else "دفعة"}):", style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                        Text(
                            text = ArabicFormatters.formatCurrency(totals.paidAmount, currency),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = StatusEmerald
                        )
                    }
                    if (totals.remainingAmount > 0.01) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المتبقي:", style = MaterialTheme.typography.labelSmall, color = StatusCrimson)
                            Text(
                                text = ArabicFormatters.formatCurrency(totals.remainingAmount, currency),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = StatusCrimson
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onReprintInvoicePdf,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("reprint_invoice_btn_${order.id}")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إعادة طباعة الفاتورة PDF", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onReprintDviPdf,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("reprint_dvi_btn_${order.id}")
                ) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تقرير الفحص PDF", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onOpenOrder,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("فتح التفاصيل")
                }
            }
        }
    }
}

@Composable
private fun FinanceAddExpenseDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntity) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ExpenseCategory.PARTS_PURCHASE) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("تسجيل مصروف تشغيلي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("وصف المصروف *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.arabicLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; validationError = null },
                    label = { Text("المبلغ ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("المورد أو ملاحظات") },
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
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (title.isBlank() || amt <= 0.0) {
                        validationError = "يرجى إدخال وصف المصروف ومبلغ أكبر من صفر"
                    } else {
                        onSave(
                            ExpenseEntity(
                                title = title.trim(),
                                category = category,
                                amount = amt,
                                supplierOrNote = note.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_expense_btn")
            ) { Text("تسجيل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
