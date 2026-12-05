package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ExpenseEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TechnicianEntity
import com.example.model.ExpenseCategory
import com.example.ui.RevenueAnalytics
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusCrimson
import com.example.util.ArabicFormatters

@Composable
fun TeamAndExpensesPanel(
    technicians: List<TechnicianEntity>,
    expenses: List<ExpenseEntity>,
    orders: List<RepairOrderEntity>,
    analytics: RevenueAnalytics,
    currency: String,
    isAdmin: Boolean,
    nowMillis: Long,
    onSaveTechnician: (TechnicianEntity) -> Unit,
    onDeleteTechnician: (Long) -> Unit,
    onSaveExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit
) {
    var showAddTech by rememberSaveable { mutableStateOf(false) }
    var showAddExpense by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Technicians Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Engineering, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("فريق الفنيين وإنتاجية العمل (${technicians.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (isAdmin) {
                FilledTonalButton(onClick = { showAddTech = true }) {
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
                val totalTrackedMillis = techOrders.sumOf { o ->
                    o.trackedWorkMillis + (o.activeTimerStartedAt?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L)
                }
                val trackedHours = totalTrackedMillis / 3_600_000.0

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(tech.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${tech.specialty} • ${tech.phone.ifBlank { "بدون هاتف" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "الأوامر: ${techOrders.size} • الساعات المسجلة: ${String.format(java.util.Locale.US, "%.1f", trackedHours)} س",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onDeleteTechnician(tech.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        if (!isAdmin) {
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
                        text = "المصروفات وتقرير صافي الربح متاحان لوضع الإدارة فقط. بدّل إلى «الإدارة» من الإعدادات للعرض.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            // Net Profit Summary Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("صافي ربح الشهر (تقديري)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("التحصيل:", style = MaterialTheme.typography.bodySmall)
                        Text(ArabicFormatters.formatCurrency(analytics.monthCollectedTotal, currency), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("تكلفة القطع المصروفة:", style = MaterialTheme.typography.bodySmall)
                        Text("- ${ArabicFormatters.formatCurrency(analytics.monthPartsCost, currency)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المصروفات التشغيلية:", style = MaterialTheme.typography.bodySmall)
                        Text("- ${ArabicFormatters.formatCurrency(analytics.monthExpenses, currency)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الصافي:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = ArabicFormatters.formatCurrency(analytics.monthNetProfit, currency),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = if (analytics.monthNetProfit >= 0) StatusEmerald else StatusCrimson
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = StatusCrimson)
                    Text("سجل المصروفات (${expenses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(onClick = { showAddExpense = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مصروف")
                }
            }

            expenses.forEach { exp ->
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${exp.category.arabicLabel} • ${ArabicFormatters.formatShortDate(exp.incurredAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "- ${ArabicFormatters.formatCurrency(exp.amount, currency)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = StatusCrimson
                        )
                        IconButton(onClick = { onDeleteExpense(exp.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddTech) {
        AddTechnicianDialog(
            currency = currency,
            onDismiss = { showAddTech = false },
            onSave = { tech ->
                onSaveTechnician(tech)
                showAddTech = false
            }
        )
    }

    if (showAddExpense) {
        AddExpenseDialog(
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
private fun AddTechnicianDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (TechnicianEntity) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var specialty by rememberSaveable { mutableStateOf("ميكانيكا وكهرباء") }
    var phone by rememberSaveable { mutableStateOf("") }
    var hourly by rememberSaveable { mutableStateOf("40") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("إضافة فني للورشة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("اسم الفني *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("التخصص (هونداي / فورد / تكييف)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الجوال") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hourly, onValueChange = { hourly = it }, label = { Text("تكلفة الساعة ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    validationError = "يرجى إدخال اسم الفني"
                } else {
                    onSave(
                        TechnicianEntity(
                            name = name.trim(),
                            specialty = specialty.trim(),
                            phone = phone.trim(),
                            hourlyCost = hourly.toDoubleOrNull() ?: 0.0
                        )
                    )
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddExpenseDialog(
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
                OutlinedTextField(value = title, onValueChange = { title = it; validationError = null }, label = { Text("وصف المصروف *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                OutlinedTextField(value = amount, onValueChange = { amount = it; validationError = null }, label = { Text("المبلغ ($currency) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("المورد أو ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                if (title.isBlank() || amt <= 0.0) {
                    validationError = "يرجى إدخال وصف المصروف ومبلغ أكبر من صفر"
                } else {
                    onSave(ExpenseEntity(title = title.trim(), category = category, amount = amt, supplierOrNote = note.trim()))
                }
            }) { Text("تسجيل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
