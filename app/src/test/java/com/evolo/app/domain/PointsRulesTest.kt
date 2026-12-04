package com.evolo.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsRulesTest {
    @Test
    fun taskPointsAreAddedAndRevokedSymmetrically() {
        assertEquals(10, PointsRules.taskCompletion(10))
        assertEquals(-10, PointsRules.taskRevocation(10))
    }

    @Test
    fun dailyBonusRequiresAtLeastOneTaskAndAllTasksDoneOrOnLeave() {
        assertEquals(5, PointsRules.dailyBonus(2, 2, 5))
        assertEquals(0, PointsRules.dailyBonus(2, 1, 5))
        assertEquals(0, PointsRules.dailyBonus(0, 0, 5))
    }

    @Test
    fun streakBonusesOnlyApplyAtMilestones() {
        assertEquals(0, PointsRules.streakMilestonePoints(6))
        assertEquals(20, PointsRules.streakMilestonePoints(7))
        assertEquals(40, PointsRules.streakMilestonePoints(14))
        assertEquals(100, PointsRules.streakMilestonePoints(30))
    }

    @Test
    fun redemptionRequiresPositiveCostAndSufficientBalance() {
        assertTrue(PointsRules.canRedeem(150, 150))
        assertFalse(PointsRules.canRedeem(149, 150))
        assertFalse(PointsRules.canRedeem(150, 0))
        assertEquals(-150, PointsRules.redemptionDelta(150))
    }
}
