package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ai.AiRequestState
import com.example.ai.DiagnosticChatTurn
import com.example.ai.DiagnosticPlanReport
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusBlueBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.ArabicFormatters
import java.io.File

@Composable
fun AiRequestStatusBanner(
    requestState: AiRequestState,
    onDismissError: () -> Unit,
    onOpenApiKeySetup: (() -> Unit)? = null
) {
    when (requestState) {
        AiRequestState.Loading -> {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = StatusBlueBg),
                border = BorderStroke(1.dp, StatusBlue.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_loading_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = StatusBlue
                    )
                    Text(
                        text = "جاري التحليل التشخيصي عبر الوكيل الذكي...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                }
            }
        }
        is AiRequestState.Streaming -> {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, RacingOrange.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_streaming_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = RacingOrange
                        )
                        Text(
                            text = "يكتب الوكيل خطوات الفحص...",
                            style = MaterialTheme.typography.labelLarge,
                            color = RacingOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = requestState.partialText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        is AiRequestState.Error -> {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = StatusCrimsonBg),
                border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_error_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusCrimson)
                        Text(
                            text = requestState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7F1D1D),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val needsKeyAction = onOpenApiKeySetup != null && (
                            requestState.message.contains("مفتاح", ignoreCase = true) ||
                                requestState.message.contains("App Check", ignoreCase = true) ||
                                requestState.message.contains("403")
                            ) && !requestState.message.contains("لا يزال سليماً")
                        if (needsKeyAction && onOpenApiKeySetup != null) {
                            FilledTonalButton(
                                onClick = onOpenApiKeySetup,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("ai_error_open_key_btn")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إعداد مفتاح Gemini", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        TextButton(
                            onClick = onDismissError,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("إغلاق", color = StatusCrimson)
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@Composable
fun DiagnosticPlanReportCard(report: DiagnosticPlanReport) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_structured_plan_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NavyDeep
                    ) {
                        Text(
                            text = report.faultCode,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "خطة الفحص المنظمة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (report.severity.isNotBlank()) {
                    val isUrgent = report.severity.contains("عاجل")
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isUrgent) StatusCrimsonBg else StatusAmberBg
                    ) {
                        Text(
                            text = report.severity,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUrgent) StatusCrimson else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (report.summary.isNotBlank()) {
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }

            if (report.safetyWarning.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusAmberBg,
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = report.safetyWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }

            if (report.likelyCauses.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Text(
                    text = "الأسباب المرجحة (بالترتيب)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    report.likelyCauses.forEachIndexed { idx, cause ->
                        Text(
                            text = "${idx + 1}. $cause",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (report.multimeterChecks.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = StatusEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "خطوات القياس بالملتيميتر",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.multimeterChecks.forEachIndexed { index, step ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}. ${step.component}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (step.expectedReading.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = StatusEmeraldBg
                                        ) {
                                            Text(
                                                text = step.expectedReading,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = StatusEmerald,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (step.pinOrLocation.isNotBlank()) {
                                    Text(
                                        text = "الموقع / البنّات: ${step.pinOrLocation}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                if (step.procedure.isNotBlank()) {
                                    Text(
                                        text = step.procedure,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (report.wiringFocus.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Cable,
                        contentDescription = null,
                        tint = StatusBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "نقاط تتبع الضفيرة والمخطط الكهربائي",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    report.wiringFocus.forEach { point ->
                        Text("• $point", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticChatBubble(turn: DiagnosticChatTurn) {
    val bgColor = if (turn.isUser) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (turn.isUser) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (turn.isUser) Icons.Rounded.Person else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (turn.isUser) MaterialTheme.colorScheme.secondary else RacingOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (turn.isUser) "سؤال الفني" else "الوكيل التشخيصي",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = ArabicFormatters.formatDateTime(turn.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (turn.diagramPreviewPath.isNotBlank() && File(turn.diagramPreviewPath).exists()) {
                AsyncImage(
                    model = File(turn.diagramPreviewPath),
                    contentDescription = "صورة المخطط المرفق",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
            Text(
                text = turn.text,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun ZoomableDiagramFullscreenDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0A121D),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = File(imagePath),
                    contentDescription = "معاينة مكبرة للمخطط الكهربائي",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = newScale
                                offset = if (newScale > 1f) {
                                    Offset(offset.x + pan.x, offset.y + pan.y)
                                } else {
                                    Offset.Zero
                                }
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("اسحب وقرّب بإصبعين للتكبير", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(50))
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق التكبير", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun AiLabAboutCreatorDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ElectricalServices,
                contentDescription = null,
                tint = RacingOrange,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text("المشخص الذكي والمخططات الكهربائية", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "قسم تجريبي مستقل لمتابعة أكواد الأعطال (OBD/DTC) وفحص المخططات الكهربائية بالذكاء الاصطناعي وتحديد نقاط القياس خطوة بخطوة، تمهيداً لاعتماده أو ربطه الكامل مستقبلاً بأوامر الإصلاح.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusAmberBg,
                    border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = RacingOrange, modifier = Modifier.size(16.dp))
                            Text(
                                text = "إعداد وفكرة: صلاح السروري",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        Text(
                            text = "نسألكم الدعاء له بالرحمة والمغفرة، وأن يكون هذا العمل علماً نافعاً لمن ينتفع به من فنيي السيارات.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF334155),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
fun AiGeminiApiKeyDialog(
    hasUserApiKey: Boolean,
    maskedApiKey: String,
    activeDirectModel: String,
    isVerifying: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onVerifyAndSave: (String) -> Unit,
    onClearKey: () -> Unit,
    onDismiss: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = if (hasUserApiKey) StatusEmerald else RacingOrange,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "تشغيل المشخص الذكي بمفتاح Gemini",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasUserApiKey) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StatusEmeraldBg,
                        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "المفتاح مفعّل: $maskedApiKey",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46)
                                )
                                if (activeDirectModel.isNotBlank()) {
                                    Text(
                                        text = "النموذج النشط: $activeDirectModel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF065F46)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "لعمل المشخص الذكي مباشرة على أي هاتف دون قيود متجر Google Play:",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "1. افتح Google AI Studio وأنشئ مفتاح API مجاني.\n2. انسخ المفتاح (يبدأ بـ AIza) والصقه بالأسفل.\n3. يُحفظ المفتاح على جهازك فقط.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_open_aistudio_key_url_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("الحصول على مفتاح مجاني من Google AI Studio", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text(if (hasUserApiKey) "استبدال المفتاح بمفتاح جديد" else "الصق مفتاح Gemini API هنا") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    enabled = !isVerifying,
                    visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKeyText = !showKeyText }) {
                            Icon(
                                imageVector = if (showKeyText) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKeyText) "إخفاء المفتاح" else "إظهار المفتاح"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_key_input")
                )

                if (!feedbackMessage.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (feedbackIsError) StatusCrimsonBg else StatusEmeraldBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (feedbackIsError) Color(0xFF7F1D1D) else Color(0xFF065F46),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                if (hasUserApiKey) {
                    TextButton(
                        onClick = onClearKey,
                        enabled = !isVerifying,
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("ai_api_key_clear_btn")
                    ) {
                        Text("إزالة المفتاح المحفوظ", color = StatusCrimson, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onVerifyAndSave(apiKeyInput) },
                enabled = !isVerifying && apiKeyInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange, contentColor = Color.White),
                modifier = Modifier.testTag("ai_api_key_save_btn")
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("جاري الفحص...")
                } else {
                    Text("فحص وحفظ المفتاح")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isVerifying
            ) {
                Text("إغلاق")
            }
        }
    )
}

