package com.team11.monkeygsd.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueDate ASC")
    fun getAll(): Flow<List<Task>>

    @Insert
    suspend fun insert(task: Task)
}