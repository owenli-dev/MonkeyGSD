package com.team11.monkeygsd

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Implementation-level checks for the reminder Hours/Minutes fields of the add and edit dialogs. */
@RunWith(AndroidJUnit4::class)
class ReminderDeltaFormTest {
    @get:Rule
    val compose = createComposeRule()

    // Uses the default reminder of 60 minutes, shown in the form as 1 hour 0 minutes.
    private val original = Task(
        id = 7, description = "Prepare demo", category = "School",
        startDate = 1_000L, dueDate = 2_000L
    )
    private var saved: Task? = null
    private var addedDelta: Int? = null
    private var dismissed = false

    private val minutesRangeError = "Minutes must be 0–59"
    private val atLeastOneMinuteError = "Reminder must be at least 1 minute"

    private fun showEdit(task: Task = original) {
        compose.setContent {
            EditTaskDialog(task, onDismiss = { dismissed = true }, onSave = { saved = it })
        }
    }

    private fun showAdd() {
        compose.setContent {
            AddTaskDialog(
                onDismiss = { dismissed = true },
                onAdd = { _, _, _, _, _, delta -> addedDelta = delta }
            )
        }
    }

    private fun enter(label: String, text: String) = compose.onNodeWithText(label)
        .performScrollTo().performTextReplacement(text)

    private fun enterReminder(hours: String, minutes: String) {
        enter("Hours", hours)
        enter("Minutes", minutes)
    }

    private fun save() = compose.onNodeWithText("Save").performClick()

    private fun hasError() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
    private fun hasNoError() = SemanticsMatcher.keyNotDefined(SemanticsProperties.Error)

    // Add dialog

    @Test
    fun addFormStartsWithAOneHourReminder() {
        showAdd()

        compose.onNodeWithText("Hours").performScrollTo().assertTextContains("1")
        compose.onNodeWithText("Minutes").performScrollTo().assertTextContains("0")
    }

    @Test
    fun addingWithoutTouchingTheReminderUsesOneHour() {
        showAdd()
        enter("Description", "Write essay")
        enter("Due date", "2030-01-21 17:02")
        compose.onNodeWithText("Add").performClick()

        assertEquals(60, addedDelta)
        assertTrue(dismissed)
    }

    @Test
    fun addingWithACustomReminderPassesItOn() {
        showAdd()
        enter("Description", "Write essay")
        enter("Due date", "2030-01-21 17:02")
        enterReminder("2", "15")
        compose.onNodeWithText("Add").performClick()

        assertEquals(135, addedDelta)
    }

    // Edit dialog

    @Test
    fun editFormShowsTheTasksReminderAsHoursAndMinutes() {
        showEdit(original.copy(reminderDeltaMinutes = 150))

        compose.onNodeWithText("Hours").performScrollTo().assertTextContains("2")
        compose.onNodeWithText("Minutes").performScrollTo().assertTextContains("30")
    }

    @Test
    fun savingWithoutTouchingTheReminderKeepsIt() {
        showEdit(original.copy(reminderDeltaMinutes = 150))
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 150), saved)
    }

    @Test
    fun savingCarriesTheChangedReminder() {
        showEdit()
        enterReminder("0", "45")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 45), saved)
        assertTrue(dismissed)
    }

    @Test
    fun oneMinuteReminderIsAccepted() {
        showEdit()
        enterReminder("0", "1")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 1), saved)
    }

    @Test
    fun blankHoursCountAsZero() {
        showEdit()
        enterReminder("", "30")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 30), saved)
    }

    @Test
    fun nonDigitCharactersAreDropped() {
        showEdit()
        enterReminder("0", "3x0")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 30), saved)
    }

    @Test
    fun hoursFieldAcceptsAtMostFourDigits() {
        showEdit()
        enterReminder("12345", "0")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 1234 * 60), saved)
    }

    @Test
    fun minutesAbove59AreRejected() {
        showEdit()
        enterReminder("1", "60")
        save()

        compose.onNodeWithText(minutesRangeError).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Minutes").assert(hasError())
        compose.onNodeWithText("Hours").assert(hasNoError())
        assertNull(saved)
        assertFalse(dismissed)
    }

    @Test
    fun zeroReminderIsRejected() {
        showEdit()
        enterReminder("0", "0")
        save()

        compose.onNodeWithText(atLeastOneMinuteError).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Hours").assert(hasError())
        compose.onNodeWithText("Minutes").assert(hasError())
        assertNull(saved)
        assertFalse(dismissed)
    }

    @Test
    fun bothFieldsBlankIsRejected() {
        showEdit()
        enterReminder("", "")
        save()

        compose.onNodeWithText(atLeastOneMinuteError).performScrollTo().assertIsDisplayed()
        assertNull(saved)
    }

    @Test
    fun reminderErrorsAreNotShownBeforeTheFirstSubmit() {
        showEdit()
        enterReminder("0", "99")

        compose.onNodeWithText(minutesRangeError).assertDoesNotExist()
        compose.onNodeWithText("Minutes").assert(hasNoError())
    }

    @Test
    fun rejectedReminderCanBeCorrected() {
        showEdit()
        enterReminder("0", "0")
        save()
        assertNull(saved)

        enter("Minutes", "5")
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 5), saved)
    }

    @Test
    fun reminderDraftSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            EditTaskDialog(original, onDismiss = { dismissed = true }, onSave = { saved = it })
        }
        enterReminder("3", "20")

        restoration.emulateSavedInstanceStateRestore()
        save()

        assertEquals(original.copy(reminderDeltaMinutes = 200), saved)
    }
}
