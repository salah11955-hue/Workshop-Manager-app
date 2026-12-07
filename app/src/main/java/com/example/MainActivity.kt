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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiDiagnosticViewModel
import com.example.ai.configureAppCheck
import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppThemeMode
import com.example.model.AppointmentStatus
import com.example.model.OrderType
import com.example.model.RepairTaskItem
import com.example.model.WorkshopOrderMatcher
import com.example.model.WorkshopPermission
import com.example.sync.WorkshopSyncManager
import com.example.ui.WorkshopTab
import com.example.ui.WorkshopUiEvent
import com.example.ui.WorkshopViewModel
import com.example.ui.screens.AiDiagnosticLabScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AppointmentEditorDialog
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.BaysAndHistoryScreen
import com.example.ui.screens.CreateRepairOrderDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceAndInvoicesScreen
import com.example.ui.screens.RepairOrderDetailSheet
import com.example.ui.screens.RepairsScreen
import com.example.ui.screens.SyncAndSettingsScreen
import com.example.ui.screens.SyncPreviewDialog
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyMid
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import kotlinx.coroutines.delay
import com.example.ui.theme.WorkshopTheme
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val viewModel: WorkshopViewModel by viewModels()
    private val aiViewModel: AiDiagnosticViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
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
                    WorkshopAppRoot(viewModel = viewModel, aiViewModel = aiViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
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
fun WorkshopAppRoot(
    viewModel: WorkshopViewModel,
    aiViewModel: AiDiagnosticViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(WorkshopTab.DASHBOARD) }
    var showAiDiagnosticLab by rememberSaveable { mutableStateOf(false) }
    var showAppointmentEditor by rememberSaveable { mutableStateOf(false) }
    var editingAppointmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewRepairDialog by rememberSaveable { mutableStateOf(false) }
    var selectedRepairOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingConvertConflict by remember { mutableStateOf<Pair<AppointmentEntity, RepairOrderEntity>?>(null) }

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

    val handleConvertAppointment: (AppointmentEntity) -> Unit = { appt ->
        val openOrder = WorkshopOrderMatcher.findOpenOrderForVehicle(
            orders = uiState.repairOrders,
            plateNumber = appt.plateNumber,
            vinNumber = "",
            customerPhone = appt.customerPhone,
            vehicleMakeModel = appt.vehicleMakeModel
        )
        if (openOrder != null) {
            pendingConvertConflict = appt to openOrder
        } else {
            viewModel.convertAppointmentToRepair(appt)
            currentTab = WorkshopTab.REPAIRS
        }
    }

    var showCreatorSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showCreatorSplash) {
            delay(2200L)
            showCreatorSplash = false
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

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.isAppLocked) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { lockPadding ->
                AppLockScreen(
                    workshopName = uiState.settings.workshopName,
                    staffMembers = uiState.staffMembers,
                    errorMessage = uiState.lockErrorMessage,
                    onClearError = { viewModel.clearLockError() },
                    onUnlockAdmin = { viewModel.unlockAsAdmin(it) },
                    onUnlockStaff = { staff, pass -> viewModel.unlockAsStaff(staff, pass) },
                    modifier = Modifier.padding(lockPadding)
                )
            }
        } else if (showAiDiagnosticLab) {
            AiDiagnosticLabScreen(
                aiViewModel = aiViewModel,
                activeWorkshopOrders = uiState.repairOrders,
                onClose = { showAiDiagnosticLab = false }
            )
        } else {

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

    val tabTitle = when (currentTab) {
        WorkshopTab.DASHBOARD -> stringResource(R.string.dashboard_title)
        WorkshopTab.BAYS -> stringResource(R.string.bays_title)
        WorkshopTab.APPOINTMENTS -> stringResource(R.string.nav_appointments)
        WorkshopTab.REPAIRS -> stringResource(R.string.nav_repairs)
        WorkshopTab.FINANCE -> stringResource(R.string.finance_title)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                border = BorderStroke(1.2.dp, RacingOrange),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_workshop_logo_experts),
                                    contentDescription = stringResource(R.string.cd_workshop_logo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            Column {
                                Text(
                                    text = tabTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "خبراء هونداي وفورد • ${uiState.activeDisplayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAiDiagnosticLab = true },
                            modifier = Modifier.testTag("topbar_open_ai_lab_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_ai_lab)
                            )
                        }
                        if (uiState.settings.appLockEnabled || uiState.staffMembers.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.lockAppNow() },
                                modifier = Modifier.testTag("topbar_lock_app_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "قفل التطبيق"
                                )
                            }
                        }
                        if (uiState.hasPermission(WorkshopPermission.MANAGE_BACKUP_SYNC)) {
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
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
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
                        if (uiState.hasPermission(WorkshopPermission.MANAGE_APPOINTMENTS)) {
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
                    }
                    WorkshopTab.REPAIRS -> {
                        if (uiState.hasPermission(WorkshopPermission.CREATE_EDIT_REPAIRS)) {
                            FloatingActionButton(
                                onClick = { showNewRepairDialog = true },
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.testTag("fab_new_repair")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_new_repair))
                            }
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
                                onAdvanceRepairStage = { order, stage, techName, bay ->
                                    viewModel.setRepairStage(order, stage, techName, bay)
                                },
                                onConvertAppointment = { handleConvertAppointment(it) },
                                onShareReminder = { viewModel.shareMaintenanceReminder(it) },
                                onQuickShareSync = { viewModel.shareSyncViaQuickShareOrBluetooth() },
                                onLoadDemoData = { viewModel.loadDemoData() },
                                onOpenAiDiagnosticLab = { showAiDiagnosticLab = true },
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
                                onOpenFinanceScreen = { currentTab = WorkshopTab.FINANCE },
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
                                onConvertToRepair = { handleConvertAppointment(it) },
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
                                onAdvanceStage = { order, stage, techName, bay ->
                                    viewModel.setRepairStage(order, stage, techName, bay)
                                },
                                onConvertEstimateToOrder = { viewModel.convertEstimateToOrder(it) },
                                onShareCustomerStatus = { viewModel.shareCustomerStatus(it) },
                                modifier = contentModifier
                            )
                        }
                        WorkshopTab.FINANCE -> {
                            FinanceAndInvoicesScreen(
                                uiState = uiState,
                                onOpenOrder = { selectedRepairOrderId = it.id },
                                onReprintInvoicePdf = { viewModel.generateAndShareInvoicePdf(it) },
                                onReprintDviPdf = { viewModel.generateAndShareDviPdf(it) },
                                onSaveExpense = { viewModel.saveExpense(it) },
                                onDeleteExpense = { viewModel.deleteExpense(it) },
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
                                onSwitchToStaff = { staff, pass -> viewModel.switchToStaffProfile(staff, pass) },
                                onSaveAppLockSettings = { enabled, pass -> viewModel.saveAppLockSettings(enabled, pass) },
                                onLockAppNow = { viewModel.lockAppNow() },
                                onSaveStaffMember = { viewModel.saveStaffMember(it) },
                                onUpdateStaffPassword = { id, pass -> viewModel.updateStaffPassword(id, pass) },
                                onSetStaffSuspended = { id, suspended -> viewModel.setStaffSuspended(id, suspended) },
                                onDeleteStaffMember = { id -> viewModel.deleteStaffMember(id) },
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
            staffMembers = uiState.staffMembers,
            existingOrders = uiState.repairOrders,
            onDismiss = { showNewRepairDialog = false },
            onSave = { order ->
                viewModel.saveRepairOrder(order)
                showNewRepairDialog = false
            },
            onMergeIntoExisting = { existing, draft ->
                viewModel.mergeNewRepairIntoExistingOrder(existing, draft) { mergedId ->
                    selectedRepairOrderId = mergedId
                }
                showNewRepairDialog = false
            }
        )
    }

    pendingConvertConflict?.let { (appt, openOrder) ->
        AlertDialog(
            onDismissRequest = { pendingConvertConflict = null },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAmber)
                    Text("يوجد أمر إصلاح مفتوح للسيارة", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "المركبة «${openOrder.vehicleMakeModel}» لديها أمر إصلاح مفتوح حالياً قبل التسليم:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StatusAmberBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${openOrder.orderCode} • ${openOrder.stage.arabicLabel}", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFF92400E))
                            Text(openOrder.issueSummary, style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color(0xFF0F172A))
                        }
                    }
                    Text(
                        text = "هل تريد إضافة خدمة الموعد (${appt.serviceType}) إلى الأمر السابق أم فتح أمر إصلاح جديد مستقل؟",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val draft = RepairOrderEntity(
                                orderCode = "",
                                orderType = OrderType.REPAIR_ORDER,
                                customerName = appt.customerName,
                                customerPhone = appt.customerPhone,
                                vehicleMakeModel = appt.vehicleMakeModel,
                                plateNumber = appt.plateNumber,
                                issueSummary = appt.serviceType,
                                mechanicNotes = appt.notes,
                                partsJson = TaskItemsCodec.encode(
                                    listOf(
                                        RepairTaskItem(
                                            id = UUID.randomUUID().toString(),
                                            title = appt.serviceType,
                                            cost = appt.estimatedCost,
                                            isDone = false
                                        )
                                    )
                                )
                            )
                            viewModel.mergeNewRepairIntoExistingOrder(openOrder, draft) { mergedId ->
                                selectedRepairOrderId = mergedId
                            }
                            viewModel.updateAppointmentStatus(appt, AppointmentStatus.IN_SERVICE)
                            pendingConvertConflict = null
                            currentTab = WorkshopTab.REPAIRS
                        },
                        modifier = Modifier.fillMaxWidth().testTag("conflict_appt_merge_btn")
                    ) {
                        Text("إضافة للأمر السابق (${openOrder.orderCode})")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.convertAppointmentToRepair(appt)
                                pendingConvertConflict = null
                                currentTab = WorkshopTab.REPAIRS
                            },
                            modifier = Modifier.weight(1f).testTag("conflict_appt_create_new_btn")
                        ) {
                            Text("أمر جديد مستقل")
                        }
                        TextButton(
                            onClick = { pendingConvertConflict = null },
                            modifier = Modifier.weight(0.6f)
                        ) {
                            Text("تراجع")
                        }
                    }
                }
            }
        )
    }

    if (selectedRepairOrder != null) {
        RepairOrderDetailSheet(
            order = selectedRepairOrder,
            currency = uiState.settings.currencyLabel,
            distanceUnit = uiState.settings.distanceUnit,
            activePermissions = uiState.activePermissions,
            inventoryParts = uiState.inventoryParts,
            servicePackages = uiState.servicePackages,
            technicians = uiState.technicians,
            staffMembers = uiState.staffMembers,
            nowMillis = uiState.nowMillis,
            vehicleVisitCount = selectedVehicleVisitCount,
            onDismiss = { selectedRepairOrderId = null },
            onSetStage = { stage, techName, bay ->
                viewModel.setRepairStage(selectedRepairOrder, stage, techName, bay)
            },
            onUpdateTechnicianAndBay = { techName, bay ->
                viewModel.updateOrderTechnicianAndBay(selectedRepairOrder, techName, bay)
            },
            onToggleWorkTimer = { techName ->
                viewModel.toggleWorkTimer(selectedRepairOrder, techName)
            },
            onAddOrderPayment = { amount, method, note ->
                viewModel.addOrderPayment(selectedRepairOrder, amount, method, note)
            },
            onRemoveOrderPayment = { paymentId ->
                viewModel.removeOrderPayment(selectedRepairOrder, paymentId)
            },
            onConvertOdometerUnit = { currM, currN, unit, onConverted ->
                viewModel.convertOrderOdometerUnit(selectedRepairOrder, currM, currN, unit, onConverted)
            },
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
            onSaveDviAndDamage = { items, markers, dtcCodes, inspectionNotes ->
                viewModel.saveDviAndDamage(selectedRepairOrder, items, markers, dtcCodes, inspectionNotes)
            },
            onGenerateDviPdf = { viewModel.generateAndShareDviPdf(selectedRepairOrder) },
            onSaveBillingAndDetails = { notes, labor, discount, tax, paid, vin, mileage, nextKm, warranty, unit, techName ->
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
                    warrantyDays = warranty,
                    odometerUnit = unit,
                    technicianName = techName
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
    } // end else !isAppLocked

    AnimatedVisibility(
        visible = showCreatorSplash,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        CreatorLaunchSplashOverlay(
            workshopName = uiState.settings.workshopName,
            onDismiss = { showCreatorSplash = false }
        )
    }
    } // end root Box
}

