package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

sealed interface InterviewReply {
    data class Question(val text: String, val options: List<String>) : InterviewReply
    data class Plan(val value: ValidatedPlan) : InterviewReply
    data class Updates(val value: ValidatedTaskUpdates) : InterviewReply
}

object InterviewResponseParser {
    private val json = Json { isLenient = false }

    fun parse(raw: String, currentTasks: List<com.evolo.app.data.db.TaskEntity> = emptyList()): InterviewReply {
        val root = json.parseToJsonElement(raw).jsonObject
        return when (root.requiredString("type")) {
            "question" -> InterviewReply.Question(
                text = root.requiredString("text"),
                options = root.requiredArray("options").map { it.requiredString() }.also {
                    require(it.size in 2..4)
                },
            )
            "plan" -> InterviewReply.Plan(
                PlanValidator.validate(
                    ProposedPlan(
                        summary = root.requiredString("summary"),
                        tasks = root.requiredArray("tasks").map { it.toTask() },
                        rewards = root.requiredArray("rewards").map { it.toReward() },
                    ),
                ),
            )
            "updates" -> {
                val items = root.requiredArray("updates")
                InterviewReply.Updates(
                    TaskUpdateValidator.validate(
                        summary = root.requiredString("summary"),
                        updates = items.map { element ->
                            val update = element.jsonObject
                            ProposedTaskUpdate(
                                taskId = update.requiredLong("taskId"),
                                reminderTime = update.requiredString("reminderTime"),
                            )
                        },
                        currentTasks = currentTasks,
                    ),
                )
            }
            else -> error("Unknown AI response type")
        }
    }

    private fun JsonObject.requiredArray(name: String): JsonArray =
        (this[name] as? JsonArray) ?: error("Missing or invalid $name")

    private fun JsonObject.requiredString(name: String): String = this[name].requiredString()

    private fun JsonElement?.requiredString(): String {
        val primitive = this as? JsonPrimitive ?: error("Expected a string")
        require(primitive.isString)
        return primitive.content.also { require(it.isNotBlank()) }
    }

    private fun JsonElement.toTask(): ProposedTask {
        val value = jsonObject
        val scheduleType = when (value.requiredString("scheduleType")) {
            "DAILY" -> ScheduleType.DAILY
            "WEEKDAYS" -> ScheduleType.WEEKDAYS
            else -> error("Unknown schedule type")
        }
        return ProposedTask(
            title = value.requiredString("title"),
            note = value.requiredNullableString("note"),
            scheduleType = scheduleType,
            weekdays = value.requiredArray("weekdays").map { it.requiredInteger() }.toSet(),
            targetMinutes = value.requiredInteger("targetMinutes"),
            points = value.requiredInteger("points"),
            reminderTime = value.requiredNullableString("reminderTime"),
        )
    }

    private fun JsonElement.toReward(): ProposedReward {
        val value = jsonObject
        return ProposedReward(
            name = value.requiredString("name"),
            cost = value.requiredInteger("cost"),
        )
    }

    private fun JsonObject.requiredInteger(name: String): Int =
        (this[name] as? JsonPrimitive)?.let { primitive ->
            require(!primitive.isString)
            primitive.intOrNull
        } ?: error("Missing or invalid $name")

    private fun JsonObject.requiredLong(name: String): Long {
        val primitive = this[name] as? JsonPrimitive ?: error("Missing or invalid $name")
        require(!primitive.isString)
        return primitive.longOrNull ?: error("Missing or invalid $name")
    }

    private fun JsonObject.requiredNullableString(name: String): String? {
        require(containsKey(name))
        return this[name].optionalString()
    }

    private fun JsonElement.requiredInteger(): Int =
        (this as? JsonPrimitive)?.let { primitive ->
            require(!primitive.isString)
            primitive.intOrNull
        } ?: error("Expected an integer")

    private fun JsonElement?.optionalString(): String? = when (this) {
        null, JsonNull -> null
        else -> {
            val primitive = this as? JsonPrimitive ?: error("Expected a string or null")
            require(primitive.isString)
            primitive.content.takeIf(String::isNotBlank)
        }
    }
}
