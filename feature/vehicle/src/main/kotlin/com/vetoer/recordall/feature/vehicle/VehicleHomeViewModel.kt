package com.vetoer.recordall.feature.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.data.time.currentDateFlow
import com.vetoer.recordall.core.domain.vehicle.BatteryUnits
import com.vetoer.recordall.core.domain.vehicle.ChargeSegment
import com.vetoer.recordall.core.domain.vehicle.ChargeSegmentCalculator
import com.vetoer.recordall.core.domain.vehicle.PeriodComparison
import com.vetoer.recordall.core.domain.vehicle.StatsPeriod
import com.vetoer.recordall.core.domain.vehicle.VehiclePeriodStats
import com.vetoer.recordall.core.domain.vehicle.VehicleStatsCalculator
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToLong

class VehicleHomeViewModel(
    private val vehicleRepository: VehicleRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val period = MutableStateFlow(StatsPeriod.MONTH)
    private val trendMetric = MutableStateFlow(TrendMetric.CONSUMPTION)

    val uiState: StateFlow<VehicleHomeUiState> = combine(
        vehicleRepository.observeCurrentVehicleWithRecords(),
        currentDateFlow(zoneId),
        period,
        trendMetric
    ) { current, today, selectedPeriod, metric ->
        if (current == null) {
            VehicleHomeUiState(isLoading = false, period = selectedPeriod, trendMetric = metric)
        } else {
            buildVehicleHomeUiState(
                vehicle = current.vehicle,
                records = current.records,
                today = today,
                zoneId = zoneId,
                period = selectedPeriod,
                trendMetric = metric
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VehicleHomeUiState()
    )

    fun setPeriod(value: StatsPeriod) {
        period.value = value
    }

    fun setTrendMetric(value: TrendMetric) {
        trendMetric.value = value
    }

    fun saveCharge(vehicleId: EntityId, editingId: EntityId?, draft: ChargeRecordDraft) {
        viewModelScope.launch {
            if (editingId == null) {
                vehicleRepository.addChargeRecord(vehicleId, draft)
            } else {
                vehicleRepository.updateChargeRecord(editingId, draft)
            }
        }
    }

    fun deleteCharge(recordId: EntityId) {
        viewModelScope.launch { vehicleRepository.deleteChargeRecord(recordId) }
    }

    fun updateVehicle(vehicleId: EntityId, name: String, batteryCapacityKwh: Double?) {
        viewModelScope.launch { vehicleRepository.updateVehicle(vehicleId, name, batteryCapacityKwh) }
    }

    fun setVehicleArchived(vehicleId: EntityId, archived: Boolean) {
        viewModelScope.launch { vehicleRepository.setVehicleArchived(vehicleId, archived) }
    }

    fun deleteVehicle(vehicleId: EntityId) {
        viewModelScope.launch { vehicleRepository.deleteVehicle(vehicleId) }
    }

    companion object {
        fun factory(vehicleRepository: VehicleRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return VehicleHomeViewModel(vehicleRepository) as T
                }
            }
        }
    }
}

enum class TrendMetric(val label: String) {
    DISTANCE("里程"),
    CONSUMPTION("电耗"),
    COST("费用")
}

/** 指标说明的语气:电耗、每公里成本升高是变差,降低是变好;都同时用箭头文字表达。 */
enum class CaptionTone {
    NEUTRAL,
    WORSE,
    BETTER
}

data class MetricUi(
    val value: String,
    val label: String,
    val unit: String? = null,
    val caption: String? = null,
    val captionTone: CaptionTone = CaptionTone.NEUTRAL
)

data class TrendBarUi(
    val label: String,
    val value: Float,
    val valueLabel: String?,
    val highlighted: Boolean
)

data class TrendUi(
    val bars: List<TrendBarUi>,
    val average: Float?,
    /** 图下的文字摘要,同时作为图表的无障碍描述。 */
    val summary: String,
    val hasData: Boolean
)

data class CompositionRowUi(
    val chargeType: ChargeType,
    /** 按充入电量计算的占比,0~1。 */
    val share: Float,
    val detail: String,
    val cost: String
)

data class CompositionUi(
    val title: String,
    val rows: List<CompositionRowUi>,
    val conclusion: String
)

