package com.evolo.app.ui.interview

import com.evolo.app.data.ai.AiChatMessage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class InterviewDraftTest {
    @Test
    fun `assistant punctuation after Chinese characters renders fullwidth`() {
        assertEquals("确定？再看看！时间：九点；提醒，开始。", normalizeChinesePunctuation("确定?再看看!时间:九点;提醒,开始。"))
        assertEquals("English? remains unchanged", normalizeChinesePunctuation("English? remains unchanged"))
    }

    @Test
    fun `older draft without question progress fields remains readable`() {
        val oldDraft = """{"messages":[],"state":{"questionsAsked":3},"nextMessageId":4,"questionsAsked":3}"""

        val restored = Json.decodeFromString<InterviewDraft>(oldDraft)

        val state = restored.state.restoreQuestionProgress(restored.questionsAsked)
        assertEquals(3, state.questionNumber)
        assertEquals(8, state.maxQuestions)
    }

    @Test
    fun `conversation and edited preview survive serialization`() {
        val original = InterviewDraft(
            messages = listOf(
                AiChatMessage("user", "请把两个提醒都延后十五分钟"),
                AiChatMessage("assistant", "{\"type\":\"updates\"}"),
            ),
            state = InterviewUiState(
                messages = listOf(
                    InterviewMessage(0, true, "请把两个提醒都延后十五分钟"),
                    InterviewMessage(1, false, "预览调整", listOf("确认")),
                ),
                preview = InterviewPlanPreview(
                    summary = "将两项提醒后移",
                    tasks = emptyList(),
                    rewards = emptyList(),
                    needsFirstWeekLimitNotice = false,
                    updates = listOf(EditableTaskUpdate(1, "晨间阅读", "07:00", "07:15")),
                ),
            ),
            nextMessageId = 2,
            questionsAsked = 1,
        )

        val encoded = Json.encodeToString(original)
        val restored = Json.decodeFromString<InterviewDraft>(encoded)

        assertEquals(original, restored)
    }
}