@Composable
private fun CreatorLaunchSplashOverlay(
    workshopName: String,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF010E21), NavyDeep, NavyMid)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(24.dp)
            .testTag("creator_launch_splash"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                border = BorderStroke(2.5.dp, RacingOrange),
                color = Color(0xFF010E21),
                shadowElevation = 10.dp,
                modifier = Modifier.size(116.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_workshop_logo_experts),
                    contentDescription = stringResource(R.string.cd_workshop_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = workshopName.ifBlank { "ورشة خبراء هونداي" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "نظام إدارة الورشة والعملاء والفوترة",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "إعداد وتأسيس: صلاح السروري",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RacingOrange,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "نسألكم الدعاء له بالرحمة والمغفرة، وأن يجعله الله عملاً نافعاً وصدقةً جاريةً لمن ينتفع به من بعده",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Text(
                text = "اضغط للمتابعة",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun tabLabel(tab: WorkshopTab): String = when (tab) {
    WorkshopTab.DASHBOARD -> stringResource(R.string.nav_dashboard)
    WorkshopTab.BAYS -> stringResource(R.string.nav_bays)
    WorkshopTab.APPOINTMENTS -> stringResource(R.string.nav_appointments)
    WorkshopTab.REPAIRS -> stringResource(R.string.nav_repairs)
    WorkshopTab.FINANCE -> stringResource(R.string.nav_finance)
    WorkshopTab.SYNC -> stringResource(R.string.nav_sync)
}

private fun tabIcon(tab: WorkshopTab, selected: Boolean) = when (tab) {
    WorkshopTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    WorkshopTab.BAYS -> if (selected) Icons.Rounded.DirectionsCar else Icons.Outlined.DirectionsCar
    WorkshopTab.APPOINTMENTS -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
    WorkshopTab.REPAIRS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Build
    WorkshopTab.FINANCE -> if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    WorkshopTab.SYNC -> if (selected) Icons.Rounded.Sync else Icons.Outlined.Sync
}
