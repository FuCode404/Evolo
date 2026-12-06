package com.evolo.app.data.repo

import com.evolo.app.data.db.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskRestoreTest {
    @Test
    fun `restoring task clears archive marker and preserves its schedule data`() {
        val archived = TaskEntity(id = 4, title = "Read", archived = true, archivedAtEpochDay = 20, reminderTime = "09:30", createdAt = 1)

        assertEquals(archived.copy(archived = false, archivedAtEpochDay = null), TaskRepository.restoredTask(archived))
    }
}