data class VehicleHomeUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    /** 充电录入弹层校验和预览用。 */
    val records: List<ChargeRecord> = emptyList(),
    val period: StatsPeriod = StatsPeriod.MONTH,
    val trendMetric: TrendMetric = TrendMetric.CONSUMPTION,
    val subtitle: String = "",
    val distance: MetricUi? = null,
    val consumption: MetricUi? = null,
    val cost: MetricUi? = null,
    val costPerKm: MetricUi? = null,
    /** 电耗显示「—」时的原因。 */
    val consumptionHint: String? = null,
    val rangeHint: String? = null,
    val capacityMissing: Boolean = false,
    val trend: TrendUi? = null,
    val composition: CompositionUi? = null,
    val recentCharges: List<ChargeRecordUi> = emptyList()
)

internal val StatsPeriod.title: String
    get() = when (this) {
        StatsPeriod.MONTH -> "本月"
        StatsPeriod.YEAR -> "今年"
        StatsPeriod.ALL -> "全部"
    }

private val StatsPeriod.noun: String
    get() = when (this) {
        StatsPeriod.MONTH -> "本月"
        StatsPeriod.YEAR -> "今年"
        StatsPeriod.ALL -> "目前"
    }

private val StatsPeriod.previousLabel: String?
    get() = when (this) {
        StatsPeriod.MONTH -> "上月"
        StatsPeriod.YEAR -> "去年"
        StatsPeriod.ALL -> null
    }

private const val RECENT_CHARGE_COUNT = 5

internal fun buildVehicleHomeUiState(
    vehicle: Vehicle,
    records: List<ChargeRecord>,
    today: LocalDate,
    zoneId: ZoneId,
    period: StatsPeriod,
    trendMetric: TrendMetric
): VehicleHomeUiState {
    val capacity = vehicle.batteryCapacityKwh
    val segments = ChargeSegmentCalculator.calculate(records)
    val base = VehicleHomeUiState(
        isLoading = false,
        vehicle = vehicle,
        records = records,
        period = period,
        trendMetric = trendMetric,
        capacityMissing = capacity == null
    )
    if (segments.isEmpty()) {
        return base
    }

    val latest = segments.last().record
    val daysSinceLatest = ChronoUnit.DAYS.between(latest.occurredAt.atZone(zoneId).toLocalDate(), today)
        .coerceAtLeast(0)
    val stats = VehicleStatsCalculator.periodStats(segments, period, today)
    val comparison = VehicleStatsCalculator.compare(
        current = stats,
        previous = VehicleStatsCalculator.previousPeriodStats(segments, period, today)
    )
    val elapsedDays = VehicleStatsCalculator.elapsedDays(period, today, segments.first().localDate)
    val consumption = stats.consumptionPercentPer100Km?.let { consumptionText(it, capacity) }

    return base.copy(
        subtitle = "表显 ${VehicleFormats.kmWithUnit(latest.odometerKm)} · 上次充电 ${VehicleFormats.daysAgo(daysSinceLatest)}",
        distance = MetricUi(
            value = VehicleFormats.wholeNumber(stats.distanceKm),
            unit = "km",
            label = "行驶里程",
            caption = elapsedDays
                ?.takeIf { stats.distanceKm > 0 }
                ?.let { "日均 ${VehicleFormats.wholeNumber(stats.distanceKm / it)} km" }
        ),
        consumption = consumptionMetric(consumption, comparison, period),
        cost = MetricUi(
            value = VehicleFormats.yuan(stats.costCents),
            label = "充电费用",
            caption = if (stats.chargeCount == 0) {
                "${period.noun}还没有充电"
            } else {
                "${stats.chargeCount} 次 · ${chargedText(stats.chargedPercent, capacity)}"
            }
        ),
        costPerKm = costPerKmMetric(stats, comparison, period),
        consumptionHint = consumptionHint(segments.size, stats, period),
        rangeHint = stats.rangeKm?.let { range ->
            "实测满电续航 ≈ ${VehicleFormats.wholeNumber(range)} km · 每 1% 电量约 ${VehicleFormats.oneDecimal(range / 100)} km"
        },
        trend = buildTrend(segments, today, trendMetric, capacity),
        composition = buildComposition(stats, period, capacity),
        recentCharges = segments.asReversed().take(RECENT_CHARGE_COUNT).map { it.toUi(capacity) }
    )
}

