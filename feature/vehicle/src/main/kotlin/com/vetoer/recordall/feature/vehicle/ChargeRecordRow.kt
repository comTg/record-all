package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.domain.vehicle.ChargeSegment
import com.vetoer.recordall.core.domain.vehicle.SegmentStatus
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.ui.theme.LocalRecordColors

/** 充电记录列表的一行;区间里程和电耗来自以这条记录结束的区间。 */
data class ChargeRecordUi(
    val id: String,
    val dayOfMonth: String,
    val weekday: String,
    val chargeType: ChargeType,
    val time: String,
    val odometer: String,
    val distance: String?,
    val soc: String,
    val cost: String,
    val consumptionValue: String?,
    val consumptionUnit: String?,
    /** 没有电耗数值时的说明:起点、「—」、漏记、异常等。 */
    val statusLabel: String?,
    val isAnomaly: Boolean
)

internal fun ChargeSegment.toUi(batteryCapacityKwh: Double?): ChargeRecordUi {
    val dateTime = record.localDateTime()
    // 区间太短时误差大,列表不单独显示电耗,但仍计入汇总。
    val consumption = consumptionPercentPer100Km
        ?.takeIf { status == SegmentStatus.NORMAL }
        ?.let { consumptionText(it, batteryCapacityKwh) }
    return ChargeRecordUi(
        id = record.id.value,
        dayOfMonth = dateTime.dayOfMonth.toString(),
        weekday = VehicleFormats.weekday(dateTime.toLocalDate()),
        chargeType = record.chargeType,
        time = VehicleFormats.clock(dateTime),
        odometer = VehicleFormats.kmWithUnit(record.odometerKm),
        distance = distanceKm?.let { VehicleFormats.distanceDelta(it) },
        soc = "${record.socBefore}→${record.socAfter}%",
        cost = VehicleFormats.yuan(record.costCents),
        consumptionValue = consumption?.value,
        consumptionUnit = consumption?.unit,
        statusLabel = when (status) {
            SegmentStatus.START -> "起点"
            SegmentStatus.NORMAL -> null
            SegmentStatus.SHORT -> "—"
            SegmentStatus.MISSED -> "漏记 · 不计电耗"
            SegmentStatus.NO_DISTANCE -> "里程未增加"
            SegmentStatus.ANOMALY -> "⚠ 异常 · 未计入"
        },
        isAnomaly = status == SegmentStatus.ANOMALY
    )
}

@Composable
internal fun ChargeRecordRow(
    record: ChargeRecordUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRecordColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = colors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.widthIn(min = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = record.dayOfMonth,
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = record.weekday,
                    color = colors.InkTertiary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChargeTypeTag(chargeType = record.chargeType)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = record.time,
                        color = colors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(record.odometer, record.distance).joinToString(" · "),
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${record.soc} · ${record.cost}",
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (record.consumptionValue != null) {
                    Row {
                        Text(
                            text = record.consumptionValue,
                            color = colors.InkPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = record.consumptionUnit.orEmpty(),
                            color = colors.InkSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                } else {
                    Text(
                        text = record.statusLabel.orEmpty(),
                        color = if (record.isAnomaly) colors.AccentCoral else colors.InkSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (record.isAnomaly) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
