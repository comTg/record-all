package com.vetoer.recordall.core.domain.vehicle

/**
 * 电量% 与 kWh 的换算。计算内部统一用「电量% 和 km」,只在展示前换算一次;
 * 改了电池容量,历史数字自动按新值重算。
 */
object BatteryUnits {
    /** 没填电池容量(或容量不为正)时返回 null,界面改用 % 展示。 */
    fun percentToKwh(percent: Double, batteryCapacityKwh: Double?): Double? {
        val capacity = batteryCapacityKwh?.takeIf { it > 0 } ?: return null
        return percent * capacity / 100.0
    }
}
