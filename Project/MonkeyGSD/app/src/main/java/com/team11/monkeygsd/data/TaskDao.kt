package com.team11.monkeygsd.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueDate ASC")
    fun getAll(): Flow<List<Task>>

    /** Inserts [task] and returns its auto-generated id (used to schedule its reminder). */
    @Insert
    suspend fun insert(task: Task): Long

    /** Updates [task] by id without inserting a new row if that id no longer exists. */
    @Update
    suspend fun update(task: Task): Int

    /** Deletes [task] (matched by id). Returns the number of rows removed: 1, or 0 if it no longer exists. */
    @Delete
    suspend fun delete(task: Task): Int
}
