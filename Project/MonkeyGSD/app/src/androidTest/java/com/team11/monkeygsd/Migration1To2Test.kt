package com.team11.monkeygsd

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.MIGRATION_1_2
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks that a database left behind by version 1 of the app (no reminderDeltaMinutes
 * column) is upgraded without losing tasks. The version 1 file is built by hand because
 * the schema is not exported (exportSchema = false), so MigrationTestHelper is unavailable.
 * This exercises MIGRATION_1_2 itself; its registration in AppDatabase.getInstance is
 * not covered here.
 */
@RunWith(AndroidJUnit4::class)
class Migration1To2Test {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "migration-1-2-test.db"

    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
        createVersion1Database()
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    /** Creates the tasks table exactly as Room generated it for version 1, with two rows. */
    private fun createVersion1Database() {
        val db = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        try {
            db.execSQL(
                "CREATE TABLE tasks (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "description TEXT NOT NULL, category TEXT NOT NULL, " +
                    "startDate INTEGER NOT NULL, dueDate INTEGER NOT NULL, " +
                    "isFinished INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO tasks (description, category, startDate, dueDate, isFinished) " +
                    "VALUES ('old open', 'School', 111, 222, 0), ('old done', 'Work', 333, 444, 1)"
            )
            db.version = 1
        } finally {
            db.close()
        }
    }

    private fun openMigrated() =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2)
            .build()

    @Test
    fun existingTasksGetTheOneHourReminderTheyAlwaysHad() = runBlocking {
        val db = openMigrated()
        try {
            val result = db.taskDao().getAll().first()
            assertEquals(listOf(60, 60), result.map { it.reminderDeltaMinutes })
        } finally {
            db.close()
        }
    }

    @Test
    fun existingTasksKeepTheirOtherFields() = runBlocking {
        val db = openMigrated()
        try {
            // getAll() orders by due date, so "old open" (due 222) comes first.
            assertEquals(
                listOf(
                    Task(1, "old open", "School", 111L, 222L, isFinished = false, reminderDeltaMinutes = 60),
                    Task(2, "old done", "Work", 333L, 444L, isFinished = true, reminderDeltaMinutes = 60)
                ),
                db.taskDao().getAll().first()
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun migratedDatabaseStoresATaskWithACustomReminder() = runBlocking {
        val db = openMigrated()
        try {
            db.taskDao().insert(
                Task(description = "new", category = "School", startDate = 1L, dueDate = 555L, reminderDeltaMinutes = 15)
            )

            val saved = db.taskDao().getAll().first().single { it.description == "new" }
            assertEquals(15, saved.reminderDeltaMinutes)
        } finally {
            db.close()
        }
    }
}
