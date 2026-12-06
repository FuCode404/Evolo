package com.evolo.app.data.repo

import com.evolo.app.data.db.RewardEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RewardRestoreTest {
    @Test
    fun `restoring reward reactivates it and preserves its details`() {
        val inactive = RewardEntity(id = 8, name = "Book", cost = 40, active = false, createdAt = 1)

        assertEquals(inactive.copy(active = true), RewardRepository.restoredReward(inactive))
    }
}
