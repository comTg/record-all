package com.vetoer.recordall.core.data.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId

/**
 * 发射“当前日期”的冷流:订阅后立即发一次当前日期,并按 [checkIntervalMillis] 粒度复查,
 * 一旦跨过零点(日期变化)就发射新值,其余复查被 [distinctUntilChanged] 过滤。
 *
 * 配合 `stateIn(WhileSubscribed)` 使用时仅在有订阅者时运行;App 长时间驻留跨过零点后,
 * “距今天数 / 本月记录数 / 今天高亮 / 需要关注”等依赖当天日期的指标即可自动刷新,
 * 不必等进程重启。[dateProvider] 与 [checkIntervalMillis] 便于测试注入。
 */
fun currentDateFlow(
    zoneId: ZoneId,
    checkIntervalMillis: Long = 60_000L,
    dateProvider: () -> LocalDate = { LocalDate.now(zoneId) }
): Flow<LocalDate> = flow {
    while (true) {
        emit(dateProvider())
        delay(checkIntervalMillis)
    }
}.distinctUntilChanged()
