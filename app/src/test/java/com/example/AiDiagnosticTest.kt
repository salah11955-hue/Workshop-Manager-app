package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiDiagnosticStorage
import com.example.ai.DiagnosticChatTurn
import com.example.ai.DiagnosticPlanJsonParser
import com.example.ai.DiagnosticPlanReport
import com.example.ai.MultimeterCheckStep
import com.example.ai.OfflineDtcCatalog
import com.example.ai.SavedDiagnosticSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiDiagnosticTest {

    @Test
    fun `offline dtc catalog matches codes and arabic keywords`() {
        val all = OfflineDtcCatalog.lookup("")
        assertTrue(all.size >= 20)

        val ckpMatches = OfflineDtcCatalog.lookup("p0335")
        assertEquals(1, ckpMatches.size)
        assertEquals("P0335", ckpMatches.first().code)
        assertTrue(ckpMatches.first().arabicTitle.contains("الكرنك"))

        val arabicMatches = OfflineDtcCatalog.lookup("القير")
        assertTrue(arabicMatches.any { it.code == "P0700" })
        assertTrue(arabicMatches.any { it.code == "P0745" })
        assertTrue(arabicMatches.any { it.code == "U0101" })
    }

    @Test
    fun `diagnostic plan json parser extracts structured multimeter plan and applies fallback code`() {
        val sampleJson = """
            {
              "faultCode": "",
              "summary": "انقطاع في دائرة حساس الكرنك",
              "severity": "عاجل",
              "likelyCauses": ["تلف حساس الكرنك", "قطع في سلك الإشارة"],
              "multimeterChecks": [
                {
                  "component": "حساس الكرنك CKP",
                  "pinOrLocation": "الطرف 1 و 2 في الفيش",
                  "expectedReading": "850 أوم تقريباً أو 5 فولت مرجعي",
                  "procedure": "افصل الفيش وقس المقاومة والجهد عند فتح السويتش"
                }
              ],
              "wiringFocus": ["تتبع السلك الأصفر إلى طرف ECM رقم 44"],
              "safetyWarning": "أغلق السويتش قبل فصل الفيش"
            }
        """.trimIndent()

        val report = DiagnosticPlanJsonParser.parse(sampleJson, fallbackCode = "P0335")
        assertEquals("P0335", report.faultCode)
        assertEquals("عاجل", report.severity)
        assertEquals(2, report.likelyCauses.size)
        assertEquals(1, report.multimeterChecks.size)
        assertEquals("حساس الكرنك CKP", report.multimeterChecks.first().component)
        assertEquals(1, report.wiringFocus.size)
        assertTrue(report.safetyWarning.contains("السويتش"))
    }

    @Test
    fun `diagnostic sessions json storage round trips saved sessions accurately`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val session = SavedDiagnosticSession(
            id = "sess-test-1",
            vehicleInfo = "هيونداي إلنترا 2020",
            faultCode = "P0300",
            symptoms = "تقطيع عند الوقوف",
            planReport = DiagnosticPlanReport(
                faultCode = "P0300",
                summary = "تقطيع متعدد في الأسطوانات",
                severity = "متوسط",
                likelyCauses = listOf("تلف البواجي"),
                multimeterChecks = listOf(
                    MultimeterCheckStep(
                        component = "كويلات الإشعال",
                        pinOrLocation = "طرف التغذية الموجب",
                        expectedReading = "12 فولت",
                        procedure = "تأكد من وصول 12 فولت عند فتح السويتش"
                    )
                )
            ),
            messages = listOf(
                DiagnosticChatTurn(isUser = true, text = "ما رقم الفيوز؟"),
                DiagnosticChatTurn(isUser = false, text = "فيوز IGN COIL 20A")
            ),
            diagramPaths = listOf("/tmp/sample_diagram.jpg"),
            updatedAt = 1_700_000_000_000L
        )

        AiDiagnosticStorage.saveSessions(context, listOf(session))
        val loaded = AiDiagnosticStorage.loadSessions(context)

        assertEquals(1, loaded.size)
        val restored = loaded.first()
        assertEquals("sess-test-1", restored.id)
        assertEquals("هيونداي إلنترا 2020", restored.vehicleInfo)
        assertEquals("P0300", restored.faultCode)
        assertNotNull(restored.planReport)
        assertEquals(1, restored.planReport?.multimeterChecks?.size)
        assertEquals(2, restored.messages.size)
        assertEquals("/tmp/sample_diagram.jpg", restored.diagramPaths.first())
    }

    @Test
    fun `firebase app options resolve from resources and configureAppCheck initializes default app`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val options = com.google.firebase.FirebaseOptions.fromResource(context)
        assertNotNull("FirebaseOptions.fromResource(context) must not be null", options)
        assertEquals("1:6658123456:android:c5d477e39bd637e7c0ef25", options?.applicationId)

        com.example.ai.configureAppCheck(context, null)
        val apps = com.google.firebase.FirebaseApp.getApps(context)
        assertTrue("Expected default FirebaseApp to be initialized", apps.isNotEmpty())
        val defaultApp = com.google.firebase.FirebaseApp.getInstance()
        assertEquals("gen-lang-client-0929190885", defaultApp.options.projectId)
        assertTrue("Expected non-blank App Check diagnostic", com.example.ai.lastAppCheckDiagnostic.isNotBlank())

        val fallbackOptions = com.example.ai.buildFirebaseOptionsFromStringResources(context)
        assertNotNull("Direct resource FirebaseOptions fallback must resolve", fallbackOptions)
        assertEquals("1:6658123456:android:c5d477e39bd637e7c0ef25", fallbackOptions?.applicationId)
        assertEquals("gen-lang-client-0929190885", fallbackOptions?.projectId)

        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ai.AiDiagnosticViewModel(app)
        val mapped = vm.mapReadableError(IllegalStateException("403 App Check token rejected"))
        assertTrue(mapped.contains("مفتاح Gemini"))

        val invalidKeyMsg = vm.mapReadableError(
            com.example.ai.DirectGeminiApiException(
                httpCode = 400,
                apiStatus = "INVALID_ARGUMENT",
                message = "API key not valid. Please pass a valid API key."
            )
        )
        assertTrue(invalidKeyMsg.contains("غير صحيح"))
    }

    @Test
    fun `user api key config persists locally and direct gemini helpers parse models and responses`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AiDiagnosticStorage.saveUserApiKeyConfig(
            context = context,
            apiKey = "AIzaSyTestKeyExample123456",
            preferredModel = "gemini-2.5-flash"
        )
        val loaded = AiDiagnosticStorage.loadUserApiKeyConfig(context)
        assertTrue(loaded.isConfigured)
        assertEquals("AIzaSyTestKeyExample123456", loaded.apiKey)
        assertEquals("gemini-2.5-flash", loaded.preferredModel)
        assertEquals("AIzaSy••••3456", AiDiagnosticStorage.maskApiKey(loaded.apiKey))

        AiDiagnosticStorage.clearUserApiKeyConfig(context)
        val cleared = AiDiagnosticStorage.loadUserApiKeyConfig(context)
        assertEquals("", cleared.apiKey)
        assertTrue(!cleared.isConfigured)

        val modelsJson = """
            {
              "models": [
                {"name": "models/text-embedding-004", "supportedGenerationMethods": ["embedContent"]},
                {"name": "models/gemini-2.5-pro", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/gemini-2.5-flash", "supportedGenerationMethods": ["generateContent"]}
              ]
            }
        """.trimIndent()
        val parsedModels = com.example.ai.DirectGeminiClient.extractGenerateModelsFromJson(modelsJson)
        assertEquals(listOf("gemini-2.5-pro", "gemini-2.5-flash"), parsedModels)
        assertEquals("gemini-2.5-flash", com.example.ai.DirectGeminiClient.pickBestModel(parsedModels))

        val responseJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {"text": "internal thought", "thought": true},
                      {"text": "الفيوز رقم 14"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("الفيوز رقم 14", com.example.ai.DirectGeminiClient.extractTextFromResponseJson(responseJson))
    }

    @Test
    fun `renderLocalPdfPageToImage returns helpful Arabic error when file is missing or unreadable`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingResult = AiDiagnosticStorage.renderLocalPdfPageToImage(
            context = context,
            localPdfPath = "/tmp/does_not_exist_wiring.pdf",
            pageIndex = 0
        )
        assertTrue(missingResult.isFailure)
        val msg = missingResult.exceptionOrNull()?.message ?: ""
        assertTrue("Expected Arabic error message, got: $msg", msg.contains("تعذر"))
    }
}
