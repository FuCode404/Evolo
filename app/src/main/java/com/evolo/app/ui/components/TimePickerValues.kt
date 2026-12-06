package com.evolo.app.ui.components

import java.util.Locale
import kotlin.math.abs

internal data class TimeWheelIndices(val hour: Int, val minute: Int)

internal object TimePickerValues {
    const val HourCount = 24
    const val MinuteCount = 12
    const val RepeatedHourCount = HourCount * 1_000
    private const val MiddleHourIndex = RepeatedHourCount / 2
    private val timePattern = Regex("^(\\d{1,2}):(\\d{2})$")

    fun fromTime(initial: String?): TimeWheelIndices {
        val groups = timePattern.matchEntire(initial.orEmpty().trim())?.groupValues
            ?: return TimeWheelIndices(8, 0)
        val hour = groups[1].toInt()
        val minute = groups[2].toInt()
        if (hour !in 0..23 || minute !in 0..59) return TimeWheelIndices(8, 0)
        return TimeWheelIndices(hour, ((minute + 2) / 5).coerceAtMost(MinuteCount - 1))
    }

    fun toTime(indices: TimeWheelIndices): String {
        require(indices.hour in 0 until HourCount && indices.minute in 0 until MinuteCount)
        return "%02d:%02d".format(Locale.ROOT, indices.hour, indices.minute * 5)
    }

    fun hourAt(index: Int): Int = Math.floorMod(index, HourCount)

    fun initialHourIndex(hour: Int): Int {
        require(hour in 0 until HourCount)
        return MiddleHourIndex + hour
    }

    fun nearestHourIndex(hour: Int, currentIndex: Int): Int {
        require(hour in 0 until HourCount)
        val cycle = currentIndex - hourAt(currentIndex)
        return listOf(cycle - HourCount + hour, cycle + hour, cycle + HourCount + hour)
            .filter { it in 0 until RepeatedHourCount }
            .minBy { abs(it - currentIndex) }
    }

    fun hourLabel(index: Int): String = "%02d".format(Locale.ROOT, hourAt(index))
    fun minuteLabel(index: Int): String = "%02d".format(Locale.ROOT, index * 5)
}
