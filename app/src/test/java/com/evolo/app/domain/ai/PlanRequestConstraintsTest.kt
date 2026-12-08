package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanRequestConstraintsTest {
    @Test
    fun `reads an explicit Chinese one hour request`() {
        val request = PlanRequestConstraints.fromUserMessages(listOf("我想每天安排一个小时学习英语"))

        assertEquals(listOf(60), request.explicitDurationsMinutes)
    }

    @Test
    fun `latest explicit duration replaces earlier duration`() {
        val request = PlanRequestConstraints.fromUserMessages(
            listOf("安排每天一个小时学习英语", "改成每天30分钟就好"),
        )

        assertEquals(listOf(30), request.explicitDurationsMinutes)
    }

    @Test
    fun `duration correction within one message replaces the earlier value but retains activity`() {
        val request = PlanRequestConstraints.fromUserMessages(
            listOf("英语学习安排一小时，时长改成30分钟"),
        )

        assertEquals(listOf(30), request.explicitDurationsMinutes)
        assertTrue(request.requiredActivityTerms.containsAll(listOf("英语", "学习")))
    }

    @Test
    fun `ignores the duration and activity described as the incorrect AI result`() {
        val request = PlanRequestConstraints.fromUserMessages(
            listOf("我想每天安排一个小时的英语学习，但 AI 实际给到20分钟的英语听力"),
        )

        assertEquals(listOf(60), request.explicitDurationsMinutes)
        assertTrue(request.requiredActivityTerms.containsAll(listOf("英语", "学习")))
        assertTrue("听力" !in request.requiredActivityTerms)
    }

    @Test
    fun `rejects a plan that changes the requested duration`() {
        val request = PlanRequestConstraints.fromUserMessages(listOf("每天一个小时学习英语"))
        val plan = PlanValidator.validate(
            ProposedPlan("英语学习", listOf(ProposedTask("英语听力", targetMinutes = 20, points = 10)), emptyList()),
        )

        assertThrows(IllegalArgumentException::class.java) { request.validate(plan) }
    }

    @Test
    fun `rejects a narrower activity when the user specified a broader one`() {
        val request = PlanRequestConstraints.fromUserMessages(listOf("每天一个小时的英语学习"))
        val plan = PlanValidator.validate(
            ProposedPlan("英语听力", listOf(ProposedTask("英语听力", targetMinutes = 60, points = 10)), emptyList()),
        )

        assertThrows(IllegalArgumentException::class.java) { request.validate(plan) }
    }

    @Test
    fun `rejects an activity the user explicitly ruled out`() {
        val request = PlanRequestConstraints.fromUserMessages(listOf("学习英语，但不要安排听力练习"))
        val plan = PlanValidator.validate(
            ProposedPlan("英语学习", listOf(ProposedTask("英语听力练习", targetMinutes = 30, points = 10)), emptyList()),
        )

        assertTrue(request.excludedActivityTerms.contains("听力"))
        assertThrows(IllegalArgumentException::class.java) { request.validate(plan) }
    }

    @Test
    fun `keeps only explicitly requested rewards`() {
        val unrequested = PlanRequestConstraints.fromUserMessages(listOf("每天学习英语一小时"))
        val request = PlanRequestConstraints.fromUserMessages(listOf("每天学习英语一小时，给我加个奖励"))
        val plan = PlanValidator.validate(
            ProposedPlan(
                "英语学习",
                listOf(ProposedTask("英语学习", targetMinutes = 60, points = 10)),
                listOf(ProposedReward("看一集剧", 50)),
            ),
        )

        assertTrue(unrequested.apply(plan).rewards.isEmpty())
        assertTrue(request.rewardsRequested)
        assertEquals(plan.rewards, request.apply(plan).rewards)
    }

    @Test
    fun `accepts requested duration without rewriting the activity`() {
        val request = PlanRequestConstraints.fromUserMessages(listOf("只要每天学习英语一个小时，不需要奖励"))
        val plan = PlanValidator.validate(
            ProposedPlan("英语学习", listOf(ProposedTask("学习英语", targetMinutes = 60, points = 10)), emptyList()),
        )

        request.validate(plan)
        assertEquals(ScheduleType.DAILY, plan.tasks.single().scheduleType)
        assertTrue(PlanRequestConstraints.fromUserMessages(listOf("不要加奖励")).let { !it.rewardsRequested })
    }
}
