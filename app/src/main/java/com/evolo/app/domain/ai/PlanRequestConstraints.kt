package com.evolo.app.domain.ai

import java.util.Locale

data class PlanRequestConstraints(
    val explicitDurationsMinutes: List<Int>,
    val rewardsRequested: Boolean,
    val requiredActivityTerms: List<String> = emptyList(),
    val excludedActivityTerms: List<String> = emptyList(),
) {
    fun validate(plan: ValidatedPlan) {
        if (explicitDurationsMinutes.isNotEmpty()) {
            val plannedDurations = plan.tasks.map(ProposedTask::targetMinutes).toMutableList()
            explicitDurationsMinutes.forEach { requested ->
                val matchingIndex = plannedDurations.indexOf(requested)
                require(matchingIndex >= 0) { "The plan changed an explicitly requested duration" }
                plannedDurations.removeAt(matchingIndex)
            }
        }
        val planText = plan.tasks.joinToString(" ") { "${it.title} ${it.note.orEmpty()}" }.lowercase(Locale.ROOT)
        require(requiredActivityTerms.all { it.lowercase(Locale.ROOT) in planText }) {
            "The plan changed the explicitly requested activity"
        }
        require(excludedActivityTerms.none { it.lowercase(Locale.ROOT) in planText }) {
            "The plan includes an activity the user excluded"
        }
    }

    fun apply(plan: ValidatedPlan): ValidatedPlan =
        if (rewardsRequested) plan else plan.copy(rewards = emptyList())

    companion object {
        private val DURATION = Regex("([0-9]{1,3}|[零〇一二两三四五六七八九十半]+)(?:个)?\\s*(小时|小時|分钟|分鐘|分|h)", RegexOption.IGNORE_CASE)
        private val REWARD = Regex("奖励|兑换|积分商店")
        private val REWARD_INTENT_NEGATIVE = Regex("不要|不需要|没有要求|没要求|无需|不想要|不想|不用|取消|去掉")
        private val REWARD_INTENT_POSITIVE = Regex("想要|需要|希望|添加|增加|设置|安排|创建|给我|加上|加个|加入")
        private val REWARD_AFTER_INTENT = Regex("给我|我想要|我需要|希望有|加上")
        private val NEGATED_ACTIVITY = Regex("(?:不是|不要|不想要|别安排|不需要|不想|而不是)\\s*([^，。；,.!?！？]{1,20})")
        private val DESCRIBED_OUTPUT = Regex("实际(?:给到|返回|生成)|结果(?:却|是)|AI实际|AI给到|却(?:给|生成)|反而")
        private val DURATION_OVERRIDE = Regex("改成|改为|调整为|改到|换成|而是")
        private val ACTIVITY_TERMS = listOf(
            "英语", "日语", "法语", "外语", "数学", "编程", "代码", "单词", "口语", "听力", "阅读", "读书", "写作",
            "学习", "学", "练习", "复习", "背诵", "运动", "跑步", "健身", "瑜伽", "冥想", "绘画", "吉他", "乐器",
        )
        private val ACTIVITY_SYNONYMS = mapOf(
            "english" to "英语", "japanese" to "日语", "math" to "数学", "coding" to "编程",
            "reading" to "阅读", "running" to "跑步", "exercise" to "运动", "study" to "学习",
        )
        private val ALL_ACTIVITY_TERMS = ACTIVITY_TERMS + ACTIVITY_SYNONYMS.keys

        fun fromUserMessages(messages: List<String>): PlanRequestConstraints {
            val intentMessage = messages.asReversed().firstOrNull { message ->
                DURATION.containsMatchIn(message) || ALL_ACTIVITY_TERMS.any { term -> message.contains(term, ignoreCase = true) }
            }
            val intentText = intentMessage?.let { message ->
                DESCRIBED_OUTPUT.find(message)?.let { message.substring(0, it.range.first) } ?: message
            }.orEmpty()
            val override = DURATION_OVERRIDE.findAll(intentText).lastOrNull()
            val durationText = override?.let { intentText.substring(it.range.last + 1) } ?: intentText
            val durations = parseDurations(durationText)
            val excludedTerms = messages.flatMap { message ->
                NEGATED_ACTIVITY.findAll(message).flatMap { match ->
                    ALL_ACTIVITY_TERMS.filter { term -> match.groupValues[1].contains(term, ignoreCase = true) }
                }.toList()
            }
                .map { ACTIVITY_SYNONYMS[it.lowercase(Locale.ROOT)] ?: it }
                .distinct()
            val termsText = if (override != null && ALL_ACTIVITY_TERMS.any { durationText.contains(it, ignoreCase = true) }) {
                durationText
            } else intentText
            val requiredTerms = ALL_ACTIVITY_TERMS.filter { term ->
                termsText.contains(term, ignoreCase = true) && excludedTerms.none { it.equals(term, ignoreCase = true) }
            }.map { ACTIVITY_SYNONYMS[it.lowercase(Locale.ROOT)] ?: it }.distinct()
            val rewardMessage = messages.asReversed().firstOrNull { REWARD.containsMatchIn(it) }
            val rewardsRequested = rewardMessage?.let { message ->
                val rewardMatch = REWARD.findAll(message).last()
                val clauseStart = message.substring(0, rewardMatch.range.first).indexOfLast { it in "，,。；;！？!?" } + 1
                val clause = message.substring(clauseStart, rewardMatch.range.first)
                val negative = REWARD_INTENT_NEGATIVE.containsMatchIn(clause)
                val positiveBefore = REWARD_INTENT_POSITIVE.containsMatchIn(clause)
                val afterReward = message.substring(rewardMatch.range.last + 1)
                (positiveBefore || REWARD_AFTER_INTENT.containsMatchIn(afterReward)) && !negative
            } ?: false
            return PlanRequestConstraints(durations, rewardsRequested, requiredTerms, excludedTerms)
        }

        private fun parseDurations(message: String): List<Int> = DURATION.findAll(message).mapNotNull { match ->
            val token = match.groupValues[1]
            val unit = match.groupValues[2].lowercase(Locale.ROOT)
            if (token == "半") {
                if (unit in setOf("小时", "小時", "h")) 30 else null
            } else {
                val amount = token.toIntOrNull() ?: parseChineseNumber(token) ?: return@mapNotNull null
                when (unit) {
                    "小时", "小時", "h" -> amount * 60
                    else -> amount
                }
            }
        }.toList()

        private fun parseChineseNumber(value: String): Int? {
            if (value == "半") return 0
            val normalized = value.removeSuffix("个")
            val digits = mapOf('零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
            if (normalized == "半") return 0
            if (!normalized.contains('十')) return normalized.fold(0) { total, char ->
                val digit = digits[char] ?: return null
                total * 10 + digit
            }.takeIf { it > 0 }
            val (tens, ones) = normalized.split('十', limit = 2)
            val tenValue = if (tens.isEmpty()) 1 else digits[tens.singleOrNull()] ?: return null
            val oneValue = if (ones.isEmpty()) 0 else digits[ones.singleOrNull()] ?: return null
            return tenValue * 10 + oneValue
        }
    }
}
