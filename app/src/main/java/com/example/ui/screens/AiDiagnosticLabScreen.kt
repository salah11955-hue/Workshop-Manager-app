package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.AiDiagnosticUiState
import com.example.ai.AiDiagnosticViewModel
import com.example.ai.AiLabSection
import com.example.ai.AiRequestState
import com.example.ai.OfflineDtcCatalog
import com.example.data.local.RepairOrderEntity
import com.example.model.OrderType
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDiagnosticLabScreen(
    aiViewModel: AiDiagnosticViewModel,
    activeWorkshopOrders: List<RepairOrderEntity>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAboutCreator by rememberSaveable { mutableStateOf(false) }
    var showApiKeyDialog by rememberSaveable { mutableStateOf(false) }
    var showOrderImportPicker by rememberSaveable { mutableStateOf(false) }
    var zoomImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    val openApiKeySetup: () -> Unit = {
        aiViewModel.clearApiKeyDialogFeedback()
        showApiKeyDialog = true
    }

    val launchDiagramCamera = rememberCameraCaptureLauncher { uri ->
        aiViewModel.attachDiagramImageUri(uri)
    }

    val pickDiagramImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            aiViewModel.attachDiagramImageUri(uri)
        }
    }

    val fallbackOpenDocPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            aiViewModel.attachPdfWiringUri(uri, pageIndex = 0)
        }
    }

    val pickDiagramPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val pickedUri = data?.data ?: data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            if (pickedUri != null) {
                aiViewModel.attachPdfWiringUri(pickedUri, pageIndex = 0)
            }
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        aiViewModel.clearStatusBanner()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("ai_lab_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "العودة لتطبيق الورشة"
                        )
                    }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = RacingOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "المشخص الذكي والمخططات",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "قسم تجريبي مستقل • صلاح السروري",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = openApiKeySetup,
                        modifier = Modifier.testTag("ai_lab_api_key_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "إعداد مفتاح Gemini",
                            tint = if (uiState.hasUserApiKey) StatusEmerald else RacingOrange
                        )
                    }
                    IconButton(
                        onClick = { aiViewModel.startNewSession() },
                        modifier = Modifier.testTag("ai_lab_new_session_btn")
                    ) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "جلسة فحص جديدة")
                    }
                    IconButton(
                        onClick = { showAboutCreator = true },
                        modifier = Modifier.testTag("ai_lab_about_btn")
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = "عن المختبر ومنشئه")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    AiLabSection.entries.forEachIndexed { index, section ->
                        SegmentedButton(
                            selected = uiState.activeSection == section,
                            onClick = { aiViewModel.selectSection(section) },
                            shape = SegmentedButtonDefaults.itemShape(index, AiLabSection.entries.size),
                            modifier = Modifier.testTag("ai_section_${section.name}")
                        ) {
                            Text(
                                text = section.arabicLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    onClick = openApiKeySetup,
                    shape = MaterialTheme.shapes.small,
                    color = if (uiState.hasUserApiKey) StatusEmeraldBg else StatusAmberBg,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.hasUserApiKey) StatusEmerald.copy(alpha = 0.4f) else StatusAmber.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                        .testTag(if (uiState.hasUserApiKey) "ai_key_status_strip" else "ai_key_setup_strip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (uiState.hasUserApiKey) Icons.Rounded.CheckCircle else Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (uiState.hasUserApiKey) StatusEmerald else Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (uiState.hasUserApiKey) {
                                    "متصل بالمفتاح المباشر (${uiState.maskedApiKey})"
                                } else {
                                    "للتشغيل الفوري على أي هاتف: أضف مفتاح Gemini"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.hasUserApiKey) Color(0xFF065F46) else Color(0xFF78350F),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (uiState.hasUserApiKey) "تعديل" else "إدخال",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.hasUserApiKey) StatusEmerald else RacingOrange
                        )
                    }
                }

                when (uiState.activeSection) {
                    AiLabSection.DTC_DIAGNOSIS -> DtcDiagnosisTab(
                        uiState = uiState,
                        hasOrdersToImport = activeWorkshopOrders.isNotEmpty(),
                        onOpenOrderImport = { showOrderImportPicker = true },
                        onVehicleChange = { aiViewModel.updateVehicleInfo(it) },
                        onFaultCodeChange = { aiViewModel.updateFaultCode(it) },
                        onSymptomsChange = { aiViewModel.updateSymptoms(it) },
                        onAnalyzeStructured = { aiViewModel.analyzeFaultCodeStructured() },
                        onSendFollowUp = { text -> aiViewModel.sendDiagnosticMessage(text, includeActiveDiagram = false) },
                        onOfflineSearchChange = { aiViewModel.updateOfflineSearchQuery(it) },
                        onDismissError = { aiViewModel.resetErrorState() },
                        onOpenApiKeySetup = openApiKeySetup
                    )
                    AiLabSection.WIRING_DIAGRAMS -> WiringDiagramsTab(
                        uiState = uiState,
                        onCaptureCamera = launchDiagramCamera,
                        onPickImage = {
                            pickDiagramImageLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickPdf = {
                            val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                type = "application/pdf"
                                addCategory(Intent.CATEGORY_OPENABLE)
                                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/pdf"))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(getContentIntent, "اختر ملف المخطط PDF")
                            runCatching {
                                pickDiagramPdfLauncher.launch(chooser)
                            }.onFailure {
                                runCatching {
                                    fallbackOpenDocPdfLauncher.launch(arrayOf("application/pdf"))
                                }
                            }
                        },
                        onPrevPdfPage = { aiViewModel.switchPdfPage(-1) },
                        onNextPdfPage = { aiViewModel.switchPdfPage(+1) },
                        onZoomDiagram = { zoomImagePath = it },
                        onClearDiagram = { aiViewModel.clearActiveDiagram() },
                        onAnalyzeWiringPrompt = { question ->
                            aiViewModel.sendDiagnosticMessage(question, includeActiveDiagram = true)
                        },
                        onDismissError = { aiViewModel.resetErrorState() },
                        onOpenApiKeySetup = openApiKeySetup
                    )
                    AiLabSection.SAVED_SESSIONS -> SavedDiagnosticSessionsTab(
                        uiState = uiState,
                        onLoadSession = { aiViewModel.loadSavedSession(it) },
                        onDeleteSession = { aiViewModel.deleteSavedSession(it) }
                    )
                }
            }
        }
    }

    if (showOrderImportPicker) {
        val importable = activeWorkshopOrders.filter { it.orderType == OrderType.REPAIR_ORDER }.take(12)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOrderImportPicker = false },
            title = { Text("استيراد مركبة أو كود من أمر إصلاح", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    if (importable.isEmpty()) {
                        item { Text("لا توجد أوامر إصلاح متاحة حالياً.") }
                    } else {
                        items(importable, key = { it.id }) { order ->
                            Card(
                                onClick = {
                                    aiViewModel.importContextFromOrder(order)
                                    showOrderImportPicker = false
                                },
                                shape = MaterialTheme.shapes.small,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${order.orderCode} • ${order.vehicleMakeModel}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    Text(order.issueSummary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOrderImportPicker = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    zoomImagePath?.let { path ->
        ZoomableDiagramFullscreenDialog(
            imagePath = path,
            onDismiss = { zoomImagePath = null }
        )
    }

    if (showAboutCreator) {
        AiLabAboutCreatorDialog(onDismiss = { showAboutCreator = false })
    }

    if (showApiKeyDialog) {
        AiGeminiApiKeyDialog(
            hasUserApiKey = uiState.hasUserApiKey,
            maskedApiKey = uiState.maskedApiKey,
            activeDirectModel = uiState.activeDirectModel,
            isVerifying = uiState.isVerifyingApiKey,
            feedbackMessage = uiState.apiKeyDialogMessage,
            feedbackIsError = uiState.apiKeyDialogIsError,
            onVerifyAndSave = { key -> aiViewModel.verifyAndSaveApiKey(key) },
            onClearKey = { aiViewModel.clearSavedApiKey() },
            onDismiss = { showApiKeyDialog = false }
        )
    }
}

@Composable
private fun DtcDiagnosisTab(
    uiState: AiDiagnosticUiState,
    hasOrdersToImport: Boolean,
    onOpenOrderImport: () -> Unit,
    onVehicleChange: (String) -> Unit,
    onFaultCodeChange: (String) -> Unit,
    onSymptomsChange: (String) -> Unit,
    onAnalyzeStructured: () -> Unit,
    onSendFollowUp: (String) -> Unit,
    onOfflineSearchChange: (String) -> Unit,
    onDismissError: () -> Unit,
    onOpenApiKeySetup: () -> Unit
) {
    var followUpInput by rememberSaveable { mutableStateOf("") }
    val isBusy = uiState.requestState is AiRequestState.Loading || uiState.requestState is AiRequestState.Streaming
    val quickVehicles = listOf("هيونداي سوناتا 2020", "هيونداي إلنترا", "فورد توروس", "فورد إكسبلورر")
    val quickCodes = listOf("P0300", "P0420", "P0335", "P0171", "U0100", "P1690")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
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
                        Text(
                            text = "بيانات الفحص وكود العطل (OBD / DTC)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasOrdersToImport) {
                            FilledTonalButton(
                                onClick = onOpenOrderImport,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("ai_import_order_btn")
                            ) {
                                Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("استيراد سيارة", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.vehicleInfo,
                        onValueChange = onVehicleChange,
                        label = { Text("الشركة والطراز والسنة والمحرك") },
                        placeholder = { Text("مثال: هيونداي سوناتا 2021 - 2.5L") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_vehicle_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickVehicles.forEach { sample ->
                            FilterChip(
                                selected = uiState.vehicleInfo == sample,
                                onClick = { onVehicleChange(sample) },
                                label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.faultCode,
                        onValueChange = onFaultCodeChange,
                        label = { Text("كود العطل (مثل P0300 أو U0100)") },
                        placeholder = { Text("P0300, P0420 ...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_dtc_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickCodes.forEach { code ->
                            FilterChip(
                                selected = uiState.faultCode.equals(code, ignoreCase = true),
                                onClick = { onFaultCodeChange(code) },
                                label = {
                                    Text(
                                        code,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyDeep,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.symptoms,
                        onValueChange = onSymptomsChange,
                        label = { Text("الأعراض والملاحظات الميدانية") },
                        placeholder = { Text("تقطيع على السرعة الخاملة، ضعف عزم، لمبة المكينة...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_symptoms_input")
                    )

                    Button(
                        onClick = onAnalyzeStructured,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_analyze_dtc_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تحليل العطل وخطة القياس بالملتيميتر", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (uiState.requestState !is AiRequestState.Idle && uiState.requestState !is AiRequestState.Success) {
            item {
                AiRequestStatusBanner(
                    requestState = uiState.requestState,
                    onDismissError = onDismissError,
                    onOpenApiKeySetup = onOpenApiKeySetup
                )
            }
        }

        uiState.planReport?.let { report ->
            item {
                DiagnosticPlanReportCard(report = report)
            }
        }

        items(uiState.messages, key = { it.id }) { turn ->
            DiagnosticChatBubble(turn = turn)
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "اسأل الوكيل متابعة خطوة بخطوة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ما أرقام الفيوز والكتاوت المرتبطة بهذا العطل؟",
                            "اشرح طريقة فحص الحساس بالملتيميتر خطوة بخطوة",
                            "كيف أتأكد أن كمبيوتر المحرك سليم والخلل في الضفيرة؟"
                        ).forEach { preset ->
                            FilledTonalButton(
                                onClick = { if (!isBusy) onSendFollowUp(preset) },
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(preset, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = followUpInput,
                            onValueChange = { followUpInput = it },
                            placeholder = { Text("اكتب سؤالك الفني أو نتيجة القياس...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_followup_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val text = followUpInput.trim()
                                if (text.isNotBlank() && !isBusy) {
                                    followUpInput = ""
                                    onSendFollowUp(text)
                                }
                            },
                            enabled = !isBusy && followUpInput.isNotBlank(),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("ai_send_followup_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
                        }
                    }
                }
            }
        }

        // Offline DTC Quick Reference (works 100% without internet)
        item {
            val matches = remember(uiState.offlineSearchQuery) {
                OfflineDtcCatalog.lookup(uiState.offlineSearchQuery)
            }
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "المرجع السريع للأكواد (يعمل دون إنترنت)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = uiState.offlineSearchQuery,
                        onValueChange = onOfflineSearchChange,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("ابحث بالكود مثل P0300 أو الكلمة (كرنك، قير)...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_offline_dtc_search")
                    )
                    matches.take(6).forEach { entry ->
                        Surface(
                            onClick = { onFaultCodeChange(entry.code) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.code,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = RacingOrange
                                    )
                                    Text(
                                        text = entry.system,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(entry.arabicTitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(entry.quickHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WiringDiagramsTab(
    uiState: AiDiagnosticUiState,
    onCaptureCamera: () -> Unit,
    onPickImage: () -> Unit,
    onPickPdf: () -> Unit,
    onPrevPdfPage: () -> Unit,
    onNextPdfPage: () -> Unit,
    onZoomDiagram: (String) -> Unit,
    onClearDiagram: () -> Unit,
    onAnalyzeWiringPrompt: (String) -> Unit,
    onDismissError: () -> Unit,
    onOpenApiKeySetup: () -> Unit
) {
    var wiringQuestion by rememberSaveable { mutableStateOf("") }
    val isBusy = uiState.requestState is AiRequestState.Loading || uiState.requestState is AiRequestState.Streaming
    val diagramPath = uiState.activeDiagramPath
    val hasValidDiagram = !diagramPath.isNullOrBlank() && File(diagramPath).exists()

    val wiringPresets = listOf(
        "حلّل المخطط المرفق وحدد المكونات والفيوزات" to "تحليل شامل",
        "تتبع مسار التغذية والموجب (+12V / Ignition)" to "مسار الموجب",
        "حدد نقاط الأرضي (GND) وأرقام البنّات (Pins)" to "الأرضي والبنّات",
        "اذكر ألوان الأسلاك الظاهرة وأين أضع مجس الأفوميتر" to "الألوان والفحص"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Cable, contentDescription = null, tint = StatusBlue)
                        Column {
                            Text("فاحص المخططات الكهربائية بالرؤية الذكية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("صوّر المخطط أو استورد صورة أو صفحة PDF ليقرأها الوكيل معك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCaptureCamera,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_wiring_camera_btn")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("كاميرا", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onPickImage,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_wiring_gallery_btn")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("صورة", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onPickPdf,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_wiring_pdf_btn")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (hasValidDiagram && diagramPath != null) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        model = File(diagramPath),
                                        contentDescription = "معاينة المخطط الكهربائي",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                            .padding(6.dp)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            onClick = { onZoomDiagram(diagramPath) },
                                            shape = RoundedCornerShape(50),
                                            color = NavyDeep.copy(alpha = 0.85f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.ZoomIn, contentDescription = "تكبير المخطط", tint = Color.White, modifier = Modifier.size(16.dp))
                                                Text("تكبير", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        IconButton(
                                            onClick = onClearDiagram,
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "إزالة المخطط", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                if (uiState.activePdfTotalPages > 1) {
                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = onPrevPdfPage,
                                            enabled = uiState.activePdfPageIndex > 0 && !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                                            Text("السابقة")
                                        }
                                        Text(
                                            text = "صفحة ${uiState.activePdfPageIndex + 1} من ${uiState.activePdfTotalPages}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        OutlinedButton(
                                            onClick = onNextPdfPage,
                                            enabled = uiState.activePdfPageIndex < uiState.activePdfTotalPages - 1 && !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text("التالية")
                                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            wiringPresets.forEach { (promptText, chipLabel) ->
                                FilledTonalButton(
                                    onClick = { if (!isBusy) onAnalyzeWiringPrompt(promptText) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(chipLabel, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = wiringQuestion,
                                onValueChange = { wiringQuestion = it },
                                placeholder = { Text("اسأل عن سلك أو فيش أو فيوز في المخطط...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_wiring_question_input")
                            )
                            Button(
                                onClick = {
                                    val q = wiringQuestion.trim()
                                    if (!isBusy) {
                                        wiringQuestion = ""
                                        onAnalyzeWiringPrompt(q)
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange, contentColor = Color.White),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("ai_wiring_analyze_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "فحص المخطط")
                            }
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = StatusBlueBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "اختر صورة المخطط أو ملف PDF أو التقطه بالكاميرا ليتمكن الوكيل من قراءة الأسلاك والأطراف وتوجيهك للفحص.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (uiState.requestState !is AiRequestState.Idle && uiState.requestState !is AiRequestState.Success) {
            item {
                AiRequestStatusBanner(
                    requestState = uiState.requestState,
                    onDismissError = onDismissError,
                    onOpenApiKeySetup = onOpenApiKeySetup
                )
            }
        }

        items(uiState.messages, key = { "wiring_${it.id}" }) { turn ->
            DiagnosticChatBubble(turn = turn)
        }
    }
}

@Composable
private fun SavedDiagnosticSessionsTab(
    uiState: AiDiagnosticUiState,
    onLoadSession: (com.example.ai.SavedDiagnosticSession) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (uiState.savedSessions.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text("لا توجد جلسات تشخيص محفوظة بعد", fontWeight = FontWeight.Bold)
                        Text(
                            text = "عند تحليل أي كود عطل أو مخطط كهربائي سيُحفظ هنا تلقائياً للرجوع إليه دون إنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.savedSessions, key = { it.id }) { session ->
                Card(
                    onClick = { onLoadSession(session) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(shape = RoundedCornerShape(6.dp), color = NavyDeep) {
                                    Text(
                                        text = session.faultCode,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = session.vehicleInfo,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${session.messages.size} رسائل • ${session.diagramPaths.size} مخطط • ${ArabicFormatters.formatDateTime(session.updatedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الجلسة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
