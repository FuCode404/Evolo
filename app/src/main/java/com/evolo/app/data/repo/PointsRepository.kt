package com.evolo.app.data.repo

import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.PointsLedgerEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class PointsRepository @Inject constructor(
    private val pointsLedgerDao: PointsLedgerDao,
) {
    val balance: Flow<Int> = pointsLedgerDao.observeBalance()

    fun observeDailyBonus(epochDay: Long): Flow<Int> = pointsLedgerDao.observeForDay(epochDay)
        .map { DailyBonusLedger.awardedPoints(it, epochDay) }

    fun observeRecent(limit: Int = 20): Flow<List<PointsLedgerEntity>> =
        pointsLedgerDao.observeRecent(limit)
}
