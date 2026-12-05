package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CustomerEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.PackageItemsCodec
import com.example.data.local.ServicePackageEntity
import com.example.data.local.VehicleEntity
import com.example.model.DistanceUnit
import com.example.model.ServicePackageItemDto
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.util.ArabicFormatters
import com.example.util.VinDecoder

@Composable
fun CustomersAndVehiclesPanel(
    customers: List<CustomerEntity>,
    vehicles: List<VehicleEntity>,
    distanceUnit: DistanceUnit,
    canEdit: Boolean,
    canDelete: Boolean,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onSaveVehicle: (VehicleEntity) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var showAddCustomer by rememberSaveable { mutableStateOf(false) }
    var showAddVehicleForCustomerUuid by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredCustomers = remember(customers, vehicles, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) customers
        else customers.filter { c ->
            val ownedVehicles = vehicles.filter { it.customerSyncUuid == c.syncUuid }
            c.name.lowercase().contains(q) ||
                c.phone.contains(q) ||
                ownedVehicles.any {
                    it.plateNumber.lowercase().contains(q) ||
                        it.vinNumber.lowercase().contains(q) ||
                        it.makeModel.lowercase().contains(q)
                }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ملفات العملاء والمركبات (${customers.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (canEdit) {
                FilledTonalButton(
                    onClick = { showAddCustomer = true },
                    modifier = Modifier.testTag("crm_add_customer_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("عميل جديد")
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("ابحث باسم العميل، الجوال، اللوحة، أو VIN...") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredCustomers.isEmpty()) {
            Text(
                text = "لا توجد ملفات عملاء مطابقة بعد. تُحفظ ملفات العملاء تلقائياً عند فتح أي موعد أو أمر إصلاح.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            filteredCustomers.forEach { customer ->
                val ownedVehicles = vehicles.filter { it.customerSyncUuid == customer.syncUuid }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (customer.phone.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Phone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = customer.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (canEdit) {
                                    TextButton(onClick = { showAddVehicleForCustomerUuid = customer.syncUuid }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("مركبة")
                                    }
                                }
                                if (canDelete) {
                                    IconButton(onClick = { onDeleteCustomer(customer.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "حذف العميل",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        if (ownedVehicles.isNotEmpty()) {
                            HorizontalDivider()
                            ownedVehicles.forEach { v ->
                                val decodedVin = remember(v.vinNumber) { VinDecoder.decode(v.vinNumber) }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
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
                                                    Icons.Rounded.DirectionsCar,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = v.makeModel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            LicensePlateBadge(v.plateNumber)
                                        }
                                        if (v.vinNumber.isNotBlank()) {
                                            Text(
                                                text = "VIN: ${v.vinNumber}" +
                                                    if (decodedVin != null) " • ${decodedVin.summaryLabel}" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (v.lastMileageKm > 0) {
                                            Text(
                                                text = "آخر عداد مسجل: ${v.lastMileageKm} ${distanceUnit.shortLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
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

    if (showAddCustomer) {
        AddCustomerDialog(
            onDismiss = { showAddCustomer = false },
            onSave = { name, phone, notes ->
                onSaveCustomer(CustomerEntity(name = name, phone = phone, notes = notes))
                showAddCustomer = false
            }
        )
    }

    showAddVehicleForCustomerUuid?.let { custUuid ->
        AddVehicleDialog(
            distanceUnit = distanceUnit,
            onDismiss = { showAddVehicleForCustomerUuid = null },
            onSave = { makeModel, plate, vin, year, mileage ->
                onSaveVehicle(
                    VehicleEntity(
                        customerSyncUuid = custUuid,
                        makeModel = makeModel,
                        plateNumber = plate,
                        vinNumber = vin,
                        modelYear = year,
                        lastMileageKm = mileage
                    )
                )
                showAddVehicleForCustomerUuid = null
            }
        )
    }
}

@Composable
fun InventoryAndPackagesPanel(
    parts: List<InventoryPartEntity>,
    packages: List<ServicePackageEntity>,
    currency: String,
    canManageInventory: Boolean,
    canEditFinancials: Boolean,
    canDelete: Boolean,
    onSavePart: (InventoryPartEntity) -> Unit,
    onAdjustStock: (String, Int) -> Unit,
    onDeletePart: (Long) -> Unit,
    onSavePackage: (ServicePackageEntity) -> Unit,
    onDeletePackage: (Long) -> Unit,
    onSeedDefaults: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var showAddPart by rememberSaveable { mutableStateOf(false) }
    var showAddPackage by rememberSaveable { mutableStateOf(false) }

    val filteredParts = remember(parts, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) parts
        else parts.filter {
            it.name.lowercase().contains(q) ||
                it.partNumber.lowercase().contains(q) ||
                it.brand.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "مخزون قطع الغيار (${parts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (canManageInventory) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (parts.isEmpty() && packages.isEmpty()) {
                        OutlinedButton(onClick = onSeedDefaults, contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RacingOrange, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("كتالوج فورد/هونداي")
                        }
                    }
                    FilledTonalButton(
                        onClick = { showAddPart = true },
                        modifier = Modifier.testTag("inventory_add_part_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("قطعة")
                    }
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("ابحث برقم القطعة (FL-500S)، الاسم، أو الماركة...") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredParts.isEmpty()) {
            Text(
                text = "المخزون فارغ حالياً. أضف قطع غيار أو حمّل كتالوج هونداي وفورد الافتراضي.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            filteredParts.forEach { part ->
                val isLow = part.quantityOnHand <= part.minStockLevel
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isLow) StatusCrimson.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = part.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = listOf(part.partNumber, part.brand, part.category)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadgePill(
                                label = "الكمية: ${part.quantityOnHand}",
                                fgColor = if (isLow) StatusCrimson else StatusEmerald,
                                bgColor = if (isLow) StatusCrimsonBg else StatusEmeraldBg
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "سعر البيع: ${ArabicFormatters.formatCurrency(part.sellingPrice, currency)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (canEditFinancials) {
                                    Text(
                                        text = "التكلفة: ${ArabicFormatters.formatCurrency(part.costPrice, currency)} • المورد: ${part.supplierName.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (canManageInventory) {
                                    IconButton(onClick = { onAdjustStock(part.syncUuid, -1) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "إنقاص الكمية", tint = StatusCrimson)
                                    }
                                    IconButton(onClick = { onAdjustStock(part.syncUuid, +1) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "زيادة الكمية", tint = StatusEmerald)
                                    }
                                }
                                if (canDelete) {
                                    IconButton(onClick = { onDeletePart(part.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        if (isLow) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "تنبيه: الرصيد وصل للحد الأدنى (${part.minStockLevel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusAmber
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.BuildCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "باقات الصيانة الجاهزة (${packages.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (canManageInventory) {
                FilledTonalButton(onClick = { showAddPackage = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("باقة جديدة")
                }
            }
        }

        packages.forEach { pkg ->
            val items = remember(pkg.itemsJson) { PackageItemsCodec.decode(pkg.itemsJson) }
            val totalEst = items.sumOf { it.cost * it.quantity } + pkg.defaultLaborCost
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(pkg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (pkg.description.isNotBlank()) {
                            Text(pkg.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${items.size} بنود + مصنعية ${ArabicFormatters.formatCurrency(pkg.defaultLaborCost, currency)} = ${ArabicFormatters.formatCurrency(totalEst, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (canDelete) {
                        IconButton(onClick = { onDeletePackage(pkg.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddPart) {
        AddInventoryPartDialog(
            currency = currency,
            onDismiss = { showAddPart = false },
            onSave = { part ->
                onSavePart(part)
                showAddPart = false
            }
        )
    }

    if (showAddPackage) {
        AddServicePackageDialog(
            currency = currency,
            onDismiss = { showAddPackage = false },
            onSave = { pkg ->
                onSavePackage(pkg)
                showAddPackage = false
            }
        )
    }
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, notes: String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("إضافة ملف عميل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("اسم العميل *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الجوال") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    validationError = "يرجى إدخال اسم العميل"
                } else {
                    onSave(name.trim(), phone.trim(), notes.trim())
                }
            }) {
                Text("حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddVehicleDialog(
    distanceUnit: DistanceUnit,
    onDismiss: () -> Unit,
    onSave: (makeModel: String, plate: String, vin: String, year: Int, mileage: Int) -> Unit
) {
    var vin by rememberSaveable { mutableStateOf("") }
    var makeModel by rememberSaveable { mutableStateOf("") }
    var plate by rememberSaveable { mutableStateOf("") }
    var mileage by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val decoded = remember(vin) { VinDecoder.decode(vin) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("إضافة مركبة للعميل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = vin,
                    onValueChange = { input ->
                        vin = input.uppercase()
                        val d = VinDecoder.decode(input)
                        if (d != null && makeModel.isBlank()) {
                            makeModel = d.summaryLabel
                            validationError = null
                        }
                    },
                    label = { Text("رقم الشاسيه VIN (يفك الترميز تلقائياً)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (decoded != null) {
                    StatusBadgePill(
                        label = "${decoded.summaryLabel} • ${decoded.regionArabic}",
                        fgColor = StatusEmerald,
                        bgColor = StatusEmeraldBg
                    )
                }
                OutlinedTextField(value = makeModel, onValueChange = { makeModel = it; validationError = null }, label = { Text("السيارة والموديل *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = plate, onValueChange = { plate = it }, label = { Text("رقم اللوحة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = mileage,
                    onValueChange = { mileage = it },
                    label = { Text("العداد (${distanceUnit.shortLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (makeModel.isBlank()) {
                    validationError = "يرجى إدخال نوع السيارة والموديل"
                } else {
                    onSave(
                        makeModel.trim(),
                        plate.trim(),
                        vin.trim(),
                        decoded?.modelYear ?: 0,
                        mileage.toIntOrNull() ?: 0
                    )
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddInventoryPartDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (InventoryPartEntity) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var partNumber by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("Motorcraft / Hyundai Mobis") }
    var qty by rememberSaveable { mutableStateOf("5") }
    var minQty by rememberSaveable { mutableStateOf("2") }
    var cost by rememberSaveable { mutableStateOf("") }
    var sell by rememberSaveable { mutableStateOf("") }
    var supplier by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("إضافة قطعة غيار للمخزون") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("اسم القطعة *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = partNumber, onValueChange = { partNumber = it }, label = { Text("رقم القطعة (Part #)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("العلامة التجارية") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minQty, onValueChange = { minQty = it }, label = { Text("الحد الأدنى") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("سعر التكلفة ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sell, onValueChange = { sell = it }, label = { Text("سعر البيع ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("المورد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    validationError = "يرجى إدخال اسم قطعة الغيار"
                } else {
                    onSave(
                        InventoryPartEntity(
                            partNumber = partNumber.trim(),
                            name = name.trim(),
                            brand = brand.trim(),
                            quantityOnHand = qty.toIntOrNull() ?: 0,
                            minStockLevel = minQty.toIntOrNull() ?: 2,
                            costPrice = cost.toDoubleOrNull() ?: 0.0,
                            sellingPrice = sell.toDoubleOrNull() ?: 0.0,
                            supplierName = supplier.trim()
                        )
                    )
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddServicePackageDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (ServicePackageEntity) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var labor by rememberSaveable { mutableStateOf("") }
    var itemTitle by rememberSaveable { mutableStateOf("") }
    var itemCost by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = { Text("إنشاء باقة صيانة جاهزة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it; validationError = null }, label = { Text("اسم الباقة * (مثل: صيانة 20 ألف كم)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("الوصف المختصر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = labor, onValueChange = { labor = it }, label = { Text("أجور اليد الافتراضية ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = itemTitle, onValueChange = { itemTitle = it }, label = { Text("بند / قطعة رئيسية ضمن الباقة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = itemCost, onValueChange = { itemCost = it }, label = { Text("سعر البند ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    validationError = "يرجى إدخال اسم الباقة"
                } else {
                    val items = if (itemTitle.isNotBlank()) {
                        listOf(ServicePackageItemDto(itemTitle.trim(), itemCost.toDoubleOrNull() ?: 0.0))
                    } else emptyList()
                    onSave(
                        ServicePackageEntity(
                            title = title.trim(),
                            description = description.trim(),
                            defaultLaborCost = labor.toDoubleOrNull() ?: 0.0,
                            itemsJson = PackageItemsCodec.encode(items)
                        )
                    )
                }
            }) { Text("حفظ الباقة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