/** 充入电量:有电池容量时「充入约 136 kWh」,否则「充入 181%」。 */
private fun chargedText(percent: Int, batteryCapacityKwh: Double?): String {
    val kwh = BatteryUnits.percentToKwh(percent.toDouble(), batteryCapacityKwh)
    return if (kwh != null) "充入约 ${VehicleFormats.wholeNumber(kwh)} kWh" else "充入 $percent%"
}

private fun consumptionMetric(
    consumption: ConsumptionText?,
    comparison: PeriodComparison,
    period: StatsPeriod
): MetricUi {
    val previousLabel = period.previousLabel
    val ratio = comparison.consumptionChangeRatio
    val (caption, tone) = when {
        previousLabel == null || ratio == null -> null to CaptionTone.NEUTRAL
        ratio.percentRounded() == 0L -> "与${previousLabel}持平" to CaptionTone.NEUTRAL
        ratio > 0 -> "↑ ${ratio.percentRounded()}% 较$previousLabel" to CaptionTone.WORSE
        else -> "↓ ${ratio.percentRounded()}% 较$previousLabel" to CaptionTone.BETTER
    }
    return MetricUi(
        value = consumption?.value ?: "—",
        // 标签已经写了「百公里电耗」,卡片上只标 kWh 或 %,窄屏也放得下。
        unit = consumption?.unit?.substringBefore('/'),
        label = "百公里电耗",
        caption = caption,
        captionTone = tone
    )
}

private fun costPerKmMetric(
    stats: VehiclePeriodStats,
    comparison: PeriodComparison,
    period: StatsPeriod
): MetricUi {
    val previousLabel = period.previousLabel
    val delta = comparison.costPerKmChangeCents
    val (caption, tone) = when {
        previousLabel == null || delta == null -> null to CaptionTone.NEUTRAL
        abs(delta) < 0.5 -> "与${previousLabel}持平" to CaptionTone.NEUTRAL
        delta > 0 -> "↑ ${VehicleFormats.yuanPerKm(delta)} 较$previousLabel" to CaptionTone.WORSE
        else -> "↓ ${VehicleFormats.yuanPerKm(-delta)} 较$previousLabel" to CaptionTone.BETTER
    }
    return MetricUi(
        value = stats.costPerKmCents?.let { VehicleFormats.yuanPerKm(it) } ?: "—",
        label = "每公里成本",
        caption = caption,
        captionTone = tone
    )
}

private fun Double.percentRounded(): Long = (abs(this) * 100).roundToLong()

private fun consumptionHint(
    recordCount: Int,
    stats: VehiclePeriodStats,
    period: StatsPeriod
): String? {
    return when {
        recordCount == 1 -> "再记一次充电就能算出电耗"
        stats.consumptionPercentPer100Km != null -> null
        stats.segmentCount == 0 -> "${period.noun}还没有结算的区间，下次充电后更新电耗"
        stats.missedSegmentCount == stats.segmentCount -> "${period.noun}的区间都标了漏记，电耗暂不计算"
        stats.anomalySegmentCount > 0 -> "${period.noun}的区间有异常已排除，电耗暂不计算；可在充电记录里检查"
        else -> "${period.noun}的区间是漏记或里程未增加，电耗暂不计算"
    }
}

private class TrendPoint(
    val month: YearMonth,
    /** null 表示这个月没有可用的数据。 */
    val value: Double?
)

