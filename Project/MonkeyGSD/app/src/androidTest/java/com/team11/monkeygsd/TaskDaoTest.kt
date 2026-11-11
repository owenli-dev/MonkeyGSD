package com.team11.monkeygsd

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDaoTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase

    private fun task(desc: String, due: Long, finished: Boolean = false) =
        Task(description = desc, category = "School", startDate = 0L, dueDate = due, isFinished = finished)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun emptyDatabaseReturnsEmptyList() = runBlocking {
        assertTrue(db.taskDao().getAll().first().isEmpty())
    }

    @Test
    fun getAllReturnsFinishedAndUnfinishedTasks() = runBlocking {
        val dao = db.taskDao()
        dao.insert(task("unfinished", 2000L, false))
        dao.insert(task("finished", 1000L, true))

        val result = dao.getAll().first()

        assertEquals(2, result.size)
        assertEquals("finished", result[0].description)   // earlier due date first
        assertTrue(result[0].isFinished)
        assertEquals("unfinished", result[1].description)
    }

    @Test
    fun duplicateDescriptionsAreStoredAsSeparateTasks() = runBlocking {
        val dao = db.taskDao()
        dao.insert(task("same", 1000L))
        dao.insert(task("same", 1000L))

        val result = dao.getAll().first()

        assertEquals(2, result.size)
    }

    @Test
    fun insertedTaskKeepsAllFields() = runBlocking {
        val dao = db.taskDao()
        dao.insert(
            Task(
                description = "write report",
                category = "Work",
                startDate = 111L,
                dueDate = 222L,
                isFinished = true
            )
        )

        val saved = dao.getAll().first().single()

        assertEquals("write report", saved.description)
        assertEquals("Work", saved.category)
        assertEquals(111L, saved.startDate)
        assertEquals(222L, saved.dueDate)
        assertTrue(saved.isFinished)
    }

    @Test
    fun tasksSurviveClosingAndReopeningDatabase() = runBlocking {
        val name = "persistence-test.db"
        context.deleteDatabase(name)

        val first = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        repeat(100) { first.taskDao().insert(task("task $it", it.toLong())) }
        first.close()

        val second = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val result = second.taskDao().getAll().first()
        second.close()
        context.deleteDatabase(name)

        assertEquals(100, result.size)
    }

    @Test
    fun deleteRemovesOnlyThatTask() = runBlocking {
        val dao = db.taskDao()
        dao.insert(task("keep", 1000L))
        dao.insert(task("remove", 2000L))
        val toRemove = dao.getAll().first().single { it.description == "remove" }

        assertEquals(1, dao.delete(toRemove))

        val result = dao.getAll().first()
        assertEquals(listOf("keep"), result.map { it.description })
    }

    @Test
    fun deletingTheLastTaskLeavesAnEmptyList() = runBlocking {
        val dao = db.taskDao()
        dao.insert(task("only", 1000L))

        dao.delete(dao.getAll().first().single())

        assertTrue(dao.getAll().first().isEmpty())
    }

    @Test
    fun deletingAMissingTaskChangesNothing() = runBlocking {
        val dao = db.taskDao()
        dao.insert(task("keep", 1000L))

        assertEquals(0, dao.delete(task("never inserted", 1000L).copy(id = 999)))
        assertEquals(1, dao.getAll().first().size)
    }
}
