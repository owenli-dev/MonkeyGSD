package com.team11.monkeygsd

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ReminderSchedulingTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val workManager get() = WorkManager.getInstance(context)
    private val scheduler = ReminderScheduler(context)
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    private val hour = 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    private val rowDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val confirmDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and hasAnyAncestor(isDialog())

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        workManager.cancelAllWork().result.get()
        workManager.pruneWork().result.get()
        db.clearAllTables()
    }

    @After
    fun tearDown() {
        scenario?.close()
        workManager.cancelAllWork().result.get()
        db.clearAllTables()
    }

    private fun task(id: Int, due: Long, finished: Boolean = false) = Task(
        id = id,
        description = "Reminder task $id",
        category = "School",
        startDate = 0L,
        dueDate = due,
        isFinished = finished
    )

    private fun pending(id: Int): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork("reminder-$id").get()
            .filter { it.state == WorkInfo.State.ENQUEUED }

    private fun assertFiresAround(expected: Long, id: Int = 1) {
        val actual = pending(id).single().nextScheduleTimeMillis
        assertTrue("Expected ~$expected but was $actual", abs(actual - expected) < 5_000)
    }

    @Test
    fun unfinishedTaskDueInFiveHoursGetsExactlyOneReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        assertEquals(1, pending(1).size)
    }

    @Test
    fun reminderFiresOneHourBeforeTheDeadline() {
        scheduler.sync(task(1, now + 5 * hour), now)
        assertFiresAround(now + 4 * hour)
    }

    @Test
    fun finishedTaskGetsNoReminder() {
        scheduler.sync(task(1, now + 5 * hour, finished = true), now)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun taskDueInUnderAnHourGetsNoReminder() {
        scheduler.sync(task(1, now + hour / 2), now)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun overdueTaskGetsNoReminder() {
        scheduler.sync(task(1, now - 2 * hour), now)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun schedulingTheSameTaskTwiceKeepsOneReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.sync(task(1, now + 5 * hour), now)
        assertEquals(1, pending(1).size)
    }

    @Test
    fun changingTheDeadlineMovesTheReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.sync(task(1, now + 8 * hour), now)
        assertEquals(1, pending(1).size)
        assertFiresAround(now + 7 * hour)
    }

    @Test
    fun movingTheDeadlineIntoTheLastHourRemovesTheReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.sync(task(1, now + hour / 2), now)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun finishingATaskRemovesItsReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.sync(task(1, now + 5 * hour, finished = true), now)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun reopeningAFinishedTaskRestoresItsReminder() {
        scheduler.sync(task(1, now + 5 * hour, finished = true), now)
        assertEquals(0, pending(1).size)
        scheduler.sync(task(1, now + 5 * hour), now)
        assertEquals(1, pending(1).size)
    }

    @Test
    fun cancelRemovesTheReminder() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.cancel(1)
        assertEquals(0, pending(1).size)
    }

    @Test
    fun cancellingOneTaskLeavesOtherRemindersAlone() {
        scheduler.sync(task(1, now + 5 * hour), now)
        scheduler.sync(task(2, now + 6 * hour), now)
        scheduler.cancel(1)
        assertEquals(0, pending(1).size)
        assertEquals(1, pending(2).size)
    }

    @Test
    fun deletingATaskInTheAppRemovesItsReminder() {
        runBlocking { db.taskDao().insert(task(0, now + 5 * hour).copy(description = "Delete me")) }
        val saved = runBlocking { db.taskDao().getAll().first().single() }
        scheduler.sync(saved, now)
        assertEquals(1, pending(saved.id).size)

        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) {
            compose.onAllNodes(rowDeleteButton).fetchSemanticsNodes().size == 1
        }
        compose.onAllNodes(rowDeleteButton)[0].performClick()
        compose.onNode(confirmDeleteButton).performClick()

        compose.waitUntil(5_000) { pending(saved.id).isEmpty() }
        assertEquals(0, pending(saved.id).size)
    }
}