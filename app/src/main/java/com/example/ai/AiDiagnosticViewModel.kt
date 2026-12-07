package com.example.ai

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.DtcCodesCodec
import com.example.data.local.RepairOrderEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiDiagnosticViewModel"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DIRECT_REQUEST_TIMEOUT_MS = 50_000L
private const val APP_CHECK_PREFLIGHT_TIMEOUT_MS = 20_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface AiRequestState {
    data object Idle : AiRequestState
    data object Loading : AiRequestState
    data class Streaming(val partialText: String) : AiRequestState
    data class Success(val note: String = "") : AiRequestState
    data class Error(val message: String) : AiRequestState
}

data class AiDiagnosticUiState(
    val activeSection: AiLabSection = AiLabSection.DTC_DIAGNOSIS,
    val sessionId: String = UUID.randomUUID().toString(),
    val vehicleInfo: String = "",
    val faultCode: String = "",
    val symptoms: String = "",
    val offlineSearchQuery: String = "",
    val activeDiagramPath: String? = null,
    val activePdfUriString: String? = null,
    val activePdfLocalPath: String? = null,
    val activePdfPageIndex: Int = 0,
    val activePdfTotalPages: Int = 0,
    val planReport: DiagnosticPlanReport? = null,
    val messages: List<DiagnosticChatTurn> = emptyList(),
    val savedSessions: List<SavedDiagnosticSession> = emptyList(),
    val requestState: AiRequestState = AiRequestState.Idle,
    val statusBanner: String? = null,
    val hasUserApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val activeDirectModel: String = "",
    val isVerifyingApiKey: Boolean = false,
    val apiKeyDialogMessage: String? = null,
    val apiKeyDialogIsError: Boolean = false
)

class AiDiagnosticViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AiDiagnosticUiState())
    val uiState: StateFlow<AiDiagnosticUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedUserKeyConfig: UserApiKeyConfig? = null

    private val automotiveSystemInstructionText: String = """
        أنت مهندس تشخيص أعطال سيارات وكهرباء ومخططات أسلاك معتمد متخصص في سيارات هيونداي وفورد وبقية السيارات الحديثة.
        قواعد العمل الصارمة:
        1. أجب باللغة العربية الفنية الواضحة والمختصرة المستخدمة داخل الورش (مع ذكر المصطلحات التقنية الشائعة مثل Pin وGND وECM وCAN-H/CAN-L والفيوز والكتاوت).
        2. عند تشخيص أكواد الأعطال (DTC)، رتّب الأسباب من الأكثر احتمالاً إلى الأقل، وأعطِ خطوات فحص عملية متسلسلة بالملتيميتر مع القيم المتوقعة (فولت، أوم، استمرارية).
        3. عند قراءة صورة مخطط كهربائي (Wiring Diagram): استخرج فقط ما هو مقروء وواضح في الصورة (أرقام الأفياش والبنّات، ألوان الأسلاك، الفيوزات، الكتاوت، خطوط التغذية والأرضي). إذا كان أي جزء من الصورة غير واضح أو منخفض الدقة فلا تخمّن؛ اطلب من الفني تقريب الكاميرا على المنطقة المحددة.
        4. نبّه دائماً إلى احتياطات السلامة الكهربائية قبل الفحص (مثل فصل البطارية أو الحذر مع خطوط الإيرباج وكمبيوتر المحرك).
    """.trimIndent()

    private val automotiveSystemInstruction: Content by lazy {
        content {
            text(automotiveSystemInstructionText)
        }
    }

    private val directPlanSchemaJson: JSONObject by lazy {
        JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("faultCode", JSONObject().put("type", "STRING"))
                    put("summary", JSONObject().put("type", "STRING"))
                    put("severity", JSONObject().put("type", "STRING"))
                    put(
                        "likelyCauses",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put("items", JSONObject().put("type", "STRING"))
                    )
                    put(
                        "multimeterChecks",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put(
                                "items",
                                JSONObject()
                                    .put("type", "OBJECT")
                                    .put(
                                        "properties",
                                        JSONObject().apply {
                                            put("component", JSONObject().put("type", "STRING"))
                                            put("pinOrLocation", JSONObject().put("type", "STRING"))
                                            put("expectedReading", JSONObject().put("type", "STRING"))
                                            put("procedure", JSONObject().put("type", "STRING"))
                                        }
                                    )
                                    .put("required", JSONArray(listOf("component", "expectedReading", "procedure")))
                            )
                    )
                    put(
                        "wiringFocus",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put("items", JSONObject().put("type", "STRING"))
                    )
                    put("safetyWarning", JSONObject().put("type", "STRING"))
                }
            )
            put("required", JSONArray(listOf("faultCode", "summary", "severity", "likelyCauses", "multimeterChecks")))
        }
    }

    private val diagnosticPlanSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "faultCode" to Schema.string(description = "كود العطل الرئيسي مثل P0300"),
                "summary" to Schema.string(description = "ملخص واضح ومباشر لمعنى العطل بالعربية"),
                "severity" to Schema.string(description = "درجة الخطورة: عاجل أو متوسط أو بسيط مع سبب موجز"),
                "likelyCauses" to Schema.array(
                    items = Schema.string(),
                    description = "الأسباب المرجحة مرتبة من الأرجح إلى الأقل"
                ),
                "multimeterChecks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "component" to Schema.string(description = "القطعة أو الدائرة المطلوب فحصها"),
                            "pinOrLocation" to Schema.string(description = "موقع الفيش أو رقم الطرف/البن أو الفيوز"),
                            "expectedReading" to Schema.string(description = "القراءة المتوقعة بالفولت أو الأوم"),
                            "procedure" to Schema.string(description = "خطوة الفحص العملية للفني")
                        ),
                        optionalProperties = listOf("pinOrLocation")
                    ),
                    description = "خطوات فحص كهربائية مرتبة بالملتيميتر"
                ),
                "wiringFocus" to Schema.array(
                    items = Schema.string(),
                    description = "أبرز نقاط الضفيرة والتوصيلات المطلوب تتبعها في المخطط الكهربائي"
                ),
                "safetyWarning" to Schema.string(description = "تحذير السلامة قبل بدء القياس أو الفك")
            ),
            optionalProperties = listOf("wiringFocus", "safetyWarning")
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = automotiveSystemInstruction
        )

    private fun createStructuredPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = diagnosticPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = automotiveSystemInstruction
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryPlanModel by lazy {
        createStructuredPlanModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createStructuredPlanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    init {
        viewModelScope.launch {
            val loaded = AiDiagnosticStorage.loadSessions(getApplication())
            val keyConfig = AiDiagnosticStorage.loadUserApiKeyConfig(getApplication())
            cachedUserKeyConfig = keyConfig
            _uiState.update {
                it.copy(
                    savedSessions = loaded,
                    hasUserApiKey = keyConfig.isConfigured,
                    maskedApiKey = AiDiagnosticStorage.maskApiKey(keyConfig.apiKey),
                    activeDirectModel = keyConfig.preferredModel
                )
            }
        }
    }

    private suspend fun getOrLoadUserKeyConfig(): UserApiKeyConfig {
        cachedUserKeyConfig?.let { return it }
        val loaded = AiDiagnosticStorage.loadUserApiKeyConfig(getApplication())
        cachedUserKeyConfig = loaded
        return loaded
    }

    fun clearApiKeyDialogFeedback() {
        _uiState.update { it.copy(apiKeyDialogMessage = null, apiKeyDialogIsError = false) }
    }

    fun verifyAndSaveApiKey(rawKey: String) {
        val cleanKey = rawKey.trim()
        if (cleanKey.isBlank()) {
            _uiState.update {
                it.copy(
                    apiKeyDialogMessage = "يرجى لصق مفتاح Gemini API أولاً.",
                    apiKeyDialogIsError = true
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isVerifyingApiKey = true,
                    apiKeyDialogMessage = null,
                    apiKeyDialogIsError = false
                )
            }
            val result = DirectGeminiClient.verifyApiKeyAndDetectModel(cleanKey)
            result.onSuccess { verified ->
                AiDiagnosticStorage.saveUserApiKeyConfig(
                    context = getApplication(),
                    apiKey = cleanKey,
                    preferredModel = verified.activeModel
                )
                val newConfig = UserApiKeyConfig(apiKey = cleanKey, preferredModel = verified.activeModel)
                cachedUserKeyConfig = newConfig
                _uiState.update {
                    it.copy(
                        hasUserApiKey = true,
                        maskedApiKey = AiDiagnosticStorage.maskApiKey(cleanKey),
                        activeDirectModel = verified.activeModel,
                        isVerifyingApiKey = false,
                        apiKeyDialogMessage = "تم التحقق وتفعيل المفتاح بنجاح (${verified.activeModel})",
                        apiKeyDialogIsError = false,
                        requestState = if (it.requestState is AiRequestState.Error) AiRequestState.Idle else it.requestState,
                        statusBanner = "تم تفعيل المشخص الذكي بمفتاحك الشخصي (${verified.activeModel})"
                    )
                }
            }.onFailure { err ->
                val readable = mapReadableError(err as? Exception ?: IllegalStateException(err.message))
                _uiState.update {
                    it.copy(
                        isVerifyingApiKey = false,
                        apiKeyDialogMessage = readable,
                        apiKeyDialogIsError = true
                    )
                }
            }
        }
    }

    fun clearSavedApiKey() {
        viewModelScope.launch {
            AiDiagnosticStorage.clearUserApiKeyConfig(getApplication())
            cachedUserKeyConfig = UserApiKeyConfig()
            _uiState.update {
                it.copy(
                    hasUserApiKey = false,
                    maskedApiKey = "",
                    activeDirectModel = "",
                    apiKeyDialogMessage = "تمت إزالة المفتاح الشخصي من هذا الجهاز.",
                    apiKeyDialogIsError = false,
                    statusBanner = "تم مسح مفتاح Gemini الشخصي"
                )
            }
        }
    }

    fun selectSection(section: AiLabSection) {
        _uiState.update { it.copy(activeSection = section, statusBanner = null) }
    }

    fun updateVehicleInfo(value: String) {
        _uiState.update { it.copy(vehicleInfo = value) }
    }

    fun updateFaultCode(value: String) {
        _uiState.update { it.copy(faultCode = value.uppercase()) }
    }

    fun updateSymptoms(value: String) {
        _uiState.update { it.copy(symptoms = value) }
    }

    fun updateOfflineSearchQuery(value: String) {
        _uiState.update { it.copy(offlineSearchQuery = value) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun resetErrorState() {
        if (_uiState.value.requestState is AiRequestState.Error) {
            _uiState.update { it.copy(requestState = AiRequestState.Idle) }
        }
    }

    fun importContextFromOrder(order: RepairOrderEntity) {
        val dtcList = DtcCodesCodec.decode(order.dtcCodesJson)
        val dtcText = dtcList.joinToString(", ") { dtc ->
            if (dtc.description.isNotBlank()) "${dtc.code} (${dtc.description})" else dtc.code
        }
        val combinedSymptoms = buildString {
            if (order.issueSummary.isNotBlank()) append(order.issueSummary.trim())
            if (order.inspectionNotes.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("ملاحظات الفحص: ${order.inspectionNotes.trim()}")
            }
            if (dtcText.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("الأكواد المسجلة: $dtcText")
            }
        }
        val vehicleStr = buildString {
            append(order.vehicleMakeModel)
            if (order.vinNumber.isNotBlank()) append(" • VIN: ${order.vinNumber}")
        }
        _uiState.update {
            it.copy(
                vehicleInfo = vehicleStr,
                faultCode = dtcList.firstOrNull()?.code ?: it.faultCode,
                symptoms = combinedSymptoms,
                statusBanner = "تم استيراد بيانات المركبة من الأمر ${order.orderCode}"
            )
        }
    }

    fun startNewSession() {
        _uiState.update {
            AiDiagnosticUiState(
                activeSection = it.activeSection,
                savedSessions = it.savedSessions,
                hasUserApiKey = it.hasUserApiKey,
                maskedApiKey = it.maskedApiKey,
                activeDirectModel = it.activeDirectModel
            )
        }
    }

    fun loadSavedSession(session: SavedDiagnosticSession) {
        _uiState.update {
            it.copy(
                activeSection = if (session.diagramPaths.isNotEmpty() && session.planReport == null) {
                    AiLabSection.WIRING_DIAGRAMS
                } else {
                    AiLabSection.DTC_DIAGNOSIS
                },
                sessionId = session.id,
                vehicleInfo = session.vehicleInfo,
                faultCode = session.faultCode,
                symptoms = session.symptoms,
                planReport = session.planReport,
                messages = session.messages,
                activeDiagramPath = session.diagramPaths.lastOrNull(),
                activePdfUriString = null,
                activePdfLocalPath = null,
                activePdfTotalPages = 0,
                requestState = AiRequestState.Idle,
                statusBanner = "تم استعادة جلسة التشخيص"
            )
        }
    }

    fun deleteSavedSession(sessionId: String) {
        viewModelScope.launch {
            val remaining = _uiState.value.savedSessions.filterNot { it.id == sessionId }
            AiDiagnosticStorage.saveSessions(getApplication(), remaining)
            _uiState.update { it.copy(savedSessions = remaining) }
        }
    }

    fun attachDiagramImageUri(uri: Uri) {
        viewModelScope.launch {
            val result = AiDiagnosticStorage.copyDiagramImageFromUri(getApplication(), uri)
            result.onSuccess { savedPath ->
                _uiState.update {
                    it.copy(
                        activeDiagramPath = savedPath,
                        activePdfUriString = null,
                        activePdfLocalPath = null,
                        activePdfTotalPages = 0,
                        activeSection = AiLabSection.WIRING_DIAGRAMS,
                        statusBanner = "تم إرفاق صورة المخطط الكهربائي بنجاح"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error(err.localizedMessage ?: "تعذر تحميل صورة المخطط"))
                }
            }
        }
    }

    fun attachDiagramCapturedFile(filePath: String) {
        val uri = Uri.fromFile(java.io.File(filePath))
        attachDiagramImageUri(uri)
    }

    fun attachPdfWiringUri(uri: Uri, pageIndex: Int = 0) {
        viewModelScope.launch {
            _uiState.update { it.copy(requestState = AiRequestState.Loading) }
            val result = AiDiagnosticStorage.renderPdfPageToImage(getApplication(), uri, pageIndex)
            result.onSuccess { rendered ->
                _uiState.update {
                    it.copy(
                        activeDiagramPath = rendered.imagePath,
                        activePdfUriString = uri.toString(),
                        activePdfLocalPath = rendered.localPdfPath,
                        activePdfPageIndex = rendered.pageIndex,
                        activePdfTotalPages = rendered.totalPages,
                        activeSection = AiLabSection.WIRING_DIAGRAMS,
                        requestState = AiRequestState.Idle,
                        statusBanner = "تم تجهيز صفحة ${rendered.pageIndex + 1} من ${rendered.totalPages} من ملف المخطط"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error(err.localizedMessage ?: "تعذر فتح ملف المخطط PDF"))
                }
            }
        }
    }

    fun switchPdfPage(delta: Int) {
        val snapshot = _uiState.value
        val total = snapshot.activePdfTotalPages
        if (total <= 1) return
        val target = (snapshot.activePdfPageIndex + delta).coerceIn(0, total - 1)
        if (target == snapshot.activePdfPageIndex) return

        val localPath = snapshot.activePdfLocalPath
        if (!localPath.isNullOrBlank()) {
            viewModelScope.launch {
                _uiState.update { it.copy(requestState = AiRequestState.Loading) }
                val result = AiDiagnosticStorage.renderLocalPdfPageToImage(getApplication(), localPath, target)
                result.onSuccess { rendered ->
                    _uiState.update {
                        it.copy(
                            activeDiagramPath = rendered.imagePath,
                            activePdfPageIndex = rendered.pageIndex,
                            activePdfTotalPages = rendered.totalPages,
                            requestState = AiRequestState.Idle,
                            statusBanner = "تم تجهيز صفحة ${rendered.pageIndex + 1} من ${rendered.totalPages} من ملف المخطط"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(requestState = AiRequestState.Error(err.localizedMessage ?: "تعذر فتح صفحة المخطط"))
                    }
                }
            }
        } else {
            val pdfUriStr = snapshot.activePdfUriString ?: return
            attachPdfWiringUri(Uri.parse(pdfUriStr), target)
        }
    }

    fun clearActiveDiagram() {
        _uiState.update {
            it.copy(
                activeDiagramPath = null,
                activePdfUriString = null,
                activePdfLocalPath = null,
                activePdfPageIndex = 0,
                activePdfTotalPages = 0
            )
        }
    }

    fun analyzeFaultCodeStructured() {
        val snapshot = _uiState.value
        val codeClean = snapshot.faultCode.trim().uppercase()
        val symptomsClean = snapshot.symptoms.trim()
        if (codeClean.isBlank() && symptomsClean.isBlank()) {
            _uiState.update {
                it.copy(requestState = AiRequestState.Error("أدخل كود العطل أو وصف الأعراض أولاً قبل التحليل."))
            }
            return
        }
        val prompt = buildString {
            appendLine("أعدّ خطة تشخيص وفحص كهربائي منظمة بالعربية للمركبة التالية:")
            if (snapshot.vehicleInfo.isNotBlank()) appendLine("- المركبة والطراز: ${snapshot.vehicleInfo.trim()}")
            if (codeClean.isNotBlank()) appendLine("- كود العطل (DTC): $codeClean")
            if (symptomsClean.isNotBlank()) appendLine("- الأعراض والملاحظات: $symptomsClean")
            appendLine("ركّز على خطوات القياس العملية بالملتيميتر، أرقام الأطراف أو الحساسات الشائعة، ونقاط الضفيرة الحساسة.")
        }

        viewModelScope.launch {
            _uiState.update { it.copy(requestState = AiRequestState.Loading, statusBanner = null) }
            try {
                val userKeyConfig = getOrLoadUserKeyConfig()
                val jsonString = if (userKeyConfig.isConfigured) {
                    withTimeout(DIRECT_REQUEST_TIMEOUT_MS) {
                        DirectGeminiClient.generateStructuredPlanJson(
                            apiKey = userKeyConfig.apiKey,
                            preferredModel = userKeyConfig.preferredModel,
                            systemInstruction = automotiveSystemInstructionText,
                            prompt = prompt,
                            schemaJson = directPlanSchemaJson
                        )
                    }
                } else {
                    executeWithAppCheckRecovery {
                        runWithFallback(
                            primary = primaryPlanModel,
                            fallback = fallbackPlanModel
                        ) { model ->
                            val buffer = StringBuilder()
                            model.generateContentStream(prompt).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    buffer.append(delta)
                                }
                            }
                            buffer.toString()
                        }
                    }
                }
                if (jsonString.isBlank()) {
                    _uiState.update {
                        it.copy(requestState = AiRequestState.Error("لم يُرجع المساعد استجابة. تأكد من الاتصال بالإنترنت وحاول مجدداً."))
                    }
                    return@launch
                }

                val parsed = parseDiagnosticPlanJson(jsonString, fallbackCode = codeClean)
                _uiState.update {
                    it.copy(
                        planReport = parsed,
                        requestState = AiRequestState.Success("اكتمل إعداد خطة الفحص لكود ${parsed.faultCode}")
                    )
                }
                persistCurrentSession()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Structured fault diagnosis timed out after fallback attempt", e)
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error("انتهت مهلة الاتصال بالمساعد الذكي. تحقق من سرعة الإنترنت وحاول مرة أخرى."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Structured fault diagnosis failed", e)
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error(mapReadableError(e)))
                }
            }
        }
    }

    fun sendDiagnosticMessage(userPrompt: String, includeActiveDiagram: Boolean = false) {
        val cleanPrompt = userPrompt.trim()
        val snapshot = _uiState.value
        val diagramPath = if (includeActiveDiagram) snapshot.activeDiagramPath else null
        if (cleanPrompt.isBlank() && diagramPath == null) return

        val effectivePrompt = cleanPrompt.ifBlank {
            "حلّل هذا المخطط الكهربائي: حدد المكونات الرئيسية، خطوط الموجب والفيوزات، خطوط الأرضي، وأرقام البنّات الظاهرة بوضوح."
        }
        val contextualUserText = buildString {
            if (snapshot.messages.isEmpty()) {
                if (snapshot.vehicleInfo.isNotBlank()) appendLine("المركبة: ${snapshot.vehicleInfo.trim()}")
                if (snapshot.faultCode.isNotBlank()) appendLine("الكود: ${snapshot.faultCode.trim()}")
                if (snapshot.symptoms.isNotBlank() && !includeActiveDiagram) {
                    appendLine("الأعراض: ${snapshot.symptoms.trim()}")
                }
            }
            append(effectivePrompt)
        }

        val userTurn = DiagnosticChatTurn(
            isUser = true,
            text = effectivePrompt,
            diagramPreviewPath = diagramPath ?: ""
        )
        val previousMessages = snapshot.messages
        _uiState.update {
            it.copy(
                messages = previousMessages + userTurn,
                requestState = AiRequestState.Loading,
                statusBanner = null
            )
        }

        viewModelScope.launch {
            try {
                val diagramBitmap = if (diagramPath != null) {
                    AiDiagnosticStorage.loadBitmapForAi(diagramPath, maxDimension = 1600)
                } else {
                    null
                }

                val userKeyConfig = getOrLoadUserKeyConfig()
                val replyText = if (userKeyConfig.isConfigured) {
                    val directHistory = buildDirectChatHistory(previousMessages, snapshot.planReport)
                    withTimeout(DIRECT_REQUEST_TIMEOUT_MS) {
                        DirectGeminiClient.streamChatWithOptionalImage(
                            apiKey = userKeyConfig.apiKey,
                            preferredModel = userKeyConfig.preferredModel,
                            systemInstruction = automotiveSystemInstructionText,
                            history = directHistory,
                            userText = contextualUserText,
                            bitmap = diagramBitmap
                        ) { delta ->
                            val currentText = (_uiState.value.requestState as? AiRequestState.Streaming)?.partialText.orEmpty()
                            _uiState.update { state ->
                                state.copy(requestState = AiRequestState.Streaming(currentText + delta))
                            }
                        }
                    }
                } else {
                    val historyContents = buildChatHistory(previousMessages, snapshot.planReport)
                    val outgoingMessage = content("user") {
                        if (diagramBitmap != null) {
                            image(diagramBitmap)
                        }
                        text(contextualUserText)
                    }

                    executeWithAppCheckRecovery {
                        runWithFallback(
                            primary = primaryChatModel,
                            fallback = fallbackChatModel
                        ) { model ->
                            val chat = model.startChat(history = historyContents)
                            val buffer = StringBuilder()
                            chat.sendMessageStream(outgoingMessage).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    buffer.append(delta)
                                    _uiState.update { state ->
                                        state.copy(requestState = AiRequestState.Streaming(buffer.toString()))
                                    }
                                }
                            }
                            buffer.toString()
                        }
                    }
                }
                diagramBitmap?.recycle()

                if (replyText.isBlank()) {
                    _uiState.update {
                        it.copy(requestState = AiRequestState.Error("لم تصل إجابة من المساعد الذكي. أعد المحاولة."))
                    }
                    return@launch
                }

                val assistantTurn = DiagnosticChatTurn(
                    isUser = false,
                    text = replyText.trim()
                )
                _uiState.update {
                    it.copy(
                        messages = it.messages + assistantTurn,
                        requestState = AiRequestState.Success()
                    )
                }
                persistCurrentSession()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Diagnostic chat timed out after fallback attempt", e)
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error("استغرق التحليل وقتاً طويلاً. يرجى المحاولة مرة أخرى أو تقليل حجم الصورة."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagnostic chat failed", e)
                _uiState.update {
                    it.copy(requestState = AiRequestState.Error(mapReadableError(e)))
                }
            }
        }
    }

    private fun buildChatHistory(
        turns: List<DiagnosticChatTurn>,
        planReport: DiagnosticPlanReport?
    ): List<Content> {
        val history = mutableListOf<Content>()
        if (planReport != null && turns.isEmpty()) {
            history += content("user") {
                text("خطة تشخيص الكود ${planReport.faultCode}")
            }
            history += content("model") {
                text("ملخص الكود: ${planReport.summary}. الأسباب: ${planReport.likelyCauses.joinToString("، ")}.")
            }
        }
        turns.takeLast(10).forEach { turn ->
            history += content(if (turn.isUser) "user" else "model") {
                text(turn.text)
            }
        }
        return history
    }

    private fun buildDirectChatHistory(
        turns: List<DiagnosticChatTurn>,
        planReport: DiagnosticPlanReport?
    ): List<Pair<String, String>> {
        val history = mutableListOf<Pair<String, String>>()
        if (planReport != null && turns.isEmpty()) {
            history += "user" to "خطة تشخيص الكود ${planReport.faultCode}"
            history += "model" to "ملخص الكود: ${planReport.summary}. الأسباب: ${planReport.likelyCauses.joinToString("، ")}."
        }
        turns.takeLast(10).forEach { turn ->
            history += (if (turn.isUser) "user" else "model") to turn.text
        }
        return history
    }

    private suspend fun persistCurrentSession() {
        val snap = _uiState.value
        val existingDiagrams = (snap.savedSessions.find { it.id == snap.sessionId }?.diagramPaths.orEmpty() +
            listOfNotNull(snap.activeDiagramPath))
            .distinct()
        val currentSession = SavedDiagnosticSession(
            id = snap.sessionId,
            vehicleInfo = snap.vehicleInfo.ifBlank { "مركبة بدون اسم" },
            faultCode = snap.faultCode.ifBlank { "فحص عام" },
            symptoms = snap.symptoms,
            planReport = snap.planReport,
            messages = snap.messages,
            diagramPaths = existingDiagrams,
            updatedAt = System.currentTimeMillis()
        )
        val updatedList = (listOf(currentSession) + snap.savedSessions.filterNot { it.id == snap.sessionId })
            .take(40)
        AiDiagnosticStorage.saveSessions(getApplication(), updatedList)
        _uiState.update { it.copy(savedSessions = updatedList) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isAppCheckOrForbiddenError(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return "app check" in msg || "appcheck" in msg || "403" in msg
    }

    private suspend fun <T> executeWithAppCheckRecovery(block: suspend () -> T): T {
        val app = getApplication<Application>()
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            configureAppCheck(app, null)
        }

        val initialTokenResult = withTimeoutOrNull(APP_CHECK_PREFLIGHT_TIMEOUT_MS) {
            preflightAppCheckToken(app, forceRefresh = false)
        }
        if (initialTokenResult != null && initialTokenResult.isFailure) {
            val refreshed = withTimeoutOrNull(APP_CHECK_PREFLIGHT_TIMEOUT_MS) {
                preflightAppCheckToken(app, forceRefresh = true)
            }
            if (refreshed != null && refreshed.isFailure) {
                val err = refreshed.exceptionOrNull() ?: initialTokenResult.exceptionOrNull()
                if (err != null) {
                    throw IllegalStateException("App Check failed: ${err.message.orEmpty()}", err)
                }
            }
        }

        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckOrForbiddenError(e)) {
                throw e
            }
            Log.w(TAG, "Hit App Check / 403 error; forcing App Check token refresh and retrying once", e)
            val refreshed = withTimeoutOrNull(APP_CHECK_PREFLIGHT_TIMEOUT_MS) {
                preflightAppCheckToken(app, forceRefresh = true)
            }
            if (refreshed == null || refreshed.isFailure) {
                val err = refreshed?.exceptionOrNull()
                if (err != null) {
                    throw IllegalStateException("App Check refresh failed: ${err.message.orEmpty()}", err)
                }
                throw e
            }
            block()
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    internal fun mapReadableError(e: Exception): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        val lower = raw.lowercase()
        if (e is DirectGeminiApiException) {
            return when {
                "api key" in lower || "api_key" in lower || e.httpCode == 401 ->
                    "مفتاح Gemini API غير صحيح أو غير مفعّل. تأكد من نسخه كاملاً من Google AI Studio."
                e.httpCode == 403 || "permission_denied" in lower ->
                    "تم رفض المفتاح أو أنه مقيد. تأكد من تفعيل Gemini API للمفتاح في Google AI Studio."
                e.httpCode == 429 || "quota" in lower ->
                    "تم بلوغ حد الطلبات المؤقت (المجاني) لهذا المفتاح — مفتاحك لا يزال سليماً؛ انتظر 30-60 ثانية ثم أعد المحاولة دون الحاجة لمفتاح جديد."
                else -> "خطأ من Gemini API (${e.httpCode}): ${e.message.orEmpty().take(160)}"
            }
        }
        val buildTag = if (BuildConfig.DEBUG) "debug" else "release"
        return when {
            "firebaseapp is not initialized" in lower ->
                "تعذر تهيئة خدمة الذكاء الاصطناعي (Firebase) [$buildTag | $lastFirebaseInitDiagnostic]. أضف مفتاح Gemini شخصي ليعمل فوراً على هاتفك."
            "app check" in lower || "appcheck" in lower || "403" in lower -> {
                val detail = (lastAppCheckError.ifBlank { raw }).replace('\n', ' ').trim().take(150)
                "يتطلب هذا الهاتف تفعيل مفتاح Gemini الشخصي للعمل خارج متجر Google Play [$buildTag | $detail]. اضغط «إعداد مفتاح Gemini» بالأسفل أو من أيقونة المفتاح بالأعلى."
            }
            "network" in lower || "unable to resolve host" in lower || "connect" in lower || "unknownhost" in lower ->
                "لا يوجد اتصال بالإنترنت. أوقف وضع الطيران أو اتصل بالشبكة، أو استخدم مرجع الأكواد المحلي بالأسفل."
            "quota" in lower || "429" in lower ->
                "تم بلوغ حد الطلبات المؤقت. انتظر ثواني وحاول مرة أخرى."
            else -> raw.ifBlank { "حدث خطأ غير متوقع أثناء الاتصال بالمساعد الذكي." }
        }
    }

    internal fun parseDiagnosticPlanJson(jsonString: String, fallbackCode: String): DiagnosticPlanReport =
        DiagnosticPlanJsonParser.parse(jsonString, fallbackCode)
}
