package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.RepairOrderEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TechnicianEntity
import com.example.model.RepairStage
import com.example.model.WorkshopBays
import com.example.ui.theme.MonoFontFamily

@Composable
fun StageTransitionDialog(
    order: RepairOrderEntity,
    targetStage: RepairStage,
    technicians: List<TechnicianEntity>,
    staffMembers: List<StaffMemberEntity>,
    onDismiss: () -> Unit,
    onConfirm: (stage: RepairStage, technicianName: String, bayNumber: String) -> Unit
) {
    var technicianName by rememberSaveable(order.id, targetStage) {
        mutableStateOf(order.technicianName)
    }
    var bayNumber by rememberSaveable(order.id, targetStage) {
        mutableStateOf(order.bayNumber.ifBlank { WorkshopBays.standardBays.first() })
    }

    val assigneeOptions = remember(technicians, staffMembers) {
        val seen = linkedSetOf<String>()
        buildList<Pair<String, String>> {
            technicians.filter { it.isActive }.forEach { tech ->
                val clean = tech.name.trim()
                if (clean.isNotBlank() && seen.add(clean.lowercase())) {
                    add(clean to tech.photoPath)
                }
            }
            staffMembers.filter { !it.isSuspended }.forEach { staff ->
                val clean = staff.fullName.trim()
                if (clean.isNotBlank() && seen.add(clean.lowercase())) {
                    add(clean to staff.photoPath)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "نقل المرحلة إلى: ${targetStage.arabicLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${order.orderCode} • ${order.vehicleMakeModel}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "مراجعة وتعيين الفني المسؤول عن هذه المرحلة:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (assigneeOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assigneeOptions.forEach { (name, photo) ->
                            FilterChip(
                                selected = technicianName.equals(name, ignoreCase = true),
                                onClick = { technicianName = name },
                                leadingIcon = {
                                    ProfileAvatar(
                                        photoPath = photo,
                                        displayName = name,
                                        size = 20.dp
                                    )
                                },
                                label = { Text(name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = technicianName,
                    onValueChange = { technicianName = it },
                    label = { Text("اسم الفني المسؤول") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage_transition_tech_input")
                )

                Text(
                    text = "موقع العمل (الرافعة / المسار):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorkshopBays.standardBays.forEach { bay ->
                        FilterChip(
                            selected = bayNumber == bay,
                            onClick = { bayNumber = bay },
                            label = { Text(bay) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(targetStage, technicianName.trim(), bayNumber)
                },
                modifier = Modifier.testTag("stage_transition_confirm_btn")
            ) {
                Text("تأكيد النقل")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
