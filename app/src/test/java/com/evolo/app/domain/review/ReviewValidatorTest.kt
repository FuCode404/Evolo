package com.evolo.app.domain.review

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewValidatorTest {
    @Test
    fun `caps target and points increases to twenty percent and drops unknown tasks`() {
        val review = ProposedReview(
            summary = "一周总结",
            encouragement = "继续保持",
            adjustments = listOf(
                ProposedAdjustment(1, "INCREASE_TARGET", 30, "可以逐渐增加"),
                ProposedAdjustment(1, "CHANGE_POINTS", 50, "提高奖励"),
                ProposedAdjustment(999, "PAUSE_TASK", 0, "任务已不存在"),
            ),
        )

        val validated = ReviewValidator.validate(
            review,
            mapOf(1L to TaskReviewValues(targetMinutes = 10, weekdayMask = 0x7f, points = 20)),
        )

        assertEquals(listOf(12, 24), validated.adjustments.map(ValidatedAdjustment::newValue))
        assertEquals(2, validated.adjustments.size)
        assertTrue(validated.summary.isNotBlank())
    }

    @Test
    fun `cannot increase a value below five because integer step would exceed twenty percent`() {
        val validated = ReviewValidator.validate(
            ProposedReview(
                summary = "总结",
                encouragement = "加油",
                adjustments = listOf(ProposedAdjustment(1, "INCREASE_TARGET", 5, "先慢慢来")),
            ),
            mapOf(1L to TaskReviewValues(targetMinutes = 3, weekdayMask = 1, points = 10)),
        )

        assertEquals(3, validated.adjustments.single().newValue)
    }

    @Test
    fun `increase and decrease actions cannot reverse their requested direction`() {
        val validated = ReviewValidator.validate(
            ProposedReview(
                summary = "总结",
                encouragement = "加油",
                adjustments = listOf(
                    ProposedAdjustment(1, "INCREASE_TARGET", 4, "增加一点"),
                    ProposedAdjustment(1, "DECREASE_TARGET", 20, "先缩短"),
                ),
            ),
            mapOf(1L to TaskReviewValues(targetMinutes = 10, weekdayMask = 1, points = 10)),
        )

        assertEquals(listOf(10, 10), validated.adjustments.map(ValidatedAdjustment::newValue))
    }
}
