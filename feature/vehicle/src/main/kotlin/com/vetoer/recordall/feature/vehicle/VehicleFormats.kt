package com.vetoer.recordall.feature.vehicle

import com.vetoer.recordall.core.domain.vehicle.BatteryUnits
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/** 用车页面的数字和日期格式;数字统一用千分位和半角小数点。 */
internal object VehicleFormats {
    private val numberLocale = Locale.US

    /** 表显里程:整数不带小数,否则保留一位。 */
    fun km(value: Double): String {
        val rounded = Math.round(value * 10) / 10.0
        return if (rounded % 1.0 == 0.0) {
            String.format(numberLocale, "%,.0f", rounded)
        } else {
            String.format(numberLocale, "%,.1f", rounded)
        }
    }

    fun kmWithUnit(value: Double): String = "${km(value)} km"

    /** 区间里程:「+56 km」;里程倒退时显示负号。 */
    fun distanceDelta(value: Double): String {
        return if (value >= 0) "+${km(value)} km" else "−${km(abs(value))} km"
    }

    fun oneDecimal(value: Double): String = String.format(numberLocale, "%.1f", value)

    fun wholeNumber(value: Double): String = String.format(numberLocale, "%,.0f", value)

    /** 金额:整元不带小数(¥0、¥120),否则两位小数(¥74.59)。 */
    fun yuan(cents: Long): String {
        return if (cents % 100 == 0L) {
            "¥" + String.format(numberLocale, "%,d", cents / 100)
        } else {
            "¥" + String.format(numberLocale, "%,.2f", cents / 100.0)
        }
    }

    /** 估算类金额取整到元,例如「充满约 ¥118」。 */
    fun yuanRounded(cents: Double): String = "¥" + String.format(numberLocale, "%,.0f", cents / 100.0)

    /** 每公里成本保留到分:¥0.08。 */
    fun yuanPerKm(cents: Double): String = "¥" + String.format(numberLocale, "%.2f", cents / 100.0)

    fun monthDay(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

    fun yearMonth(month: YearMonth): String = "${month.year}年${month.monthValue}月"

    fun weekday(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)

    fun clock(dateTime: LocalDateTime): String =
        String.format(numberLocale, "%02d:%02d", dateTime.hour, dateTime.minute)

    /** 「今天 22:05」「昨天 21:50」「10月12日 21:50」,跨年时带年份。 */
    fun chargeTime(dateTime: LocalDateTime, today: LocalDate): String {
        val date = dateTime.toLocalDate()
        val day = when {
            date == today -> "今天"
            date == today.minusDays(1) -> "昨天"
            date.year == today.year -> monthDay(date)
            else -> "${date.year}年${monthDay(date)}"
        }
        return "$day ${clock(dateTime)}"
    }

    fun daysAgo(days: Long): String = when (days) {
        0L -> "今天"
        1L -> "1 天前"
        else -> "$days 天前"
    }

    /** 表单里回显的里程:去掉多余的「.0」。 */
    fun editableKm(value: Double): String {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    fun editableYuan(cents: Long): String {
        return BigDecimal.valueOf(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
    }

    /** 「74.59」→ 7459 分;空白或格式不对返回 null。 */
    fun parseCents(text: String): Long? {
        val amount = text.trim().toBigDecimalOrNull() ?: return null
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    }
}

internal val ChargeType.label: String
    get() = when (this) {
        ChargeType.HOME -> "家充"
        ChargeType.PUBLIC_AC -> "公共慢充"
        ChargeType.PUBLIC_DC -> "公共快充"
        ChargeType.OTHER -> "其他"
    }

/** 电耗展示值:填了电池容量用 kWh/百公里,否则用 %/百公里。 */
internal data class ConsumptionText(
    val value: String,
    val unit: String
) {
    override fun toString(): String = "$value $unit"
}

internal fun consumptionText(percentPer100Km: Double, batteryCapacityKwh: Double?): ConsumptionText {
    val kwh = BatteryUnits.percentToKwh(percentPer100Km, batteryCapacityKwh)
    return if (kwh != null) {
        ConsumptionText(VehicleFormats.oneDecimal(kwh), "kWh/百公里")
    } else {
        ConsumptionText(VehicleFormats.oneDecimal(percentPer100Km), "%/百公里")
    }
}

/** 电量:「181%(约 136 kWh)」;没填电池容量时只显示 %。 */
internal fun energyText(percent: Int, batteryCapacityKwh: Double?): String {
    val kwh = BatteryUnits.percentToKwh(percent.toDouble(), batteryCapacityKwh)
    return if (kwh != null) "$percent%（约 ${VehicleFormats.wholeNumber(kwh)} kWh）" else "$percent%"
}

internal fun ChargeRecord.zone(): ZoneId =
    runCatching { ZoneId.of(timeZoneId) }.getOrDefault(ZoneId.systemDefault())

internal fun ChargeRecord.localDateTime(): LocalDateTime = occurredAt.atZone(zone()).toLocalDateTime()
