package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanValidatorTest {
    @Test
    fun `preserves in range task duration and preselects only first four tasks`() {
        val plan = ProposedPlan(
            summary = "  先从小事开始  ",
            tasks = (0..5).map { index ->
                ProposedTask("  任务 $index ", targetMinutes = 60, points = 60)
            },
            rewards = emptyList(),
        )

        val validated = PlanValidator.validate(plan)

        assertEquals("先从小事开始", validated.summary)
        assertEquals("任务 0", validated.tasks.first().title)
        assertEquals(60, validated.tasks.first().targetMinutes)
        assertEquals(50, validated.tasks.first().points)
        assertTrue(validated.needsFirstWeekLimitNotice)
        assertEquals(setOf(0, 1, 2, 3), validated.initiallySelectedTaskIndices)
    }

    @Test
    fun `validates weekly schedule and reminder time`() {
        val plan = ProposedPlan(
            summary = "每周计划",
            tasks = listOf(
                ProposedTask(
                    title = "运动",
                    scheduleType = ScheduleType.WEEKDAYS,
                    weekdays = setOf(0, 2, 4),
                    targetMinutes = 20,
                    points = 20,
                    reminderTime = "08:05",
                ),
            ),
            rewards = listOf(ProposedReward("休息一会", 40)),
        )

        val validated = PlanValidator.validate(plan)

        assertEquals("08:05", validated.tasks.single().reminderTime)
        assertEquals(setOf(0, 2, 4), validated.tasks.single().weekdays)
        assertFalse(validated.needsFirstWeekLimitNotice)
    }

    @Test
    fun `rejects empty weekly schedule and malformed reminder`() {
        assertThrows(IllegalArgumentException::class.java) {
            PlanValidator.validate(
                ProposedPlan(
                    summary = "计划",
                    tasks = listOf(
                        ProposedTask(
                            "运动",
                            scheduleType = ScheduleType.WEEKDAYS,
                            targetMinutes = 10,
                            points = 10,
                        ),
                    ),
                    rewards = emptyList(),
                ),
            )
        }
        assertThrows(java.time.format.DateTimeParseException::class.java) {
            PlanValidator.validate(
                ProposedPlan(
                    summary = "计划",
                    tasks = listOf(ProposedTask("运动", targetMinutes = 10, points = 10, reminderTime = "25:90")),
                    rewards = emptyList(),
                ),
            )
        }
    }

    @Test
    fun `rejects missing required plan fields`() {
        assertThrows(IllegalArgumentException::class.java) {
            PlanValidator.validate(
                ProposedPlan(
                    summary = " ",
                    tasks = listOf(ProposedTask("运动", targetMinutes = 10, points = 10)),
                    rewards = emptyList(),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            PlanValidator.validate(
                ProposedPlan(
                    summary = "计划",
                    tasks = emptyList(),
                    rewards = emptyList(),
                ),
            )
        }
    }

    @Test
    fun `rejects an out of range duration instead of silently shortening it`() {
        assertThrows(IllegalArgumentException::class.java) {
            PlanValidator.validate(
                ProposedPlan(
                    summary = "计划",
                    tasks = listOf(ProposedTask("学习英语", targetMinutes = 240, points = 10)),
                    rewards = emptyList(),
                ),
            )
        }
    }
}
