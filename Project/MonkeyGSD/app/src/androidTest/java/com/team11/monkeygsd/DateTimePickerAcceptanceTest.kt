package com.team11.monkeygsd

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/**
 * Independent acceptance tests for the "Add date and time pickers" issue (FR2, FR4).
 * Written from the issue's acceptance criteria, through the real Add/Edit dialogs and
 * verified against the Room database.
 *
 * There is deliberately no test that rejects a due date before the start date: the team
 * allows it (product owner decision in !18), so the "invalid date combinations" criterion
 * is not tested here.
 *
 * The pickers are driven by clicking a day in the calendar ("Next"), then confirming the
 * time ("OK"). The clock face is not driven; the time-of-day is kept from the field, so a
 * test that confirms without changes also proves the picker opened at the field's value.
 *
 * Run on a disposable emulator: tests clear the application's task data, and the
 * font-size/screen-size test temporarily changes the device's display settings (restored
 * in cleanUp). The charter does not record the "two agreed screen sizes", so [screens]
 * holds placeholders: update it when the team agrees on them.
 */
@RunWith(AndroidJUnit4::class)
class DateTimePickerAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val editButton = hasText("Edit", substring = false) and
        hasClickAction() and !hasAnyAncestor(isDialog())

    // Buttons shared by name with the task form ("Cancel"), told apart by their sibling.
    private val dateCancel = hasText("Cancel") and hasAnySibling(hasText("Next"))
    private val timeCancel = hasText("Cancel") and hasAnySibling(hasText("OK"))

    private val originalZone: TimeZone = TimeZone.getDefault()
    private var displayChanged = false
    private var originalFontScale: String? = null

    private data class Screen(val name: String, val size: String, val density: Int)

    private val screens = listOf(
        Screen("compact phone, 360x640 dp", "720x1280", 320),
        Screen("standard phone, 411x914 dp", "1080x2400", 420)
    )

    private companion object {
        const val START = "2030-01-01 09:00"
        const val DUE = "2030-01-12 17:00"
        const val KIRITIMATI = "Pacific/Kiritimati" // UTC+14
        const val PAGO_PAGO = "Pacific/Pago_Pago"   // UTC-11
    }

    private fun millisIn(zone: ZoneId, day: Int, hour: Int) =
        LocalDateTime.of(2030, 1, day, hour, 0)
            .atZone(zone).toInstant().toEpochMilli()

    private fun millis(day: Int, hour: Int) =
        millisIn(ZoneId.systemDefault(), day, hour)

    private fun task(description: String, dueDay: Int = 12) = Task(
        description = description,
        category = "School",
        startDate = millis(1, 9),
        dueDate = millis(dueDay, 17)
    )

    @After fun cleanUp() {
        scenario?.close()
        restoreScreen()
        TimeZone.setDefault(originalZone)
        db.clearAllTables()
    }

    // ---- setup helpers ----

    private fun launchEmpty() {
        db.clearAllTables()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
    }

    private fun launchWith(vararg tasks: Task) {
        db.clearAllTables()
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(editButton).fetchSemanticsNodes().size == tasks.size
        }
    }

    /** Changes the zone the app reads through ZoneId.systemDefault(); call before launching. */
    private fun useZone(id: String) = TimeZone.setDefault(TimeZone.getTimeZone(id))

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ).bufferedReader().use { it.readText() }

    private fun applyScreen(screen: Screen) {
        if (!displayChanged) {
            originalFontScale = shell("settings get system font_scale").trim()
            displayChanged = true
        }
        shell("wm size ${screen.size}")
        shell("wm density ${screen.density}")
        shell("settings put system font_scale 1.5")
    }

    private fun restoreScreen() {
        if (!displayChanged) return
        shell("wm size reset")
        shell("wm density reset")
        shell(
            if (originalFontScale == "null") "settings delete system font_scale"
            else "settings put system font_scale $originalFontScale"
        )
    }

    // ---- UI helpers ----

    private fun openAdd() {
        compose.onNodeWithText("Add task").performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
    }

    private fun openEdit() {
        compose.onNode(editButton).performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText("Edit task").assertIsDisplayed()
    }

    private fun change(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    }

    private fun assertField(label: String, expected: String) {
        compose.onNodeWithText(label).performScrollTo().assertTextContains(expected)
    }

    private fun openPicker(label: String) {
        compose.onNode(hasContentDescription("Pick ${label.lowercase()}"))
            .performScrollTo().performClick()
        compose.onNodeWithText("Next").assertIsDisplayed()
    }

    /**
     * Clicks a day in the open calendar. Day buttons are labelled with the full date
     * ("Sunday, January 20, 2030"), so this assumes the picker opened in January 2030,
     * where every test puts the field first.
     */
    private fun chooseDay(day: Int) {
        compose.onNode(hasText("January $day, 2030", substring = true) and hasClickAction()).performClick()
    }

    /** Picks [day] of January 2030 in the picker for [label], keeping the field's time of day. */
    private fun pick(label: String, day: Int) {
        openPicker(label)
        compose.onNode(dateCancel).assertIsDisplayed()
        chooseDay(day)
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Select time").assertIsDisplayed()
        compose.onNode(timeCancel).assertIsDisplayed()
        compose.onNodeWithText("OK").assertIsDisplayed().performClick()
        compose.onNodeWithText("Select time").assertDoesNotExist()
    }

    private fun confirmPickersWithoutChanging(label: String) {
        openPicker(label)
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("OK").performClick()
    }

    private fun submitAdd() = compose.onNodeWithText("Add", substring = false).performClick()

    private fun submitEdit() = compose.onNodeWithText("Save").performClick()

    private fun waitForStored(condition: (List<Task>) -> Boolean) =
        compose.waitUntil(10_000) { condition(storedTasks()) }

    // An independent connection verifies what actually reached the database.
    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(
            context, AppDatabase::class.java, "monkeygsd.db"
        ).build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    // ---- criterion: Add and Edit forms provide date and time selection ----

    @Test fun addFormOffersDateThenTimeSelectionForStartAndDueDates() {
        launchEmpty()
        openAdd()

        for (label in listOf("Start date", "Due date")) {
            openPicker(label)
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Select time").assertIsDisplayed()
            compose.onNode(timeCancel).performClick()
        }
        assertTrue(storedTasks().isEmpty())
    }

    @Test fun editFormOffersDateThenTimeSelectionForStartAndDueDates() {
        launchWith(task("Prepare presentation"))
        openEdit()

        for (label in listOf("Start date", "Due date")) {
            openPicker(label)
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Select time").assertIsDisplayed()
            compose.onNode(timeCancel).performClick()
        }
    }

    // ---- criterion: selected values are displayed clearly before saving ----

    @Test fun pickedValuesAreShownInTheFormBeforeAnythingIsSaved() {
        launchEmpty()
        openAdd()
        change("Description", "Picker task")
        change("Start date", START)
        change("Due date", DUE)

        pick("Start date", 5)
        pick("Due date", 20)

        assertField("Start date", "2030-01-05 09:00")
        assertField("Due date", "2030-01-20 17:00")
        compose.onNode(isDialog()).assertIsDisplayed()
        assertTrue("Nothing is saved until the form is submitted", storedTasks().isEmpty())
    }

    // ---- criterion: editing opens the controls with the existing values ----

    @Test fun editPickersOpenAtTheTasksExistingStartAndDueValues() {
        launchWith(task("Prepare presentation"))
        val before = storedTasks()
        openEdit()

        // Confirming both pickers untouched only reproduces the field if they opened on it.
        confirmPickersWithoutChanging("Start date")
        assertField("Start date", START)
        confirmPickersWithoutChanging("Due date")
        assertField("Due date", DUE)
        assertEquals(before, storedTasks())
    }

    // ---- criterion: saving preserves the selected date and time in the device's time zone ----

    private fun addPickedDatesInZone(zoneId: String) {
        useZone(zoneId)
        val zone = ZoneId.of(zoneId)
        launchEmpty()
        openAdd()
        change("Description", "Zone task")
        compose.pickCategory("School")
        change("Start date", START)
        change("Due date", DUE)
        pick("Start date", 5)
        pick("Due date", 20)
        submitAdd()
        waitForStored { it.size == 1 }

        val saved = storedTasks().single()
        assertEquals(millisIn(zone, 5, 9), saved.startDate)
        assertEquals(millisIn(zone, 20, 17), saved.dueDate)
    }

    // Extreme offsets either side of UTC: the calendar works in UTC, so a day could shift.
    @Test fun addedPickerValuesAreStoredInTheDeviceTimeZoneAheadOfUtc() =
        addPickedDatesInZone(KIRITIMATI)

    @Test fun addedPickerValuesAreStoredInTheDeviceTimeZoneBehindUtc() =
        addPickedDatesInZone(PAGO_PAGO)

    @Test fun editedPickerValuesAreStoredInTheDeviceTimeZoneAndOtherFieldsAreKept() {
        useZone(KIRITIMATI)
        val zone = ZoneId.of(KIRITIMATI)
        launchWith(task("Prepare presentation"))
        val original = storedTasks().single()
        openEdit()
        assertField("Due date", DUE)
        pick("Due date", 20)
        submitEdit()
        waitForStored { it.single().dueDate != original.dueDate }

        assertEquals(
            original.copy(dueDate = millisIn(zone, 20, 17)),
            storedTasks().single()
        )
    }

    // ---- criterion: cancelling a picker leaves the previous value unchanged ----

    @Test fun cancellingTheDatePickerKeepsTheFieldValue() {
        launchWith(task("Keep value"))
        openEdit()

        for ((label, value) in listOf("Start date" to START, "Due date" to DUE)) {
            openPicker(label)
            chooseDay(20) // choose, but do not confirm
            compose.onNode(dateCancel).performClick()
            compose.onNodeWithText("Next").assertDoesNotExist()
            assertField(label, value)
        }
    }

    @Test fun cancellingTheTimePickerDiscardsTheChosenDateToo() {
        launchWith(task("Keep value"))
        openEdit()

        for ((label, value) in listOf("Start date" to START, "Due date" to DUE)) {
            openPicker(label)
            chooseDay(20)
            compose.onNodeWithText("Next").performClick()
            compose.onNode(timeCancel).performClick()
            compose.onNodeWithText("Select time").assertDoesNotExist()
            assertField(label, value)
        }
    }

    // ---- criterion: cancelling the task form leaves the saved task unchanged ----

    @Test fun cancellingTheEditFormDiscardsPickedValuesAndKeepsTheSavedTask() {
        launchWith(task("Original task"))
        val before = storedTasks()
        openEdit()
        pick("Start date", 5)
        pick("Due date", 25)
        assertField("Due date", "2030-01-25 17:00")
        compose.onNodeWithText("Cancel").performClick()

        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Original task").assertIsDisplayed()
        assertEquals(before, storedTasks())

        openEdit()
        assertField("Start date", START)
        assertField("Due date", DUE)
    }

    @Test fun cancellingTheAddFormAfterPickingDatesSavesNothing() {
        launchEmpty()
        openAdd()
        change("Description", "Do not save")
        change("Due date", DUE)
        pick("Due date", 20)
        compose.onNodeWithText("Cancel").performClick()

        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Do not save").assertDoesNotExist()
        assertTrue(storedTasks().isEmpty())
    }

    // ---- criterion: usable on the two agreed screen sizes at 150% font size ----

    @Test fun pickersAndFormStayUsableAtLargeFontOnBothScreenSizes() {
        for (screen in screens) {
            scenario?.close()
            scenario = null
            applyScreen(screen)
            launchWith(task("Prepare presentation"))
            val message = "on ${screen.name}"
            openEdit()

            listOf("Description", "Category", "Start date", "Due date").forEach {
                compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
            }
            pick("Start date", 20)
            pick("Due date", 20)
            assertField("Start date", "2030-01-20 09:00")
            assertField("Due date", "2030-01-20 17:00")
            compose.onNodeWithText("Cancel").assertIsDisplayed()
            submitEdit()
            try {
                waitForStored { it.single().dueDate == millis(20, 17) }
            } catch (e: Throwable) {
                throw AssertionError("Edit did not save $message", e)
            }
            assertEquals(millis(20, 9), storedTasks().single().startDate)
        }
    }
}
