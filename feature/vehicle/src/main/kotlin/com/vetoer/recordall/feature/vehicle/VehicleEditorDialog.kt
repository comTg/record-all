package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.vetoer.recordall.core.model.Vehicle
import com.vetoer.recordall.core.ui.component.RecordDialog
import com.vetoer.recordall.core.ui.component.RecordDialogTextField
import com.vetoer.recordall.core.ui.theme.LocalRecordColors

/** 电池容量的合理范围(乘用车),超出多半是输错了。 */
private val BatteryCapacityRange = 1.0..300.0

/**
 * 添加或编辑车辆。[vehicle] 为 null 时是添加;编辑时可归档/恢复和删除(删除前二次确认)。
 *
 * @param chargeRecordCount 该车的充电记录数,用于删除确认文案。
 */
@Composable
fun VehicleEditorDialog(
    vehicle: Vehicle?,
    chargeRecordCount: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, batteryCapacityKwh: Double?) -> Unit,
    onToggleArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalRecordColors.current
    var name by remember { mutableStateOf(vehicle?.name ?: DEFAULT_VEHICLE_NAME) }
    var capacityText by remember {
        mutableStateOf(vehicle?.batteryCapacityKwh?.let(VehicleFormats::editableKm).orEmpty())
    }
    var confirmingDelete by remember { mutableStateOf(false) }

    val trimmedName = name.trim()
    val capacity = capacityText.trim().toDoubleOrNull()
    val capacityValid = capacityText.isBlank() || (capacity != null && capacity in BatteryCapacityRange)

    RecordDialog(
        title = if (vehicle == null) "添加车辆" else "编辑车辆",
        confirmLabel = "保存",
        confirmEnabled = trimmedName.isNotEmpty() && capacityValid,
        onDismiss = onDismiss,
        onConfirm = { onSave(trimmedName, capacity.takeIf { capacityText.isNotBlank() }) }
    ) {
        RecordDialogTextField(
            value = name,
            onValueChange = { name = it.take(MAX_NAME_LENGTH) },
            label = "名称",
            placeholder = DEFAULT_VEHICLE_NAME,
            singleLine = true
        )
        RecordDialogTextField(
            value = capacityText,
            onValueChange = { text ->
                val normalized = text.replace('，', '.').replace(',', '.')
                if (normalized.all { it.isDigit() || it == '.' } && normalized.count { it == '.' } <= 1 && normalized.length <= 6) {
                    capacityText = normalized
                }
            },
            label = "电池容量（可选）",
            placeholder = "例如：75",
            singleLine = true,
            suffix = "kWh",
            isError = !capacityValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = {
                Text(
                    text = if (capacityValid) {
                        "填车型参数里的标称容量即可，用来把电量% 换算成 kWh；不填时电耗显示为 %/百公里"
                    } else {
                        "请输入 1~300 之间的数值"
                    }
                )
            }
        )

        if (vehicle != null && (onToggleArchive != null || onDelete != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                onToggleArchive?.let { toggle ->
                    TextButton(onClick = toggle) {
                        Text(
                            text = if (vehicle.archivedAt == null) "归档车辆" else "恢复车辆",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                onDelete?.let {
                    TextButton(onClick = { confirmingDelete = true }) {
                        Text(text = "删除车辆", color = colors.AccentCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (confirmingDelete && vehicle != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(text = "删除「${vehicle.name}」？") },
            text = {
                Text(
                    text = if (chargeRecordCount > 0) {
                        "车辆和它的 $chargeRecordCount 条充电记录会一起删除。只是不再使用的话，可以改用「归档车辆」，数据会保留。"
                    } else {
                        "删除后首页不再显示这辆车。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    onDelete()
                }) { Text(text = "删除", color = colors.AccentCoral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(text = "取消") }
            }
        )
    }
}

private const val DEFAULT_VEHICLE_NAME = "我的电车"
private const val MAX_NAME_LENGTH = 20
