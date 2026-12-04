package com.evolo.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ReviewWithAdjustments(
    @androidx.room.Embedded val review: WeeklyReviewEntity,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "reviewId")
    val adjustments: List<ReviewAdjustmentEntity>,
)

@Dao
interface ReviewDao {
    @Query("SELECT * FROM weekly_reviews WHERE weekStartEpochDay = :weekStartEpochDay LIMIT 1")
    suspend fun getForWeek(weekStartEpochDay: Long): WeeklyReviewEntity?

    @Query("SELECT * FROM weekly_reviews WHERE id = :reviewId LIMIT 1")
    suspend fun getById(reviewId: Long): WeeklyReviewEntity?

    @androidx.room.Transaction
    @Query("SELECT * FROM weekly_reviews WHERE id = :reviewId LIMIT 1")
    fun observeWithAdjustments(reviewId: Long): Flow<ReviewWithAdjustments?>

    @Query("SELECT * FROM weekly_reviews ORDER BY weekStartEpochDay")
    suspend fun getAllReviews(): List<WeeklyReviewEntity>

    @Query("SELECT * FROM review_adjustments ORDER BY id")
    suspend fun getAllAdjustments(): List<ReviewAdjustmentEntity>

    @Query("SELECT * FROM review_adjustments WHERE reviewId = :reviewId ORDER BY id")
    suspend fun getAdjustments(reviewId: Long): List<ReviewAdjustmentEntity>

    @Query("SELECT * FROM review_adjustments WHERE id = :adjustmentId LIMIT 1")
    suspend fun getAdjustment(adjustmentId: Long): ReviewAdjustmentEntity?

    @Insert
    suspend fun insertReview(review: WeeklyReviewEntity): Long

    @Insert
    suspend fun insertAdjustments(adjustments: List<ReviewAdjustmentEntity>)

    @Update
    suspend fun updateReview(review: WeeklyReviewEntity)

    @Update
    suspend fun updateAdjustment(adjustment: ReviewAdjustmentEntity)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertReviews(reviews: List<WeeklyReviewEntity>)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAllAdjustments(adjustments: List<ReviewAdjustmentEntity>)

    @Query("DELETE FROM review_adjustments")
    suspend fun deleteAllAdjustments()

    @Query("DELETE FROM weekly_reviews")
    suspend fun deleteAllReviews()
}
