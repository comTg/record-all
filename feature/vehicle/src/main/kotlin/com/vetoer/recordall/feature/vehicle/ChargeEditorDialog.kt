package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.domain.vehicle.ChargeField
import com.vetoer.recordall.core.domain.vehicle.ChargeRecordInput
import com.vetoer.recordall.core.domain.vehicle.ChargeRecordValidator
import com.vetoer.recordall.core.domain.vehicle.ChargeSegmentCalculator
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationIssue
import com.vetoer.recordall.core.domain.vehicle.ChargeValidationResult
import com.vetoer.recordall.core.domain.vehicle.IssueSeverity
import com.vetoer.recordall.core.domain.vehicle.SegmentAnomaly
import com.vetoer.recordall.core.domain.vehicle.SegmentMeasure
import com.vetoer.recordall.core.domain.vehicle.SegmentStatus
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.Vehicle
import com.vetoer.recordall.core.ui.component.RecordDialog
import com.vetoer.recordall.core.ui.component.RecordDialogIconTile
import com.vetoer.recordall.core.ui.component.RecordDialogSelectButton
import com.vetoer.recordall.core.ui.component.RecordDialogSwitchRow
import com.vetoer.recordall.core.ui.component.RecordDialogTextField
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private enum class PickerStep { DATE, TIME }

