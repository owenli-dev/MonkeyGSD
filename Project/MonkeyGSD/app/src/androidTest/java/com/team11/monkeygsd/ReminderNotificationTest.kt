package com.team11.monkeygsd

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ReminderNotificationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(NotificationManager::class.java)

    private val due2030 = LocalDateTime.of(2030, 1, 10, 17, 0)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        // Android 13+ needs this permission, otherwise the worker (correctly) stays silent.
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        manager.cancelAll()
    }

    @After
    fun tearDown() = manager.cancelAll()

    private fun runWorker(id: Int?, description: String?, due: Long?): ListenableWorker.Result {
        val data = Data.Builder().apply {
            id?.let { putInt(ReminderWorker.KEY_TASK_ID, it) }
            description?.let { putString(ReminderWorker.KEY_DESCRIPTION, it) }
            due?.let { putLong(ReminderWorker.KEY_DUE_DATE, it) }
        }.build()
        val worker = TestListenableWorkerBuilder
            .from(context, ReminderWorker::class.java)
            .setInputData(data)
            .build()
        return worker.startWork().get()
    }

    private fun waitForNotifications(count: Int) {
        val end = System.currentTimeMillis() + 3_000
        while (manager.activeNotifications.size != count && System.currentTimeMillis() < end) {
            Thread.sleep(100)
        }
    }

    private fun settle() = Thread.sleep(700)

    @Test
    fun futureTaskPostsNotificationWithTitleAndDueDate() {
        val result = runWorker(1, "Prepare demo", due2030)

        assertEquals(ListenableWorker.Result.success(), result)
        waitForNotifications(1)
        val posted = manager.activeNotifications.single()
        assertEquals(1, posted.id)
        val extras = posted.notification.extras
        assertEquals("Task due soon: Prepare demo", extras.getString("android.title"))
        val text = extras.getCharSequence("android.text").toString()
        assertTrue("Text was: $text", text.startsWith("Due Jan 10, 2030 5:00"))
        assertNotNull(posted.notification.contentIntent)
    }

    @Test
    fun taskPastItsDeadlinePostsNothing() {
        val result = runWorker(1, "Too late", System.currentTimeMillis() - 60_000L)

        assertEquals(ListenableWorker.Result.success(), result)
        settle()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun missingTaskIdFailsAndPostsNothing() {
        assertEquals(ListenableWorker.Result.failure(), runWorker(null, "No id", due2030))
        settle()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun missingDescriptionFailsAndPostsNothing() {
        assertEquals(ListenableWorker.Result.failure(), runWorker(1, null, due2030))
        settle()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun missingDueDateFailsAndPostsNothing() {
        assertEquals(ListenableWorker.Result.failure(), runWorker(1, "No date", null))
        settle()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun twoDifferentTasksGetTwoNotifications() {
        runWorker(1, "First", due2030)
        runWorker(2, "Second", due2030)

        waitForNotifications(2)
        assertEquals(2, manager.activeNotifications.size)
    }

    @Test
    fun sameTaskNotifiedTwiceStillShowsOneNotification() {
        runWorker(1, "Prepare demo", due2030)
        runWorker(1, "Prepare demo", due2030)

        settle()
        assertEquals(1, manager.activeNotifications.size)
    }
}