package com.evolo.app.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun scheduleTypeToString(value: ScheduleType): String = value.name

    @TypeConverter
    fun stringToScheduleType(value: String): ScheduleType = ScheduleType.valueOf(value)

    @TypeConverter
    fun checkInStatusToString(value: CheckInStatus): String = value.name

    @TypeConverter
    fun stringToCheckInStatus(value: String): CheckInStatus = CheckInStatus.valueOf(value)

    @TypeConverter
    fun ledgerReasonToString(value: LedgerReason): String = value.name

    @TypeConverter
    fun stringToLedgerReason(value: String): LedgerReason = LedgerReason.valueOf(value)

    @TypeConverter
    fun reviewStatusToString(value: ReviewStatus): String = value.name

    @TypeConverter
    fun stringToReviewStatus(value: String): ReviewStatus = ReviewStatus.valueOf(value)
}