/**
 * 记一次充电 / 编辑充电。只管表单和校验,保存由宿主的 ViewModel 完成:
 * [onSave] 收到草稿和保存后用于 snackbar 的反馈文案。
 *
 * @param records 这辆车现有的充电记录,用于默认值、前后里程校验和本区间预览。
 * @param onDelete 编辑时可删除;为 null 时不显示删除入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeEditorDialog(
    vehicle: Vehicle,
    records: List<ChargeRecord>,
    editing: ChargeRecord?,
    onDismiss: () -> Unit,
    onSave: (draft: ChargeRecordDraft, feedback: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalRecordColors.current
    val zone = remember(editing) { editing?.zone() ?: ZoneId.systemDefault() }
    val today = remember(zone) { LocalDate.now(zone) }
    val latest = remember(records, editing) {
        records.filter { it.id != editing?.id }.maxWithOrNull(ChargeSegmentCalculator.chargeOrder)
    }

    var chargeType by remember { mutableStateOf(editing?.chargeType ?: latest?.chargeType ?: ChargeType.HOME) }
    var dateTime by remember {
        mutableStateOf(
            editing?.localDateTime() ?: LocalDateTime.now(zone).withSecond(0).withNano(0)
        )
    }
    var odometerText by remember { mutableStateOf(editing?.odometerKm?.let(VehicleFormats::editableKm).orEmpty()) }
    var socBeforeText by remember { mutableStateOf(editing?.socBefore?.toString().orEmpty()) }
    var socAfterText by remember {
        mutableStateOf((editing?.socAfter ?: latest?.socAfter)?.toString().orEmpty())
    }
    var socAfterTouched by remember { mutableStateOf(editing != null) }
    var costText by remember {
        mutableStateOf(editing?.costCents?.let(VehicleFormats::editableYuan) ?: defaultCostText(chargeType))
    }
    var costEdited by remember { mutableStateOf(editing != null) }
    var missedPrevious by remember { mutableStateOf(editing?.missedPrevious ?: false) }
    var location by remember { mutableStateOf(editing?.location.orEmpty()) }
    var note by remember { mutableStateOf(editing?.note.orEmpty()) }
    var showMore by remember { mutableStateOf(!editing?.location.isNullOrBlank() || !editing?.note.isNullOrBlank()) }
    var pickerStep by remember { mutableStateOf<PickerStep?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }

    val input = ChargeRecordInput(
        occurredAt = dateTime.atZone(zone).toInstant(),
        odometerKm = odometerText.toDoubleOrNull(),
        socBefore = socBeforeText.toIntOrNull(),
        socAfter = socAfterText.toIntOrNull(),
        costCents = VehicleFormats.parseCents(costText),
        missedPrevious = missedPrevious
    )
    val validation = remember(input, records, editing) {
        ChargeRecordValidator.validate(input = input, existingRecords = records, editingRecordId = editing?.id)
    }
    val draft = input.toDraftOrNull(
        timeZoneId = zone.id,
        chargeType = chargeType,
        location = location,
        note = note
    )
    val capacity = vehicle.batteryCapacityKwh

    RecordDialog(
        title = if (editing == null) "记一次充电" else "编辑充电",
        subtitle = previousSummary(validation),
        confirmLabel = if (editing == null) "保存充电" else "保存修改",
        confirmEnabled = validation.canSave && draft != null,
        onDismiss = onDismiss,
        onConfirm = {
            if (draft != null) {
                onSave(draft, savedFeedback(editing, draft, validation, capacity))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ChargeTypeSelector(
                selected = chargeType,
                onSelect = { type ->
                    chargeType = type
                    // 家充默认 0,公共充电默认留空;用户改过金额后就不再跟着切换。
                    if (!costEdited) costText = defaultCostText(type)
                }
            )

            RecordDialogSelectButton(
                value = VehicleFormats.chargeTime(dateTime, today),
                label = "充电时间",
                onClick = { pickerStep = PickerStep.DATE },
                leadingContent = { RecordDialogIconTile(text = "时") }
            )

            RecordDialogTextField(
                value = odometerText,
                onValueChange = { text -> sanitizeDecimal(text, maxDecimals = 1, maxIntegerDigits = 7)?.let { odometerText = it } },
                label = "表显里程",
                placeholder = "仪表盘上的总里程",
                singleLine = true,
                suffix = "km",
                isError = validation.hasError(ChargeField.ODOMETER) && odometerText.isNotBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = odometerHint(validation, odometerText)?.let { hint ->
                    { HintText(hint) }
                }
            )

            Row(verticalAlignment = Alignment.Top) {
                RecordDialogTextField(
                    value = socBeforeText,
                    onValueChange = { text -> socBeforeText = text.filter(Char::isDigit).take(3) },
                    label = "充电前电量",
                    singleLine = true,
                    suffix = "%",
                    isError = validation.hasError(ChargeField.SOC_BEFORE) && socBeforeText.isNotBlank(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = socBeforeHint(validation, socBeforeText)?.let { hint ->
                        { HintText(hint) }
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "→",
                    color = colors.InkTertiary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 22.dp)
                )
                RecordDialogTextField(
                    value = socAfterText,
                    onValueChange = { text ->
                        socAfterTouched = true
                        socAfterText = text.filter(Char::isDigit).take(3)
                    },
                    label = "充电后电量",
                    singleLine = true,
                    suffix = "%",
                    isError = validation.hasError(ChargeField.SOC_AFTER) && socAfterText.isNotBlank(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = socAfterHint(validation, socAfterText, socAfterTouched)?.let { hint ->
                        { HintText(hint) }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            RecordDialogTextField(
                value = costText,
                onValueChange = { text ->
                    sanitizeDecimal(text, maxDecimals = 2, maxIntegerDigits = 6)?.let {
                        costEdited = true
                        costText = it
                    }
                },
                label = "本次总金额",
                singleLine = true,
                suffix = "元",
                isError = validation.hasError(ChargeField.COST) && costText.isNotBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = { HintText(costHint(validation, chargeType)) }
            )

            RecordDialogSwitchRow(
                label = "上次充电漏记了",
                description = "打开后本区间里程照算，但不计电耗",
                checked = missedPrevious,
                onCheckedChange = { missedPrevious = it }
            )

            if (showMore) {
                RecordDialogTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = "地点（可选）",
                    placeholder = "例如：小区车位、某某超充站",
                    singleLine = true
                )
                RecordDialogTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "备注（可选）",
                    minLines = 2
                )
            } else {
                TextButton(onClick = { showMore = true }) {
                    Text(text = "＋ 地点、备注", color = colors.AccentPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            if (editing != null && onDelete != null) {
                TextButton(onClick = { confirmingDelete = true }) {
                    Text(text = "删除这条记录", color = colors.AccentCoral, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        PreviewBar(line = previewLine(validation, capacity, input))
    }

    when (pickerStep) {
        PickerStep.DATE -> {
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = dateTime.toLocalDate().toEpochDay() * MILLIS_PER_DAY
            )
            DatePickerDialog(
                onDismissRequest = { pickerStep = null },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            // Material3 DatePicker 内部按 UTC 计算日期,读写两端保持一致。
                            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            dateTime = date.atTime(dateTime.toLocalTime())
                        }
                        pickerStep = PickerStep.TIME
                    }) { Text(text = "下一步") }
                },
                dismissButton = {
                    TextButton(onClick = { pickerStep = null }) { Text(text = "取消") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        PickerStep.TIME -> {
            val timePickerState = rememberTimePickerState(
                initialHour = dateTime.hour,
                initialMinute = dateTime.minute,
                is24Hour = true
            )
            TimePickerDialog(
                onDismissRequest = { pickerStep = null },
                confirmButton = {
                    TextButton(onClick = {
                        dateTime = dateTime.withHour(timePickerState.hour).withMinute(timePickerState.minute)
                        pickerStep = null
                    }) { Text(text = "确定") }
                },
                title = { Text(text = "充电时间") },
                dismissButton = {
                    TextButton(onClick = { pickerStep = null }) { Text(text = "取消") }
                }
            ) {
                TimePicker(state = timePickerState)
            }
        }

        null -> Unit
    }

    if (confirmingDelete && editing != null && onDelete != null) {
        val isMiddle = records.any { ChargeSegmentCalculator.chargeOrder.compare(it, editing) < 0 } &&
            records.any { ChargeSegmentCalculator.chargeOrder.compare(it, editing) > 0 }
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(text = "删除这次充电？") },
            text = {
                Text(
                    text = if (isMiddle) {
                        "删掉中间某条后，前后两段会合并成一段。如果这次充电确实发生过，建议改为给下一条打开「上次充电漏记了」。"
                    } else {
                        "删除 ${VehicleFormats.monthDay(editing.localDateTime().toLocalDate())} 的充电后，统计会同步更新。"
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

@Composable
private fun ChargeTypeSelector(
    selected: ChargeType,
    onSelect: (ChargeType) -> Unit
) {
    val colors = LocalRecordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChargeType.entries.forEach { type ->
            val isSelected = type == selected
            val accent = type.color()
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (isSelected) accent.copy(alpha = 0.16f) else colors.SurfaceSubtle)
                    .border(1.dp, if (isSelected) accent else colors.LineSubtle, shape)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(type) })
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = type.icon,
                    contentDescription = null,
                    tint = if (isSelected) accent else colors.InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = type.label,
                    color = if (isSelected) colors.InkPrimary else colors.InkSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

private enum class HintTone { NEUTRAL, WARNING, ERROR }

private data class Hint(val text: String, val tone: HintTone = HintTone.NEUTRAL)

@Composable
private fun HintText(hint: Hint) {
    Text(
        text = hint.text,
        color = hint.tone.color(),
        fontWeight = if (hint.tone == HintTone.NEUTRAL) FontWeight.Normal else FontWeight.SemiBold
    )
}

@Composable
private fun HintTone.color(): Color {
    val colors = LocalRecordColors.current
    return when (this) {
        HintTone.NEUTRAL -> colors.InkSecondary
        HintTone.WARNING -> colors.AccentAmber
        HintTone.ERROR -> colors.AccentCoral
    }
}

@Composable
private fun PreviewBar(line: Hint) {
    val colors = LocalRecordColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        color = colors.SurfaceSubtle,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "本区间",
                color = colors.InkSecondary,
                style = MaterialTheme.typography.labelMedium
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = line.text,
                color = if (line.tone == HintTone.NEUTRAL) colors.InkPrimary else line.tone.color(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun ChargeValidationResult.hasError(field: ChargeField): Boolean =
    issuesFor(field).any { it.severity == IssueSeverity.ERROR }

private fun previousSummary(validation: ChargeValidationResult): String {
    val previous = validation.previous ?: return "这次充电会作为里程起点，从下一次开始算电耗"
    return "上次 ${VehicleFormats.monthDay(previous.localDateTime().toLocalDate())} · " +
        "${VehicleFormats.kmWithUnit(previous.odometerKm)} · 充后 ${previous.socAfter}%"
}

private fun odometerHint(validation: ChargeValidationResult, text: String): Hint? {
    if (text.isBlank()) return null
    validation.issuesFor(ChargeField.ODOMETER).firstOrNull()?.let { issue ->
        return when (issue) {
            is ChargeValidationIssue.OdometerOutOfOrder -> Hint(odometerRangeMessage(issue, validation), HintTone.ERROR)
            is ChargeValidationIssue.DistanceUnusuallyLarge -> Hint(
                "距上次 ${VehicleFormats.distanceDelta(issue.distanceKm)}，确认没多输一位？",
                HintTone.WARNING
            )
            else -> null
        }
    }
    val previous = validation.previous ?: return Hint("第一条记录，作为里程起点")
    val odometer = text.toDoubleOrNull() ?: return null
    return Hint("距上次 ${VehicleFormats.distanceDelta(odometer - previous.odometerKm)}")
}

private fun odometerRangeMessage(
    issue: ChargeValidationIssue.OdometerOutOfOrder,
    validation: ChargeValidationResult
): String {
    val maxKm = issue.maxKm
    return when {
        validation.previous == null && maxKm != null -> "应不大于 ${VehicleFormats.kmWithUnit(maxKm)}"
        maxKm != null -> "应在 ${VehicleFormats.km(issue.minKm)} ~ ${VehicleFormats.kmWithUnit(maxKm)} 之间"
        else -> "应不小于 ${VehicleFormats.kmWithUnit(issue.minKm)}"
    }
}

private fun socBeforeHint(validation: ChargeValidationResult, text: String): Hint? {
    if (text.isBlank()) return null
    validation.issuesFor(ChargeField.SOC_BEFORE).firstOrNull()?.let { issue ->
        return when (issue) {
            is ChargeValidationIssue.SocOutOfRange -> Hint("应在 0~100 之间", HintTone.ERROR)
            is ChargeValidationIssue.SocAboveLastCharge -> Hint(
                "高于上次充后 ${issue.previousSocAfter}%\n可能漏记了一次",
                HintTone.WARNING
            )
            else -> null
        }
    }
    val socUsed = validation.preview?.socUsedPercent ?: return null
    return if (socUsed > 0) Hint("这段路用了 $socUsed%") else null
}

private fun socAfterHint(
    validation: ChargeValidationResult,
    text: String,
    touched: Boolean
): Hint? {
    if (text.isBlank()) return null
    validation.issuesFor(ChargeField.SOC_AFTER).firstOrNull()?.let { issue ->
        return when (issue) {
            is ChargeValidationIssue.SocOutOfRange -> Hint("应在 0~100 之间", HintTone.ERROR)
            ChargeValidationIssue.SocAfterNotAboveBefore -> Hint("充后电量应高于充前", HintTone.ERROR)
            else -> null
        }
    }
    return if (!touched) Hint("默认同上次") else null
}

private fun costHint(validation: ChargeValidationResult, chargeType: ChargeType): Hint {
    return when {
        validation.issuesFor(ChargeField.COST).any { it is ChargeValidationIssue.CostNegative } ->
            Hint("金额不能为负数", HintTone.ERROR)
        chargeType == ChargeType.HOME -> Hint("家充默认记 0，可修改")
        else -> Hint("公共充电请填写实付金额（含服务费）")
    }
}

private fun previewLine(
    validation: ChargeValidationResult,
    batteryCapacityKwh: Double?,
    input: ChargeRecordInput
): Hint {
    if (validation.previous == null) return Hint("第一条记录，作为里程起点")
    if (validation.hasError(ChargeField.ODOMETER) && input.odometerKm != null) {
        return Hint("先修正表显里程", HintTone.ERROR)
    }
    val preview = validation.preview
        ?: return Hint(if (input.odometerKm == null) "填写表显里程后预览" else "填写充电前电量后预览")
    return when (preview.status) {
        SegmentStatus.NORMAL -> Hint(
            "${VehicleFormats.km(preview.distanceKm)} km · 用电 ${preview.socUsedPercent}% · " +
                consumptionText(preview.consumptionPercentPer100Km!!, batteryCapacityKwh)
        )
        SegmentStatus.SHORT -> Hint(
            "${VehicleFormats.km(preview.distanceKm)} km · 用电 ${preview.socUsedPercent}% · 太短，不单独算电耗"
        )
        SegmentStatus.MISSED -> Hint("${VehicleFormats.km(preview.countedDistanceKm)} km · 漏记，只算里程")
        SegmentStatus.NO_DISTANCE -> Hint("里程没有增加，不计电耗", HintTone.WARNING)
        SegmentStatus.ANOMALY -> Hint(anomalyMessage(preview), HintTone.ERROR)
        SegmentStatus.START -> Hint("第一条记录，作为里程起点")
    }
}

private fun anomalyMessage(preview: SegmentMeasure): String {
    return when (preview.anomaly) {
        SegmentAnomaly.SOC_NOT_DECREASED -> "⚠ 电量不降反升，检查电量或打开漏记"
        SegmentAnomaly.RANGE_OUT_OF_BOUNDS -> {
            val range = preview.rangeKm?.let { "折算满电 ${VehicleFormats.wholeNumber(it)} km，" }.orEmpty()
            "⚠ ${range}检查里程和电量"
        }
        null -> "⚠ 数据异常，不计入电耗"
    }
}

private fun savedFeedback(
    editing: ChargeRecord?,
    draft: ChargeRecordDraft,
    validation: ChargeValidationResult,
    batteryCapacityKwh: Double?
): String {
    if (editing != null) {
        val date = draft.occurredAt.atZone(ZoneId.of(draft.timeZoneId)).toLocalDate()
        return "已更新 ${VehicleFormats.monthDay(date)} 的充电"
    }
    val preview = validation.preview
    if (validation.previous == null || preview == null) {
        return "已记录 · 里程起点 ${VehicleFormats.kmWithUnit(draft.odometerKm)}"
    }
    val distance = VehicleFormats.distanceDelta(preview.distanceKm)
    return when (preview.status) {
        SegmentStatus.NORMAL -> "已记录 · $distance · " +
            consumptionText(preview.consumptionPercentPer100Km!!, batteryCapacityKwh)
        SegmentStatus.SHORT -> "已记录 · $distance"
        SegmentStatus.MISSED -> "已记录 · $distance · 漏记不计电耗"
        SegmentStatus.NO_DISTANCE -> "已记录 · 里程未增加"
        SegmentStatus.ANOMALY -> "已记录 · 本区间数据异常，未计入电耗"
        SegmentStatus.START -> "已记录 · 里程起点 ${VehicleFormats.kmWithUnit(draft.odometerKm)}"
    }
}

private fun defaultCostText(chargeType: ChargeType): String = if (chargeType == ChargeType.HOME) "0" else ""

/** 只接受数字和一个小数点,并限制整数位和小数位;不合法时返回 null(忽略这次输入)。 */
private fun sanitizeDecimal(text: String, maxDecimals: Int, maxIntegerDigits: Int): String? {
    val normalized = text.replace('，', '.').replace(',', '.').replace('。', '.')
    if (normalized.any { !it.isDigit() && it != '.' }) return null
    val parts = normalized.split('.')
    if (parts.size > 2) return null
    if (parts[0].length > maxIntegerDigits) return null
    if (parts.size == 2 && parts[1].length > maxDecimals) return null
    return normalized
}

private fun ChargeRecordInput.toDraftOrNull(
    timeZoneId: String,
    chargeType: ChargeType,
    location: String,
    note: String
): ChargeRecordDraft? {
    return ChargeRecordDraft(
        occurredAt = occurredAt,
        timeZoneId = timeZoneId,
        odometerKm = odometerKm ?: return null,
        socBefore = socBefore ?: return null,
        socAfter = socAfter ?: return null,
        costCents = costCents ?: return null,
        chargeType = chargeType,
        missedPrevious = missedPrevious,
        location = location.trim().ifBlank { null },
        note = note.trim().ifBlank { null }
    )
}

private const val MILLIS_PER_DAY = 86_400_000L
