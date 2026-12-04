package com.evolo.app.domain

object PointsRules {
    fun taskCompletion(taskPoints: Int): Int {
        require(taskPoints >= 0)
        return taskPoints
    }

    fun taskRevocation(taskPoints: Int): Int = -taskCompletion(taskPoints)

    fun dailyBonus(
        scheduledTaskCount: Int,
        completedOrLeaveTaskCount: Int,
        bonusPoints: Int,
    ): Int {
        require(scheduledTaskCount >= 0)
        require(completedOrLeaveTaskCount >= 0)
        require(bonusPoints >= 0)
        return if (
            scheduledTaskCount > 0 &&
            completedOrLeaveTaskCount >= scheduledTaskCount
        ) bonusPoints else 0
    }

    fun streakMilestonePoints(streakDays: Int): Int = when (streakDays) {
        7 -> 20
        14 -> 40
        30 -> 100
        else -> 0
    }

    fun canRedeem(balance: Int, cost: Int): Boolean =
        cost > 0 && balance >= cost

    fun redemptionDelta(cost: Int): Int {
        require(cost > 0)
        return -cost
    }

    fun balance(deltas: Iterable<Int>): Int = deltas.sum()
}
