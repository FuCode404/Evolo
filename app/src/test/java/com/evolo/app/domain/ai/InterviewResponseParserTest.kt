package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InterviewResponseParserTest {
    @Test
    fun `parses question response and choices`() {
        val reply = InterviewResponseParser.parse(
            """{"type":"question","text":"每天有多少时间？","options":["10 分钟","半小时"]}""",
        ) as InterviewReply.Question

        assertEquals("每天有多少时间？", reply.text)
        assertEquals(listOf("10 分钟", "半小时"), reply.options)
    }

    @Test
    fun `parses and validates a plan response`() {
        val reply = InterviewResponseParser.parse(
            """{"type":"plan","summary":"先轻松开始","tasks":[{"title":"散步","note":null,"scheduleType":"WEEKDAYS","weekdays":[0,2],"targetMinutes":12,"points":12,"reminderTime":"19:00"}],"rewards":[{"name":"看一集剧","cost":60}]}""",
        ) as InterviewReply.Plan

        assertEquals(ScheduleType.WEEKDAYS, reply.value.tasks.single().scheduleType)
        assertEquals(setOf(0, 2), reply.value.tasks.single().weekdays)
        assertEquals(60, reply.value.rewards.single().cost)
    }

    @Test
    fun `rejects missing and incorrectly typed fields`() {
        assertThrows(Exception::class.java) {
            InterviewResponseParser.parse("""{"type":"question","text":"问题"}""")
        }
        assertThrows(Exception::class.java) {
            InterviewResponseParser.parse(
                """{"type":"question","text":"问题","options":[1,2]}""",
            )
        }
        assertThrows(Exception::class.java) {
            InterviewResponseParser.parse(
                """{"type":"plan","summary":"计划","tasks":[{"title":"走路","scheduleType":"DAILY","weekdays":[],"targetMinutes":10,"points":10}],"rewards":[]}""",
            )
        }
        assertThrows(Exception::class.java) {
            InterviewResponseParser.parse("不是 JSON")
        }
    }

    @Test
    fun `maps reminder update to current task context and rejects unknown tasks`() {
        val existingTask = TaskEntity(
            id = 8,
            title = "晨间阅读",
            reminderTime = "07:00",
            createdAt = 1,
        )
        val raw = """{"type":"updates","summary":"将提醒推迟十五分钟","updates":[{"taskId":8,"reminderTime":"07:15"}]}"""

        val reply = InterviewResponseParser.parse(raw, listOf(existingTask)) as InterviewReply.Updates

        assertEquals("晨间阅读", reply.value.updates.single().taskTitle)
        assertEquals("07:00", reply.value.updates.single().oldReminderTime)
        assertEquals("07:15", reply.value.updates.single().newReminderTime)
        assertThrows(IllegalArgumentException::class.java) {
            InterviewResponseParser.parse(
                """{"type":"updates","summary":"修改提醒","updates":[{"taskId":99,"reminderTime":"07:15"}]}""",
                listOf(existingTask),
            )
        }
    }
}
