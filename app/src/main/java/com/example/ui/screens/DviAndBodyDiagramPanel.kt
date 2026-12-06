package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CarCrash
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.model.DamageSeverity
import com.example.model.DtcCodeItem
import com.example.model.DviCheckItem
import com.example.model.DviCondition
import com.example.model.VehicleDamageMarker
import com.example.model.VehicleZone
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
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DviAndBodyDiagramPanel(
    dviList: List<DviCheckItem>,
    markers: List<VehicleDamageMarker>,
    dtcCodes: List<DtcCodeItem> = emptyList(),
    inspectionNotes: String = "",
    onDviChange: (List<DviCheckItem>) -> Unit,
    onMarkersChange: (List<VehicleDamageMarker>) -> Unit,
    onDtcCodesChange: (List<DtcCodeItem>) -> Unit = {},
    onInspectionNotesChange: (String) -> Unit = {},
    onSaveDviAndDamage: (List<DviCheckItem>, List<VehicleDamageMarker>, List<DtcCodeItem>, String) -> Unit,
    onExportDviPdf: () -> Unit
) {
    var editingZone by rememberSaveable { mutableStateOf<VehicleZone?>(null) }
    var newDtcCode by rememberSaveable { mutableStateOf("") }
    var newDtcDesc by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Vehicle Body Acceptance Diagram Section
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.CarCrash, contentDescription = null, tint = RacingOrange)
            Text(
                text = "مخطط فحص الهيكل الخارجي عند الاستلام",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "اضغط مباشرة على أي جزء من رسم السيارة أو اختر المنطقة من الأسفل لتسجيل الخدوش والصدمات:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // High-contrast interactive top-down Car Schematic
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.5.dp, NavyDeep.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            ) {
                // Interactive Canvas Vehicle Top-Down Blueprint
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { tapOffset ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val carW = (w * 0.44f).coerceAtMost(210f)
                                val left = (w - carW) / 2f
                                val right = left + carW
                                val relY = tapOffset.y / h.coerceAtLeast(1f)
                                val zone = when {
                                    tapOffset.x < left + carW * 0.16f && relY in 0.22f..0.78f -> VehicleZone.LEFT_SIDE
                                    tapOffset.x > right - carW * 0.16f && relY in 0.22f..0.78f -> VehicleZone.RIGHT_SIDE
                                    relY < 0.13f -> VehicleZone.FRONT_BUMPER
                                    relY < 0.27f -> VehicleZone.HOOD
                                    relY < 0.40f -> VehicleZone.WINDSHIELD
                                    relY < 0.65f -> VehicleZone.ROOF
                                    relY < 0.85f -> VehicleZone.REAR_TRUNK
                                    else -> VehicleZone.REAR_BUMPER
                                }
                                editingZone = zone
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height

                    // Blueprint grid lines
                    val gridColor = Color(0xFFCBD5E1).copy(alpha = 0.45f)
                    val cols = 8
                    val rows = 8
                    for (i in 1 until cols) {
                        val x = w * i / cols
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    }
                    for (j in 1 until rows) {
                        val y = h * j / rows
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }

                    val carW = (w * 0.42f).coerceIn(115f, 200f)
                    val carH = h * 0.84f
                    val left = (w - carW) / 2f
                    val top = (h - carH) / 2f
                    val right = left + carW
                    val bottom = top + carH
                    val centerX = w / 2f

                    // 4 Tires (protruding left and right)
                    val tirePaintColor = Color(0xFF1E293B)
                    val tireW = carW * 0.10f
                    val tireH = carH * 0.16f
                    val frontTireY = top + carH * 0.16f
                    val rearTireY = bottom - carH * 0.30f
                    drawRoundRect(tirePaintColor, Offset(left - tireW * 0.55f, frontTireY), Size(tireW, tireH), CornerRadius(6f, 6f))
                    drawRoundRect(tirePaintColor, Offset(right - tireW * 0.45f, frontTireY), Size(tireW, tireH), CornerRadius(6f, 6f))
                    drawRoundRect(tirePaintColor, Offset(left - tireW * 0.55f, rearTireY), Size(tireW, tireH), CornerRadius(6f, 6f))
                    drawRoundRect(tirePaintColor, Offset(right - tireW * 0.45f, rearTireY), Size(tireW, tireH), CornerRadius(6f, 6f))

                    // Side Mirrors
                    val mirrorY = top + carH * 0.33f
                    val mirrorW = carW * 0.11f
                    val mirrorH = carH * 0.055f
                    drawRoundRect(NavyDeep, Offset(left - mirrorW * 0.8f, mirrorY), Size(mirrorW, mirrorH), CornerRadius(5f, 5f))
                    drawRoundRect(NavyDeep, Offset(right - mirrorW * 0.2f, mirrorY), Size(mirrorW, mirrorH), CornerRadius(5f, 5f))

                    // Main Vehicle Body Silhouette (Sculpted Top-Down)
                    val bodyPath = Path().apply {
                        moveTo(left + carW * 0.18f, top)
                        lineTo(right - carW * 0.18f, top)
                        quadraticTo(right, top, right, top + carH * 0.10f)
                        lineTo(right, bottom - carH * 0.08f)
                        quadraticTo(right, bottom, right - carW * 0.16f, bottom)
                        lineTo(left + carW * 0.16f, bottom)
                        quadraticTo(left, bottom, left, bottom - carH * 0.08f)
                        lineTo(left, top + carH * 0.10f)
                        quadraticTo(left, top, left + carW * 0.18f, top)
                        close()
                    }
                    drawPath(path = bodyPath, color = Color(0xFFE2E8F0))
                    drawPath(path = bodyPath, color = NavyDeep, style = Stroke(width = 3.5f))

                    // Front Headlights (warm amber/white) & Grille
                    val lightW = carW * 0.18f
                    val lightH = carH * 0.045f
                    drawRoundRect(Color(0xFFF59E0B), Offset(left + carW * 0.08f, top + 4f), Size(lightW, lightH), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFFF59E0B), Offset(right - carW * 0.08f - lightW, top + 4f), Size(lightW, lightH), CornerRadius(6f, 6f))
                    drawLine(
                        color = NavyDeep.copy(alpha = 0.55f),
                        start = Offset(centerX - carW * 0.16f, top + 6f),
                        end = Offset(centerX + carW * 0.16f, top + 6f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )

                    // Hood crease lines
                    drawLine(NavyDeep.copy(alpha = 0.35f), Offset(left + carW * 0.24f, top + carH * 0.08f), Offset(left + carW * 0.20f, top + carH * 0.27f), 1.8f)
                    drawLine(NavyDeep.copy(alpha = 0.35f), Offset(right - carW * 0.24f, top + carH * 0.08f), Offset(right - carW * 0.20f, top + carH * 0.27f), 1.8f)

                    // Windshield
                    val windshieldPath = Path().apply {
                        moveTo(left + carW * 0.16f, top + carH * 0.27f)
                        lineTo(right - carW * 0.16f, top + carH * 0.27f)
                        lineTo(right - carW * 0.12f, top + carH * 0.41f)
                        lineTo(left + carW * 0.12f, top + carH * 0.41f)
                        close()
                    }
                    drawPath(windshieldPath, Color(0xFF334155).copy(alpha = 0.78f))
                    drawPath(windshieldPath, NavyDeep, style = Stroke(width = 2f))

                    // Cabin Roof & Side Windows Outline
                    drawRoundRect(
                        color = Color(0xFFF1F5F9),
                        topLeft = Offset(left + carW * 0.13f, top + carH * 0.42f),
                        size = Size(carW * 0.74f, carH * 0.25f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = NavyDeep.copy(alpha = 0.65f),
                        topLeft = Offset(left + carW * 0.13f, top + carH * 0.42f),
                        size = Size(carW * 0.74f, carH * 0.25f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 2f)
                    )

                    // Rear Glass
                    val rearGlassPath = Path().apply {
                        moveTo(left + carW * 0.14f, top + carH * 0.68f)
                        lineTo(right - carW * 0.14f, top + carH * 0.68f)
                        lineTo(right - carW * 0.18f, top + carH * 0.80f)
                        lineTo(left + carW * 0.18f, top + carH * 0.80f)
                        close()
                    }
                    drawPath(rearGlassPath, Color(0xFF334155).copy(alpha = 0.72f))
                    drawPath(rearGlassPath, NavyDeep, style = Stroke(width = 2f))

                    // Rear Taillights (crimson)
                    drawRoundRect(StatusCrimson, Offset(left + carW * 0.08f, bottom - lightH - 4f), Size(lightW, lightH * 0.85f), CornerRadius(5f, 5f))
                    drawRoundRect(StatusCrimson, Offset(right - carW * 0.08f - lightW, bottom - lightH - 4f), Size(lightW, lightH * 0.85f), CornerRadius(5f, 5f))

                    // Highlight all marked damage zones on the car diagram
                    markers.forEach { marker ->
                        val color = when (marker.severity) {
                            DamageSeverity.SCRATCH -> StatusAmber
                            DamageSeverity.DENT -> RacingOrange
                            DamageSeverity.PAINT -> StatusBlue
                            DamageSeverity.BROKEN -> StatusCrimson
                        }
                        val pos = when (marker.zoneId) {
                            VehicleZone.FRONT_BUMPER.zoneId -> Offset(centerX, top + 10f)
                            VehicleZone.HOOD.zoneId -> Offset(centerX, top + carH * 0.17f)
                            VehicleZone.WINDSHIELD.zoneId -> Offset(centerX, top + carH * 0.34f)
                            VehicleZone.ROOF.zoneId -> Offset(centerX, top + carH * 0.54f)
                            VehicleZone.LEFT_SIDE.zoneId -> Offset(left + 4f, top + carH * 0.52f)
                            VehicleZone.RIGHT_SIDE.zoneId -> Offset(right - 4f, top + carH * 0.52f)
                            VehicleZone.REAR_TRUNK.zoneId -> Offset(centerX, top + carH * 0.86f)
                            VehicleZone.REAR_BUMPER.zoneId -> Offset(centerX, bottom - 10f)
                            else -> Offset(centerX, top + carH / 2f)
                        }
                        drawCircle(color = color.copy(alpha = 0.32f), radius = 18f, center = pos)
                        drawCircle(color = Color.White, radius = 10f, center = pos)
                        drawCircle(color = color, radius = 7.5f, center = pos)
                    }
                }

                // Clear directional reference labels on top of blueprint
                Text(
                    text = "▲ المقدمة",
                    style = MaterialTheme.typography.labelSmall,
                    color = NavyDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Text(
                    text = "▼ الخلف",
                    style = MaterialTheme.typography.labelSmall,
                    color = NavyDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
                Surface(
                    color = NavyDeep.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Text(
                        text = "يسار",
                        style = MaterialTheme.typography.labelSmall,
                        color = NavyDeep,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    color = NavyDeep.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Text(
                        text = "يمين",
                        style = MaterialTheme.typography.labelSmall,
                        color = NavyDeep,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VehicleZone.entries.forEach { zone ->
                val marked = markers.any { it.zoneId == zone.zoneId }
                FilterChip(
                    selected = marked,
                    onClick = { editingZone = zone },
                    label = {
                        Text(
                            text = zone.arabicLabel,
                            fontWeight = if (marked) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = RacingOrange.copy(alpha = 0.22f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        if (markers.isNotEmpty()) {
            markers.forEach { marker ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusAmberBg,
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${marker.zoneLabel}: ${marker.severity.arabicLabel}" +
                                if (marker.note.isNotBlank()) " — ${marker.note}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onMarkersChange(markers.filterNot { it.id == marker.id }) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "إزالة", tint = StatusCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Multi-Point Digital Vehicle Inspection (DVI)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.FactCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "قائمة الفحص الفني الشامل (DVI)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = {
                onDviChange(dviList.map { it.copy(condition = DviCondition.GOOD) })
            }) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("الكل سليم")
            }
        }

        dviList.forEach { item ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(DviCondition.GOOD, DviCondition.ATTENTION, DviCondition.URGENT).forEach { cond ->
                            val (selBg, selFg) = when (cond) {
                                DviCondition.GOOD -> StatusEmeraldBg to Color(0xFF065F46)
                                DviCondition.ATTENTION -> StatusAmberBg to Color(0xFF92400E)
                                DviCondition.URGENT -> StatusCrimsonBg to Color(0xFF991B1B)
                                DviCondition.UNCHECKED -> Color.Transparent to MaterialTheme.colorScheme.onSurface
                            }
                            FilterChip(
                                selected = item.condition == cond,
                                onClick = {
                                    val nextCond = if (item.condition == cond) DviCondition.UNCHECKED else cond
                                    onDviChange(dviList.map { if (it.id == item.id) it.copy(condition = nextCond) else it })
                                },
                                label = {
                                    Text(
                                        text = cond.arabicLabel,
                                        fontWeight = if (item.condition == cond) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = selBg,
                                    selectedLabelColor = selFg
                                )
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // OBD / DTC Fault Codes Section
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = StatusCrimson)
            Text(
                text = "أكواد الأعطال الإلكترونية (OBD / DTC) (${dtcCodes.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newDtcCode,
                onValueChange = { newDtcCode = it.uppercase().replace(" ", "").take(12) },
                label = { Text("الكود (مثل P0300)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("dtc_code_input")
            )
            OutlinedTextField(
                value = newDtcDesc,
                onValueChange = { newDtcDesc = it },
                label = { Text("وصف العطل") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val code = newDtcCode.trim().uppercase()
                    if (code.isNotBlank()) {
                        onDtcCodesChange(
                            dtcCodes + DtcCodeItem(
                                id = UUID.randomUUID().toString(),
                                code = code,
                                description = newDtcDesc.trim()
                            )
                        )
                        newDtcCode = ""
                        newDtcDesc = ""
                    }
                }),
                modifier = Modifier
                    .weight(1.45f)
                    .testTag("dtc_desc_input")
            )
            FilledTonalButton(
                onClick = {
                    val code = newDtcCode.trim().uppercase()
                    if (code.isNotBlank()) {
                        onDtcCodesChange(
                            dtcCodes + DtcCodeItem(
                                id = UUID.randomUUID().toString(),
                                code = code,
                                description = newDtcDesc.trim()
                            )
                        )
                        newDtcCode = ""
                        newDtcDesc = ""
                    }
                },
                modifier = Modifier.testTag("add_dtc_code_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة كود العطل")
            }
        }

        if (dtcCodes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dtcCodes.forEach { dtc ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StatusCrimsonBg,
                        border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = StatusCrimson
                            ) {
                                Text(
                                    text = dtc.code,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = dtc.description.ifBlank { "بدون وصف إضافي" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDtcCodesChange(dtcCodes.filterNot { it.id == dtc.id }) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "حذف الكود", tint = StatusCrimson, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Body & Inspection Notes Field
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = "ملاحظات فحص الهيكل والتقرير",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        OutlinedTextField(
            value = inspectionNotes,
            onValueChange = onInspectionNotesChange,
            label = { Text("ملاحظات شاملة حول الهيكل والفحص (تظهر في تقرير PDF)") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dvi_inspection_notes_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val pendingCode = newDtcCode.trim().uppercase()
                    val finalDtc = if (pendingCode.isNotBlank()) {
                        val added = dtcCodes + DtcCodeItem(
                            id = UUID.randomUUID().toString(),
                            code = pendingCode,
                            description = newDtcDesc.trim()
                        )
                        onDtcCodesChange(added)
                        newDtcCode = ""
                        newDtcDesc = ""
                        added
                    } else dtcCodes
                    onSaveDviAndDamage(dviList, markers, finalDtc, inspectionNotes)
                },
                modifier = Modifier.weight(1f).testTag("save_dvi_and_body_btn")
            ) {
                Text("حفظ الفحص والهيكل")
            }
            OutlinedButton(
                onClick = {
                    val pendingCode = newDtcCode.trim().uppercase()
                    val finalDtc = if (pendingCode.isNotBlank()) {
                        val added = dtcCodes + DtcCodeItem(
                            id = UUID.randomUUID().toString(),
                            code = pendingCode,
                            description = newDtcDesc.trim()
                        )
                        onDtcCodesChange(added)
                        newDtcCode = ""
                        newDtcDesc = ""
                        added
                    } else dtcCodes
                    onSaveDviAndDamage(dviList, markers, finalDtc, inspectionNotes)
                    onExportDviPdf()
                },
                modifier = Modifier.weight(1f).testTag("export_dvi_pdf_btn")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = RacingOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("تقرير فحص PDF")
            }
        }
    }

    editingZone?.let { zone ->
        AddZoneDamageDialog(
            zone = zone,
            onDismiss = { editingZone = null },
            onSave = { severity, note ->
                onMarkersChange(
                    markers + VehicleDamageMarker(
                        id = UUID.randomUUID().toString(),
                        zoneId = zone.zoneId,
                        zoneLabel = zone.arabicLabel,
                        severity = severity,
                        note = note
                    )
                )
                editingZone = null
            }
        )
    }
}

@Composable
private fun AddZoneDamageDialog(
    zone: VehicleZone,
    onDismiss: () -> Unit,
    onSave: (DamageSeverity, String) -> Unit
) {
    var severity by rememberSaveable { mutableStateOf(DamageSeverity.SCRATCH) }
    var note by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = "تسجيل حالة: ${zone.arabicLabel}",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر نوع الضرر أو الملاحظة:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DamageSeverity.entries.forEach { sev ->
                        val isSelected = severity == sev
                        val (selBg, selFg) = when (sev) {
                            DamageSeverity.SCRATCH -> StatusAmberBg to Color(0xFF92400E)
                            DamageSeverity.DENT -> RacingOrange to Color.White
                            DamageSeverity.PAINT -> StatusBlueBg to Color(0xFF1E3A8A)
                            DamageSeverity.BROKEN -> StatusCrimsonBg to Color(0xFF991B1B)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { severity = sev },
                            label = {
                                Text(
                                    text = sev.arabicLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = selBg,
                                selectedLabelColor = selFg
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("تفاصيل الملاحظة (اختياري)") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedLabelColor = MaterialTheme.colorScheme.secondary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(severity, note.trim()) }) { Text("إضافة للمخطط") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
