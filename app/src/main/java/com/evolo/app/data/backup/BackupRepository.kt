package com.evolo.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import java.io.ByteArrayOutputStream
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.ReviewAdjustmentEntity
import com.evolo.app.data.db.ReviewDao
import com.evolo.app.data.db.WeeklyReviewEntity
import com.evolo.app.reminder.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: EvoloDatabase,
    private val reviewDao: ReviewDao,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val archive = BackupArchive(
            tasks = database.taskDao().getAll(),
            checkIns = database.checkInDao().getAll(),
            pointsLedger = database.pointsLedgerDao().getAll(),
            rewards = database.rewardDao().getAll(),
            redemptions = database.redemptionDao().getAll(),
            weeklyReviews = reviewDao.getAllReviews(),
            reviewAdjustments = reviewDao.getAllAdjustments(),
        )
        val json = BackupArchiveCodec.encode(archive)
        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
            ?: error("Cannot write backup file")
    }

    suspend fun importFrom(uri: Uri) = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read backup file")
        val text = input.use {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_BACKUP_BYTES) { "Backup file is too large" }
                output.write(buffer, 0, count)
            }
            output.toByteArray().toString(Charsets.UTF_8)
        }
        val archive = BackupArchiveCodec.decode(text)
        database.withTransaction {
            reviewDao.deleteAllAdjustments()
            reviewDao.deleteAllReviews()
            database.redemptionDao().deleteAll()
            database.checkInDao().deleteAll()
            database.pointsLedgerDao().deleteAll()
            database.taskDao().deleteAll()
            database.rewardDao().deleteAll()
            database.taskDao().insertAll(archive.tasks)
            database.rewardDao().insertAll(archive.rewards)
            database.checkInDao().insertAll(archive.checkIns)
            database.pointsLedgerDao().insertAll(archive.pointsLedger)
            database.redemptionDao().insertAll(archive.redemptions)
            reviewDao.insertReviews(archive.weeklyReviews)
            reviewDao.insertAllAdjustments(archive.reviewAdjustments)
        }
        runCatching { reminderScheduler.scheduleNext() }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
