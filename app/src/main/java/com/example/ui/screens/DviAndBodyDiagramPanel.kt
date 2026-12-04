package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CarCrash
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.model.DamageSeverity
import com.example.model.DefaultDviChecklist
import com.example.model.DviCheckItem
import com.example.model.DviCondition
import com.example.model.VehicleDamageMarker
import com.example.model.VehicleZone
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DviAndBodyDiagramPanel(
    initialDvi: List<DviCheckItem>,
    initialMarkers: List<VehicleDamageMarker>,
    onSaveDviAndDamage: (List<DviCheckItem>, List<VehicleDamageMarker>) -> Unit,
    onExportDviPdf: () -> Unit
) {
    var dviList by remember(initialDvi) {
        mutableStateOf(
            if (initialDvi.isNotEmpty()) initialDvi else DefaultDviChecklist.standardPoints()
        )
    }
    var markers by remember(initialMarkers) { mutableStateOf(initialMarkers) }
    var editingZone by rememberSaveable { mutableStateOf<VehicleZone?>(null) }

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
            text = "اختر أي منطقة لتسجيل خدش أو صدمة أو ملاحظة دهان قبل البدء بالعمل:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Visual Car Silhouette Diagram reflecting marked damage zones
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val carW = size.width * 0.46f
                    val carH = size.height * 0.88f
                    val left = (size.width - carW) / 2f
                    val top = (size.height - carH) / 2f

                    // Car body outline
                    drawRoundRect(
                        color = Color(0xFF94A3B8).copy(alpha = 0.25f),
                        topLeft = Offset(left, top),
                        size = Size(carW, carH),
                        cornerRadius = CornerRadius(24f, 24f)
                    )
                    drawRoundRect(
                        color = NavyDeep,
                        topLeft = Offset(left, top),
                        size = Size(carW, carH),
                        cornerRadius = CornerRadius(24f, 24f),
                        style = Stroke(width = 3.5f)
                    )
                    // Windshield & Rear glass lines
                    drawRoundRect(
                        color = Color(0xFF334155).copy(alpha = 0.3f),
                        topLeft = Offset(left + carW * 0.14f, top + carH * 0.24f),
                        size = Size(carW * 0.72f, carH * 0.14f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = Color(0xFF334155).copy(alpha = 0.3f),
                        topLeft = Offset(left + carW * 0.14f, top + carH * 0.62f),
                        size = Size(carW * 0.72f, carH * 0.14f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )

                    // Highlight any marked damage zones on diagram
                    markers.forEach { marker ->
                        val color = when (marker.severity) {
                            DamageSeverity.SCRATCH -> StatusAmber
                            DamageSeverity.DENT -> RacingOrange
                            DamageSeverity.PAINT -> Color(0xFF2563EB)
                            DamageSeverity.BROKEN -> StatusCrimson
                        }
                        val pos = when (marker.zoneId) {
                            VehicleZone.FRONT_BUMPER.zoneId -> Offset(left + carW / 2f, top + 8f)
                            VehicleZone.HOOD.zoneId -> Offset(left + carW / 2f, top + carH * 0.14f)
                            VehicleZone.WINDSHIELD.zoneId -> Offset(left + carW / 2f, top + carH * 0.30f)
                            VehicleZone.ROOF.zoneId -> Offset(left + carW / 2f, top + carH * 0.50f)
                            VehicleZone.LEFT_SIDE.zoneId -> Offset(left + 6f, top + carH * 0.50f)
                            VehicleZone.RIGHT_SIDE.zoneId -> Offset(left + carW - 6f, top + carH * 0.50f)
                            VehicleZone.REAR_TRUNK.zoneId -> Offset(left + carW / 2f, top + carH * 0.84f)
                            VehicleZone.REAR_BUMPER.zoneId -> Offset(left + carW / 2f, top + carH - 8f)
                            else -> Offset(left + carW / 2f, top + carH / 2f)
                        }
                        drawCircle(color = color.copy(alpha = 0.35f), radius = 16f, center = pos)
                        drawCircle(color = color, radius = 8f, center = pos)
                    }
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
                    label = { Text(zone.arabicLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RacingOrange.copy(alpha = 0.16f),
                        selectedLabelColor = RacingOrange
                    )
                )
            }
        }

        if (markers.isNotEmpty()) {
            markers.forEach { marker ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusAmberBg,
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
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { markers = markers.filterNot { it.id == marker.id } },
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
                dviList = dviList.map { it.copy(condition = DviCondition.GOOD) }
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
                                DviCondition.GOOD -> StatusEmeraldBg to StatusEmerald
                                DviCondition.ATTENTION -> StatusAmberBg to StatusAmber
                                DviCondition.URGENT -> StatusCrimsonBg to StatusCrimson
                                DviCondition.UNCHECKED -> Color.Transparent to MaterialTheme.colorScheme.onSurface
                            }
                            FilterChip(
                                selected = item.condition == cond,
                                onClick = {
                                    val nextCond = if (item.condition == cond) DviCondition.UNCHECKED else cond
                                    dviList = dviList.map { if (it.id == item.id) it.copy(condition = nextCond) else it }
                                },
                                label = { Text(cond.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = selBg,
                                    selectedLabelColor = selFg
                                )
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onSaveDviAndDamage(dviList, markers) },
                modifier = Modifier.weight(1f)
            ) {
                Text("حفظ الفحص والهيكل")
            }
            OutlinedButton(
                onClick = {
                    onSaveDviAndDamage(dviList, markers)
                    onExportDviPdf()
                },
                modifier = Modifier.weight(1f)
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
                markers = markers + VehicleDamageMarker(
                    id = UUID.randomUUID().toString(),
                    zoneId = zone.zoneId,
                    zoneLabel = zone.arabicLabel,
                    severity = severity,
                    note = note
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
        title = { Text("تسجيل حالة: ${zone.arabicLabel}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DamageSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.arabicLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("تفاصيل الملاحظة (اختياري)") },
                    maxLines = 2,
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
