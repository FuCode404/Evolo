package com.evolo.app.data.repo

import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.domain.PointsRules

internal object DailyBonusLedger {
    private fun entries(ledger: List<PointsLedgerEntity>, epochDay: Long): List<PointsLedgerEntity> {
        val dayEntries = ledger.filter { it.epochDay == epochDay }
        val ids = dayEntries.filter { it.reason == LedgerReason.DAY_BONUS }.mapTo(mutableSetOf()) { it.id }
        do {
            val previousSize = ids.size
            dayEntries.filter { it.reason == LedgerReason.REVOKE && it.refId?.let(ids::contains) == true }.forEach { ids += it.id }
        } while (ids.size != previousSize)
        return dayEntries.filter { it.id in ids }
    }

    fun awardedPoints(ledger: List<PointsLedgerEntity>, epochDay: Long): Int =
        entries(ledger, epochDay).sumOf { it.delta }.coerceAtLeast(0)

    fun adjustment(
        ledger: List<PointsLedgerEntity>,
        epochDay: Long,
        scheduledTasks: Int,
        completedTasks: Int,
        configuredPoints: Int,
        now: Long,
    ): PointsLedgerEntity? {
        val bonusEntries = entries(ledger, epochDay)
        val original = bonusEntries.firstOrNull { it.reason == LedgerReason.DAY_BONUS }
        val entitlement = PointsRules.dailyBonus(scheduledTasks, completedTasks, original?.delta ?: configuredPoints)
        val delta = entitlement - bonusEntries.sumOf { it.delta }
        if (delta == 0) return null
        return PointsLedgerEntity(
            delta = delta,
            reason = if (original == null) LedgerReason.DAY_BONUS else LedgerReason.REVOKE,
            refId = bonusEntries.maxByOrNull { it.id }?.id,
            epochDay = epochDay,
            createdAt = now,
        )
    }
}
