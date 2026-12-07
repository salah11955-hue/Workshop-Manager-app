package com.example.ai

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AiLabSection(val arabicLabel: String) {
    DTC_DIAGNOSIS("تشخيص الأعطال"),
    WIRING_DIAGRAMS("المخططات الكهربائية"),
    SAVED_SESSIONS("سجل الفحوصات")
}

@JsonClass(generateAdapter = true)
data class MultimeterCheckStep(
    val component: String = "",
    val pinOrLocation: String = "",
    val expectedReading: String = "",
    val procedure: String = ""
)

@JsonClass(generateAdapter = true)
data class DiagnosticPlanReport(
    val faultCode: String = "",
    val summary: String = "",
    val severity: String = "",
    val likelyCauses: List<String> = emptyList(),
    val multimeterChecks: List<MultimeterCheckStep> = emptyList(),
    val wiringFocus: List<String> = emptyList(),
    val safetyWarning: String = ""
)

@JsonClass(generateAdapter = true)
data class DiagnosticChatTurn(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val diagramPreviewPath: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SavedDiagnosticSession(
    val id: String = UUID.randomUUID().toString(),
    val vehicleInfo: String = "",
    val faultCode: String = "",
    val symptoms: String = "",
    val planReport: DiagnosticPlanReport? = null,
    val messages: List<DiagnosticChatTurn> = emptyList(),
    val diagramPaths: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class OfflineDtcInfo(
    val code: String,
    val system: String,
    val arabicTitle: String,
    val quickHint: String
)

object OfflineDtcCatalog {
    val commonCodes: List<OfflineDtcInfo> = listOf(
        OfflineDtcInfo("P0300", "الإشعال / المحرك", "تقطيع عشوائي أو متعدد في الأسطوانات", "افحص البواجي والكويلات وضغط الوقود وتهريب الهواء"),
        OfflineDtcInfo("P0301", "الإشعال / المحرك", "فقدان إشعال بالأسطوانة رقم 1", "بدّل كويل 1 بأسطوانة أخرى وتابع انتقال العطل"),
        OfflineDtcInfo("P0335", "حساسات المحرك", "عطل بدائرة حساس الكرنك (CKP)", "افحص التغذية والأرضي وإشارة الحساس والفيش"),
        OfflineDtcInfo("P0340", "حساسات المحرك", "عطل بدائرة حساس الكام شفت (CMP)", "افحص مقاومة الحساس وتغذية 5V/12V وسير/جنزير التوقيت"),
        OfflineDtcInfo("P0420", "نظام العادم والبيئة", "انخفاض كفاءة دبة التلوث (Bank 1)", "قارن قراءة حساس الشكمان الأمامي بالخلفي وتأكد من عدم وجود تنسيم"),
        OfflineDtcInfo("P0171", "الوقود والهواء", "خليط فقير (هواء زائد / وقود قليل - Bank 1)", "افحص ليات الفاكيوم وحساس MAF وضغط طرمبة البنزين"),
        OfflineDtcInfo("P0172", "الوقود والهواء", "خليط غني (وقود زائد - Bank 1)", "افحص البخاخات وحساس MAF وضغط الراجع"),
        OfflineDtcInfo("P0102", "الوقود والهواء", "انخفاض جهد حساس تدفق الهواء (MAF)", "افحص فيوز التغذية والسلك الأرضي وقراءة الفولت على طرف الإشارة"),
        OfflineDtcInfo("P0115", "تبريد المحرك", "عطل دائرة حساس حرارة ماء المحرك (ECT)", "قِس مقاومة الحساس وتأكد من ثبات سلك الإشارة 5V والأرضي"),
        OfflineDtcInfo("P0122", "الخانق / البوابة", "انخفاض جهد حساس TPS (دعسة/بوابة)", "افحص تغذية 5V المرجعية وتوصيل الضفيرة للبوابة"),
        OfflineDtcInfo("P2135", "الخانق / البوابة", "عدم تطابق قراءتي حساس البوابة A/B", "نظّف البوابة وافحص فيش البوابة وأسلاكها حتى كمبيوتر المحرك"),
        OfflineDtcInfo("P0505", "الهواء والتشغيل", "عطل نظام التحكم بسرعة الخمول (Idle)", "افحص بوابة الهواء وتهريب الفاكيوم وبلف التبخير"),
        OfflineDtcInfo("P0627", "دائرة الوقود", "انقطاع بدائرة تحكم طرمبة الوقود", "افحص كتاوت وفيوز الطرمبة والأرضي الواصل للتانكي"),
        OfflineDtcInfo("P0700", "القير الأوتوماتيك", "طلب إضاءة لمبة الأعطال من كمبيوتر القير (TCM)", "يلزم قراءة أكواد كمبيوتر القير مباشرة وتفقد فيش القير"),
        OfflineDtcInfo("P0741", "القير الأوتوماتيك", "خلل أداء كلتش الطنجرة (TCC)", "افحص مستوى وجودة زيت القير وحساس/بلف الطنجرة والضفيرة"),
        OfflineDtcInfo("P0745", "القير الأوتوماتيك", "عطل بلف ضغط زيت القير الرئيسي (PC Solenoid A)", "افحص مقاومة البلف وتغذية كمبيوتر القير وضفيرة البلوف"),
        OfflineDtcInfo("P1690", "هيونداي / كيا", "عدم استجابة منظومة الحماية (Immobilizer)", "افحص هوائي السويتش وتغذية وحدة السمارت كي والاتصال بـ ECM"),
        OfflineDtcInfo("U0100", "شبكة الاتصال CAN", "انقطاع الاتصال مع كمبيوتر المحرك (ECM/PCM)", "افحص فيوزات ECM، خطوط CAN-H/CAN-L (~60 أوم)، والأرضي الرئيسي"),
        OfflineDtcInfo("U0101", "شبكة الاتصال CAN", "انقطاع الاتصال مع كمبيوتر القير (TCM)", "افحص تغذية TCM وخطوط CAN المجدولة ومقاومة النهاية"),
        OfflineDtcInfo("U0121", "شبكة الاتصال CAN", "انقطاع الاتصال مع وحدة الفرامل ABS", "افحص فيوزات ABS الرئيسية والأرضي وأسلاك الشبكة"),
        OfflineDtcInfo("C1200", "الفرامل ABS", "عطل حساس سرعة العجلة الأمامي الأيسر", "افحص مقاومة الحساس أو تغذية 12V ونظافة ترس الحساس"),
        OfflineDtcInfo("B1000", "الكهرباء والهيكل", "عطل داخلي/اتصال بوحدة التحكم بالهيكل (BCM)", "افحص نقاط التأريض (GND) وتغذية علبة الفيوزات الداخلية")
    )

    fun lookup(query: String): List<OfflineDtcInfo> {
        val clean = query.trim().uppercase()
        if (clean.isBlank()) return commonCodes
        return commonCodes.filter {
            it.code.contains(clean, ignoreCase = true) ||
                it.system.contains(query.trim(), ignoreCase = true) ||
                it.arabicTitle.contains(query.trim(), ignoreCase = true)
        }
    }
}

object DiagnosticPlanJsonParser {
    fun parse(jsonString: String, fallbackCode: String = ""): DiagnosticPlanReport {
        val trimmed = jsonString.trim()
        val obj = runCatching { org.json.JSONObject(trimmed) }.getOrElse {
            val firstBrace = trimmed.indexOf('{')
            val lastBrace = trimmed.lastIndexOf('}')
            if (firstBrace in 0 until lastBrace) {
                org.json.JSONObject(trimmed.substring(firstBrace, lastBrace + 1))
            } else {
                throw it
            }
        }
        val causesArr = obj.optJSONArray("likelyCauses")
        val causes = buildList {
            if (causesArr != null) {
                for (i in 0 until causesArr.length()) {
                    val item = causesArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val checksArr = obj.optJSONArray("multimeterChecks")
        val checks = buildList {
            if (checksArr != null) {
                for (i in 0 until checksArr.length()) {
                    val item = checksArr.optJSONObject(i) ?: continue
                    add(
                        MultimeterCheckStep(
                            component = item.optString("component"),
                            pinOrLocation = item.optString("pinOrLocation"),
                            expectedReading = item.optString("expectedReading"),
                            procedure = item.optString("procedure")
                        )
                    )
                }
            }
        }
        val wiringArr = obj.optJSONArray("wiringFocus")
        val wiring = buildList {
            if (wiringArr != null) {
                for (i in 0 until wiringArr.length()) {
                    val item = wiringArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        return DiagnosticPlanReport(
            faultCode = obj.optString("faultCode").ifBlank { fallbackCode.ifBlank { "تشخيص" } },
            summary = obj.optString("summary"),
            severity = obj.optString("severity"),
            likelyCauses = causes,
            multimeterChecks = checks,
            wiringFocus = wiring,
            safetyWarning = obj.optString("safetyWarning")
        )
    }
}

