package com.vetoer.recordall.core.domain.vehicle

import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.EntityId
import java.time.Instant

/** 录入表单的当前值;没填的字段为 null。 */
data class ChargeRecordInput(
    val occurredAt: Instant,
    val odometerKm: Double?,
    val socBefore: Int?,
    val socAfter: Int?,
    val costCents: Long?,
    val missedPrevious: Boolean
)

enum class ChargeField {
    ODOMETER,
    SOC_BEFORE,
    SOC_AFTER,
    COST
}

enum class IssueSeverity {
    /** 不能保存。 */
    ERROR,

    /** 提示用户确认,仍可保存。 */
    WARNING
}

/** 校验规则见用车方案 §5.3;文案由界面层按类型生成。 */
sealed interface ChargeValidationIssue {
    val field: ChargeField
    val severity: IssueSeverity

    data object OdometerMissing : ChargeValidationIssue {
        override val field = ChargeField.ODOMETER
        override val severity = IssueSeverity.ERROR
    }

    /** 表显里程必须介于时间上前后两条记录之间;[maxKm] 为 null 表示后面没有记录。 */
    data class OdometerOutOfOrder(val minKm: Double, val maxKm: Double?) : ChargeValidationIssue {
        override val field = ChargeField.ODOMETER
        override val severity = IssueSeverity.ERROR
    }

    data class DistanceUnusuallyLarge(val distanceKm: Double) : ChargeValidationIssue {
        override val field = ChargeField.ODOMETER
        override val severity = IssueSeverity.WARNING
    }

    data class SocMissing(override val field: ChargeField) : ChargeValidationIssue {
        override val severity = IssueSeverity.ERROR
    }

    data class SocOutOfRange(override val field: ChargeField) : ChargeValidationIssue {
        override val severity = IssueSeverity.ERROR
    }

    data object SocAfterNotAboveBefore : ChargeValidationIssue {
        override val field = ChargeField.SOC_AFTER
        override val severity = IssueSeverity.ERROR
    }

    /** 本次充前% 高于上次充后%,可能漏记了一次充电。 */
    data class SocAboveLastCharge(val previousSocAfter: Int) : ChargeValidationIssue {
        override val field = ChargeField.SOC_BEFORE
        override val severity = IssueSeverity.WARNING
    }

    data object CostMissing : ChargeValidationIssue {
        override val field = ChargeField.COST
        override val severity = IssueSeverity.ERROR
    }

    data object CostNegative : ChargeValidationIssue {
        override val field = ChargeField.COST
        override val severity = IssueSeverity.ERROR
    }
}

data class ChargeValidationResult(
    val issues: List<ChargeValidationIssue>,
    /** 时间上紧挨着的前一条记录;新录入的区间从它开始算。 */
    val previous: ChargeRecord?,
    val next: ChargeRecord?,
    /** 本区间预览;有前一条记录且里程、充前电量都填了才有值。 */
    val preview: SegmentMeasure?
) {
    val canSave: Boolean
        get() = issues.none { it.severity == IssueSeverity.ERROR }

    fun issuesFor(field: ChargeField): List<ChargeValidationIssue> = issues.filter { it.field == field }
}

object ChargeRecordValidator {
    /** 距上次超过这个里程时提醒确认,常见原因是多输了一位。 */
    const val LARGE_DISTANCE_WARNING_KM = 2_000.0

    private val SOC_RANGE = 0..100

    /**
     * 按 [existingRecords](同一辆车)校验 [input];编辑时传入 [editingRecordId],
     * 被编辑的记录本身不参与前后比较。
     */
    fun validate(
        input: ChargeRecordInput,
        existingRecords: List<ChargeRecord>,
        editingRecordId: EntityId? = null
    ): ChargeValidationResult {
        val others = existingRecords
            .filter { it.deletedAt == null && it.id != editingRecordId }
            .sortedWith(ChargeSegmentCalculator.chargeOrder)
        val previous = others.lastOrNull { it.occurredAt <= input.occurredAt }
        val next = others.firstOrNull { it.occurredAt > input.occurredAt }

        val issues = buildList {
            addAll(odometerIssues(input.odometerKm, previous, next))
            addAll(socIssues(input, previous))
            when {
                input.costCents == null -> add(ChargeValidationIssue.CostMissing)
                input.costCents < 0 -> add(ChargeValidationIssue.CostNegative)
            }
        }

        val preview = if (previous != null && input.odometerKm != null && input.socBefore != null) {
            ChargeSegmentCalculator.measure(
                previous = previous,
                odometerKm = input.odometerKm,
                socBefore = input.socBefore,
                missedPrevious = input.missedPrevious
            )
        } else {
            null
        }

        return ChargeValidationResult(
            issues = issues,
            previous = previous,
            next = next,
            preview = preview
        )
    }

    private fun odometerIssues(
        odometerKm: Double?,
        previous: ChargeRecord?,
        next: ChargeRecord?
    ): List<ChargeValidationIssue> {
        if (odometerKm == null) return listOf(ChargeValidationIssue.OdometerMissing)
        val minKm = previous?.odometerKm ?: 0.0
        val maxKm = next?.odometerKm
        if (odometerKm < minKm || (maxKm != null && odometerKm > maxKm)) {
            return listOf(ChargeValidationIssue.OdometerOutOfOrder(minKm = minKm, maxKm = maxKm))
        }
        val distanceKm = previous?.let { odometerKm - it.odometerKm }
        if (distanceKm != null && distanceKm > LARGE_DISTANCE_WARNING_KM) {
            return listOf(ChargeValidationIssue.DistanceUnusuallyLarge(distanceKm))
        }
        return emptyList()
    }

    private fun socIssues(
        input: ChargeRecordInput,
        previous: ChargeRecord?
    ): List<ChargeValidationIssue> = buildList {
        val before = input.socBefore
        val after = input.socAfter
        when {
            before == null -> add(ChargeValidationIssue.SocMissing(ChargeField.SOC_BEFORE))
            before !in SOC_RANGE -> add(ChargeValidationIssue.SocOutOfRange(ChargeField.SOC_BEFORE))
        }
        when {
            after == null -> add(ChargeValidationIssue.SocMissing(ChargeField.SOC_AFTER))
            after !in SOC_RANGE -> add(ChargeValidationIssue.SocOutOfRange(ChargeField.SOC_AFTER))
        }
        val validBefore = before?.takeIf { it in SOC_RANGE }
        val validAfter = after?.takeIf { it in SOC_RANGE }
        if (validBefore != null && validAfter != null && validAfter <= validBefore) {
            add(ChargeValidationIssue.SocAfterNotAboveBefore)
        }
        if (validBefore != null && previous != null && !input.missedPrevious && validBefore > previous.socAfter) {
            add(ChargeValidationIssue.SocAboveLastCharge(previousSocAfter = previous.socAfter))
        }
    }
}
