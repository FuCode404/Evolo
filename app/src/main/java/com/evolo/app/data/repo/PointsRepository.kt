package com.evolo.app.data.repo

import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.PointsLedgerEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class PointsRepository @Inject constructor(
    private val pointsLedgerDao: PointsLedgerDao,
) {
    val balance: Flow<Int> = pointsLedgerDao.observeBalance()

    fun observeRecent(limit: Int = 20): Flow<List<PointsLedgerEntity>> =
        pointsLedgerDao.observeRecent(limit)
}
