package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppointmentEntity
import com.example.model.AppThemeMode
import com.example.sync.WorkshopSyncManager
import com.example.ui.WorkshopTab
import com.example.ui.WorkshopUiEvent
import com.example.ui.WorkshopViewModel
import com.example.ui.screens.AppointmentEditorDialog
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.BaysAndHistoryScreen
import com.example.ui.screens.CreateRepairOrderDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.RepairOrderDetailSheet
import com.example.ui.screens.RepairsScreen
import com.example.ui.screens.SyncAndSettingsScreen
import com.example.ui.screens.SyncPreviewDialog
import com.example.ui.theme.WorkshopTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WorkshopViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingSyncIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.settings.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                WorkshopTheme(darkTheme = darkTheme) {
                    WorkshopAppRoot(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingSyncIntent(intent)
    }

    private fun handleIncomingSyncIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
        if (uri != null) {
            viewModel.inspectIncomingSyncUri(uri, "استلام مباشر (Quick Share / بلوتوث)")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkshopAppRoot(viewModel: WorkshopViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(WorkshopTab.DASHBOARD) }
    var showAppointmentEditor by rememberSaveable { mutableStateOf(false) }
    var editingAppointmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewRepairDialog by rememberSaveable { mutableStateOf(false) }
    var selectedRepairOrderId by rememberSaveable { mutableStateOf<Long?>(null) }

    val editingAppointment = remember(uiState.appointments, editingAppointmentId) {
        uiState.appointments.find { it.id == editingAppointmentId }
    }
    val selectedRepairOrder = remember(uiState.repairOrders, selectedRepairOrderId) {
        uiState.repairOrders.find { it.id == selectedRepairOrderId }
    }

    val selectedVehicleVisitCount = remember(selectedRepairOrder, uiState.vehicleHistories) {
        if (selectedRepairOrder == null) 1
        else {
            val cleanPlate = selectedRepairOrder.plateNumber.replace("\\s+".toRegex(), "").uppercase()
            val cleanVin = selectedRepairOrder.vinNumber.trim().uppercase()
            uiState.vehicleHistories.firstOrNull { group ->
                (cleanVin.isNotBlank() && group.vinNumber.equals(cleanVin, ignoreCase = true)) ||
                    (cleanPlate.isNotBlank() && group.plateNumber.replace("\\s+".toRegex(), "").uppercase() == cleanPlate)
            }?.orders?.size ?: 1
        }
    }

    BackHandler(enabled = currentTab != WorkshopTab.DASHBOARD) {
        currentTab = WorkshopTab.DASHBOARD
    }

    val openSyncFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectIncomingSyncUri(uri, "ملف مستلم محلياً")
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WorkshopUiEvent.LaunchChooser -> {
                    runCatching { context.startActivity(event.intent) }
                        .onFailure {
                            snackbarHostState.showSnackbar("لا يوجد تطبيق متاح للمشاركة على هذا الجهاز")
                        }
                }
                is WorkshopUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    val tabTitle = when (currentTab) {
        WorkshopTab.DASHBOARD -> stringResource(R.string.dashboard_title)
        WorkshopTab.BAYS -> stringResource(R.string.bays_title)
        WorkshopTab.APPOINTMENTS -> stringResource(R.string.nav_appointments)
        WorkshopTab.REPAIRS -> stringResource(R.string.nav_repairs)
        WorkshopTab.SYNC -> stringResource(R.string.nav_sync)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = tabTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        if (uiState.settings.activeRole != com.example.model.UserRole.TECHNICIAN) {
                            IconButton(
                                onClick = { viewModel.shareSyncViaQuickShareOrBluetooth() },
                                modifier = Modifier.testTag("topbar_quick_sync_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share_sync)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.secondary
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        WorkshopTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel(tab),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (currentTab) {
                    WorkshopTab.APPOINTMENTS -> {
                        FloatingActionButton(
                            onClick = {
                                editingAppointmentId = null
                                showAppointmentEditor = true
                            },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("fab_new_appointment")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_new_appointment))
                        }
                    }
                    WorkshopTab.REPAIRS -> {
                        FloatingActionButton(
                            onClick = { showNewRepairDialog = true },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("fab_new_repair")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_new_repair))
                        }
                    }
                    else -> Unit
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        WorkshopTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 840.dp)
                    when (currentTab) {
                        WorkshopTab.DASHBOARD -> {
                            DashboardScreen(
                                uiState = uiState,
                                onNavigateTab = { currentTab = it },
                                onOpenNewAppointment = {
                                    editingAppointmentId = null
                                    showAppointmentEditor = true
                                },
                                onOpenNewRepair = { showNewRepairDialog = true },
                                onOpenRepairDetail = { selectedRepairOrderId = it.id },
                                onAdvanceRepairStage = { viewModel.advanceRepairStage(it) },
                                onConvertAppointment = {
                                    viewModel.convertAppointmentToRepair(it)
                                    currentTab = WorkshopTab.REPAIRS
                                },
                                onShareReminder = { viewModel.shareMaintenanceReminder(it) },
                                onQuickShareSync = { viewModel.shareSyncViaQuickShareOrBluetooth() },
                                onLoadDemoData = { viewModel.loadDemoData() },
                                modifier = contentModifier
                            )
                        }
                        WorkshopTab.BAYS -> {
                            BaysAndHistoryScreen(
                                uiState = uiState,
                                onVehicleQueryChange = { viewModel.setVehicleQuery(it) },
                                onOpenRepairOrder = { selectedRepairOrderId = it.id },
                                onSaveCustomer = { viewModel.saveCustomer(it) },
                                onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                onSaveVehicle = { viewModel.saveVehicle(it) },
                                onSavePart = { viewModel.saveInventoryPart(it) },
                                onAdjustStock = { uuid, delta -> viewModel.adjustInventoryStock(uuid, delta) },
                                onDeletePart = { viewModel.deleteInventoryPart(it) },
                                onSavePackage = { viewModel.saveServicePackage(it) },
                                onDeletePackage = { viewModel.deleteServicePackage(it) },
                                onSeedDefaults = { viewModel.seedHyundaiFordDefaults() },
                                onSaveTechnician = { viewModel.saveTechnician(it) },
                                onDeleteTechnician = { viewModel.deleteTechnician(it) },
                                onSaveExpense = { viewModel.saveExpense(it) },
                                onDeleteExpense = { viewModel.deleteExpense(it) },
                                modifier = contentModifier
                            )
                        }
                        WorkshopTab.APPOINTMENTS -> {
                            AppointmentsScreen(
                                uiState = uiState,
                                onSearchQueryChange = { viewModel.setAppointmentQuery(it) },
                                onStatusFilterChange = { viewModel.setAppointmentFilter(it) },
                                onNewAppointment = {
                                    editingAppointmentId = null
                                    showAppointmentEditor = true
                                },
                                onEditAppointment = {
                                    editingAppointmentId = it.id
                                    showAppointmentEditor = true
                                },
                                onUpdateStatus = { appt, status ->
                                    viewModel.updateAppointmentStatus(appt, status)
                                },
                                onConvertToRepair = {
                                    viewModel.convertAppointmentToRepair(it)
                                    currentTab = WorkshopTab.REPAIRS
                                },
                                onDeleteAppointment = { viewModel.deleteAppointment(it) },
                                modifier = contentModifier
                            )
                        }
                        WorkshopTab.REPAIRS -> {
                            RepairsScreen(
                                uiState = uiState,
                                onSearchQueryChange = { viewModel.setRepairQuery(it) },
                                onStageFilterChange = { viewModel.setRepairFilter(it) },
                                onOrderTypeFilterChange = { viewModel.setOrderTypeFilter(it) },
                                onNewRepairOrder = { showNewRepairDialog = true },
                                onSelectOrder = { selectedRepairOrderId = it.id },
                                onAdvanceStage = { viewModel.advanceRepairStage(it) },
                                onConvertEstimateToOrder = { viewModel.convertEstimateToOrder(it) },
                                onShareCustomerStatus = { viewModel.shareCustomerStatus(it) },
                                modifier = contentModifier
                            )
                        }
                        WorkshopTab.SYNC -> {
                            SyncAndSettingsScreen(
                                uiState = uiState,
                                onShareViaQuickShareOrBluetooth = { scope ->
                                    viewModel.shareSyncViaQuickShareOrBluetooth(scope)
                                },
                                onImportSyncFile = {
                                    openSyncFileLauncher.launch(arrayOf("*/*"))
                                },
                                onSaveBackupFile = {
                                    createBackupLauncher.launch(WorkshopSyncManager.suggestedBackupFileName())
                                },
                                onExportCsvReport = {
                                    createCsvLauncher.launch(WorkshopSyncManager.suggestedCsvFileName())
                                },
                                onSaveSettings = { viewModel.updateSettings(it) },
                                onSwitchRole = { role, pin -> viewModel.switchRole(role, pin) },
                                onSaveAdminPin = { viewModel.saveAdminPin(it) },
                                onLoadDemoData = { viewModel.loadDemoData() },
                                onClearSyncLogs = { viewModel.clearSyncLogs() },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppointmentEditor) {
        AppointmentEditorDialog(
            initial = editingAppointment,
            onDismiss = { showAppointmentEditor = false },
            onSave = { entity ->
                viewModel.saveAppointment(entity)
                showAppointmentEditor = false
            }
        )
    }

    if (showNewRepairDialog) {
        CreateRepairOrderDialog(
            distanceUnit = uiState.settings.distanceUnit,
            initialOrderType = uiState.repairOrderTypeFilter,
            customers = uiState.customers,
            vehicles = uiState.vehicles,
            technicians = uiState.technicians,
            onDismiss = { showNewRepairDialog = false },
            onSave = { order ->
                viewModel.saveRepairOrder(order)
                showNewRepairDialog = false
            }
        )
    }

    if (selectedRepairOrder != null) {
        RepairOrderDetailSheet(
            order = selectedRepairOrder,
            currency = uiState.settings.currencyLabel,
            distanceUnit = uiState.settings.distanceUnit,
            activeRole = uiState.settings.activeRole,
            inventoryParts = uiState.inventoryParts,
            servicePackages = uiState.servicePackages,
            nowMillis = uiState.nowMillis,
            vehicleVisitCount = selectedVehicleVisitCount,
            onDismiss = { selectedRepairOrderId = null },
            onSetStage = { stage -> viewModel.setRepairStage(selectedRepairOrder, stage) },
            onToggleWorkTimer = { viewModel.toggleWorkTimer(selectedRepairOrder) },
            onConvertEstimateToOrder = { viewModel.convertEstimateToOrder(selectedRepairOrder) },
            onToggleTask = { taskId -> viewModel.toggleTaskDone(selectedRepairOrder, taskId) },
            onAddTask = { title, cost -> viewModel.addTaskItem(selectedRepairOrder, title, cost) },
            onAddInventoryPart = { part, qty ->
                viewModel.addInventoryPartToOrder(selectedRepairOrder, part, qty)
            },
            onApplyServicePackage = { pkg ->
                viewModel.applyServicePackage(selectedRepairOrder, pkg)
            },
            onRemoveTask = { taskId -> viewModel.removeTaskItem(selectedRepairOrder, taskId) },
            onAttachPhotos = { uris, phase ->
                viewModel.attachInspectionPhotos(selectedRepairOrder, uris, phase)
            },
            onReplacePhoto = { photoId, newUri ->
                viewModel.replaceInspectionPhoto(selectedRepairOrder, photoId, newUri)
            },
            onRemovePhoto = { photoId ->
                viewModel.removeInspectionPhoto(selectedRepairOrder, photoId)
            },
            onSaveDviAndDamage = { items, markers ->
                viewModel.saveDviAndDamage(selectedRepairOrder, items, markers)
            },
            onGenerateDviPdf = { viewModel.generateAndShareDviPdf(selectedRepairOrder) },
            onSaveBillingAndDetails = { notes, labor, discount, tax, paid, vin, mileage, nextKm, warranty ->
                viewModel.updateOrderBillingAndDetails(
                    order = selectedRepairOrder,
                    notes = notes,
                    laborCost = labor,
                    discountAmount = discount,
                    taxRatePercent = tax,
                    paidAmount = paid,
                    vinNumber = vin,
                    mileageKm = mileage,
                    nextServiceKm = nextKm,
                    warrantyDays = warranty
                )
            },
            onGeneratePdfInvoice = { viewModel.generateAndShareInvoicePdf(selectedRepairOrder) },
            onShareStatus = { viewModel.shareCustomerStatus(selectedRepairOrder) },
            onViewVehicleHistory = {
                val query = selectedRepairOrder.plateNumber.ifBlank { selectedRepairOrder.vinNumber }
                viewModel.setVehicleQuery(query)
                selectedRepairOrderId = null
                currentTab = WorkshopTab.BAYS
            },
            onDeleteOrder = {
                viewModel.deleteRepairOrder(selectedRepairOrder.id)
                selectedRepairOrderId = null
            }
        )
    }

    uiState.pendingSyncPreview?.let { preview ->
        SyncPreviewDialog(
            preview = preview,
            onDismiss = { viewModel.dismissSyncPreview() },
            onConfirm = { mode -> viewModel.confirmPendingSync(mode) }
        )
    }
}

@Composable
private fun tabLabel(tab: WorkshopTab): String = when (tab) {
    WorkshopTab.DASHBOARD -> stringResource(R.string.nav_dashboard)
    WorkshopTab.BAYS -> stringResource(R.string.nav_bays)
    WorkshopTab.APPOINTMENTS -> stringResource(R.string.nav_appointments)
    WorkshopTab.REPAIRS -> stringResource(R.string.nav_repairs)
    WorkshopTab.SYNC -> stringResource(R.string.nav_sync)
}

private fun tabIcon(tab: WorkshopTab, selected: Boolean) = when (tab) {
    WorkshopTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    WorkshopTab.BAYS -> if (selected) Icons.Rounded.DirectionsCar else Icons.Outlined.DirectionsCar
    WorkshopTab.APPOINTMENTS -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
    WorkshopTab.REPAIRS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Build
    WorkshopTab.SYNC -> if (selected) Icons.Rounded.Sync else Icons.Outlined.Sync
}
