package com.evolo.app.domain.review

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

object ReviewResponseParser {
    private val json = Json { isLenient = false }

    fun parse(raw: String): ProposedReview {
        val root = json.parseToJsonElement(raw).jsonObject
        val items = (root["adjustments"] as? JsonArray) ?: error("Missing adjustments")
        require(items.size <= 5)
        return ProposedReview(
            summary = root.requiredString("summary"),
            adjustments = items.map { element ->
                val value = element.jsonObject
                ProposedAdjustment(
                    taskId = value.requiredLong("taskId"),
                    action = value.requiredString("action"),
                    newValue = value.requiredInt("newValue"),
                    reason = value.requiredString("reason"),
                )
            },
            encouragement = root.requiredString("encouragement"),
        )
    }

    private fun JsonObject.requiredString(key: String): String {
        val value = this[key] as? JsonPrimitive ?: error("Missing $key")
        require(value.isString && value.content.isNotBlank())
        return value.content
    }

    private fun JsonObject.requiredInt(key: String): Int = requiredLong(key).also { require(it in Int.MIN_VALUE..Int.MAX_VALUE) }.toInt()

    private fun JsonObject.requiredLong(key: String): Long {
        val value = this[key] as? JsonPrimitive ?: error("Missing $key")
        require(!value.isString)
        return value.longOrNull ?: error("Invalid $key")
    }
}