private fun buildTrend(
    segments: List<ChargeSegment>,
    today: LocalDate,
    metric: TrendMetric,
    batteryCapacityKwh: Double?
): TrendUi {
    val series = VehicleStatsCalculator.monthlySeries(segments, YearMonth.from(today))
    val points = series.map { monthly ->
        val stats = monthly.stats
        TrendPoint(
            month = monthly.month,
            value = when (metric) {
                TrendMetric.DISTANCE -> stats.distanceKm.takeIf { stats.segmentCount > 0 }
                TrendMetric.CONSUMPTION -> stats.consumptionPercentPer100Km?.let {
                    BatteryUnits.percentToKwh(it, batteryCapacityKwh) ?: it
                }
                TrendMetric.COST -> (stats.costCents / 100.0).takeIf { stats.chargeCount > 0 }
            }
        )
    }
    val withData = points.filter { it.value != null }
    val maxPoint = withData.maxByOrNull { it.value!! }
    val minPoint = withData.minByOrNull { it.value!! }
    val current = points.last()
    val average = when (metric) {
        // 电耗是比率,按 Σ 用电 ÷ Σ 里程 加权平均,而不是把每月电耗直接平均。
        TrendMetric.CONSUMPTION -> {
            val validKm = series.sumOf { it.stats.validDistanceKm }
            val socUsed = series.sumOf { it.stats.validSocUsedPercent }
            if (validKm > 0 && socUsed > 0) {
                val percent = socUsed * 100.0 / validKm
                BatteryUnits.percentToKwh(percent, batteryCapacityKwh) ?: percent
            } else {
                null
            }
        }
        else -> withData.takeIf { it.isNotEmpty() }?.map { it.value!! }?.average()
    }
    val unit = when (metric) {
        TrendMetric.DISTANCE -> "km"
        TrendMetric.CONSUMPTION -> if (batteryCapacityKwh != null && batteryCapacityKwh > 0) "kWh/百公里" else "%/百公里"
        TrendMetric.COST -> ""
    }

    fun format(value: Double): String = when (metric) {
        TrendMetric.DISTANCE -> VehicleFormats.wholeNumber(value)
        TrendMetric.CONSUMPTION -> VehicleFormats.oneDecimal(value)
        TrendMetric.COST -> VehicleFormats.yuanRounded(value * 100)
    }

    fun withUnit(value: Double): String = if (unit.isEmpty()) format(value) else "${format(value)} $unit"

    val labelledMonths = setOfNotNull(maxPoint?.month, minPoint?.month, current.month.takeIf { current.value != null })
    val bars = points.mapIndexed { index, point ->
        TrendBarUi(
            label = if (index == 0 || point.month.monthValue == 1) "${point.month.monthValue}月" else "${point.month.monthValue}",
            value = (point.value ?: 0.0).toFloat().coerceAtLeast(0f),
            valueLabel = point.value?.takeIf { point.month in labelledMonths }?.let(::format),
            highlighted = index == points.lastIndex
        )
    }
    val summary = when {
        withData.isEmpty() -> "近 12 个月还没有可用的${metric.label}数据。"
        withData.size == 1 -> "目前只有 ${withData.single().month.monthValue} 月的数据（${withUnit(withData.single().value!!)}），记满几个月后能看出趋势。"
        else -> {
            val averageText = average?.let { "虚线为近 12 个月平均 ${withUnit(it)}；" }.orEmpty()
            "$averageText${maxPoint!!.month.monthValue} 月最高 ${format(maxPoint.value!!)}，" +
                "${minPoint!!.month.monthValue} 月最低 ${format(minPoint.value!!)}。"
        }
    }
    return TrendUi(
        bars = bars,
        average = average?.takeIf { withData.size > 1 }?.toFloat(),
        summary = summary,
        hasData = withData.isNotEmpty()
    )
}

private fun buildComposition(
    stats: VehiclePeriodStats,
    period: StatsPeriod,
    batteryCapacityKwh: Double?
): CompositionUi? {
    if (stats.chargedPercent <= 0 || stats.chargeTypes.isEmpty()) return null
    val rows = stats.chargeTypes.map { summary ->
        CompositionRowUi(
            chargeType = summary.chargeType,
            share = summary.chargedPercent.toFloat() / stats.chargedPercent,
            detail = "${summary.chargeCount} 次 · 充入 ${energyText(summary.chargedPercent, batteryCapacityKwh)}",
            cost = VehicleFormats.yuan(summary.costCents)
        )
    }
    val top = stats.chargeTypes.first()
    val topShare = (top.chargedPercent * 100.0 / stats.chargedPercent).roundToLong()
    val headline = buildString {
        append("$topShare% 的电来自${top.chargeType.label}")
        val topFullCharge = top.fullChargeCostCents
        if (top.costCents == 0L) {
            append("，没花钱")
        } else if (topFullCharge != null) {
            append("，充满一次约 ${VehicleFormats.yuanRounded(topFullCharge)}")
        }
    }
    val priciest = stats.chargeTypes.drop(1)
        .filter { it.costCents > 0 && it.fullChargeCostCents != null }
        .maxByOrNull { it.fullChargeCostCents!! }
    val tail = priciest?.let {
        "；${it.chargeType.label}充满一次约 ${VehicleFormats.yuanRounded(it.fullChargeCostCents!!)}"
    }.orEmpty()
    return CompositionUi(
        title = "充电构成 · ${period.title}",
        rows = rows,
        conclusion = headline + tail
    )
}
