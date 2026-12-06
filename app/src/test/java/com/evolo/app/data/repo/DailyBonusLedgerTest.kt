package com.evolo.app.data.repo

import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyBonusLedgerTest {
    @Test
    fun `single task completion awards task points plus one daily bonus`() {
        val ledger = mutableListOf(PointsLedgerEntity(id = 1, delta = 10, reason = LedgerReason.TASK_DONE, epochDay = 20, createdAt = 1))
        val bonus = DailyBonusLedger.adjustment(ledger, 20, 1, 1, 5, 2)!!
        ledger += bonus.copy(id = 2)

        assertEquals(15, ledger.sumOf { it.delta })
        assertEquals(5, DailyBonusLedger.awardedPoints(ledger, 20))
        assertNull(DailyBonusLedger.adjustment(ledger, 20, 1, 1, 5, 3))
    }

    @Test
    fun `undo and recomplete restores the same daily entitlement without duplication`() {
        val ledger = mutableListOf<PointsLedgerEntity>()
        repeat(3) {
            DailyBonusLedger.adjustment(ledger, 20, 1, 1, 5, 1)?.let { ledger += it.copy(id = ledger.size + 1L) }
            assertEquals(5, DailyBonusLedger.awardedPoints(ledger, 20))
            assertNull(DailyBonusLedger.adjustment(ledger, 20, 1, 1, 5, 1))
            DailyBonusLedger.adjustment(ledger, 20, 1, 0, 5, 1)?.let { ledger += it.copy(id = ledger.size + 1L) }
            assertEquals(0, DailyBonusLedger.awardedPoints(ledger, 20))
        }
        assertEquals(1, ledger.count { it.reason == LedgerReason.DAY_BONUS })
    }

    @Test
    fun `no schedule incomplete day and zero configured bonus never award`() {
        assertNull(DailyBonusLedger.adjustment(emptyList(), 20, 0, 0, 5, 1))
        assertNull(DailyBonusLedger.adjustment(emptyList(), 20, 2, 1, 5, 1))
        assertNull(DailyBonusLedger.adjustment(emptyList(), 20, 1, 1, 0, 1))
    }

    @Test
    fun `other day and task revocations do not affect daily bonus`() {
        val ledger = listOf(
            PointsLedgerEntity(id = 1, delta = 5, reason = LedgerReason.DAY_BONUS, epochDay = 19, createdAt = 1),
            PointsLedgerEntity(id = 2, delta = 10, reason = LedgerReason.TASK_DONE, epochDay = 20, createdAt = 1),
            PointsLedgerEntity(id = 3, delta = -10, reason = LedgerReason.REVOKE, refId = 2, epochDay = 20, createdAt = 2),
        )
        assertEquals(0, DailyBonusLedger.awardedPoints(ledger, 20))
        assertEquals(5, DailyBonusLedger.adjustment(ledger, 20, 1, 1, 5, 3)!!.delta)
    }
}
