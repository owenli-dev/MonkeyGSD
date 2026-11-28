package com.team11.monkeygsd

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Implementation-level checks for the dashboard composable on its own. */
@RunWith(AndroidJUnit4::class)
class TaskDashboardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsZeroAndZeroWhenThereAreNoTasks() {
        compose.setContent { TaskDashboard(TaskCounts(0, 0)) }

        compose.onNodeWithTag(DASHBOARD_COMPLETED_TAG).assertTextEquals("0 completed")
        compose.onNodeWithTag(DASHBOARD_OUTSTANDING_TAG).assertTextEquals("0 outstanding")
    }

    @Test
    fun showsTheGivenCounts() {
        compose.setContent { TaskDashboard(TaskCounts(completed = 4, outstanding = 7)) }

        compose.onNodeWithTag(DASHBOARD_TAG).assertIsDisplayed()
        compose.onNodeWithTag(DASHBOARD_COMPLETED_TAG).assertTextEquals("4 completed")
        compose.onNodeWithTag(DASHBOARD_OUTSTANDING_TAG).assertTextEquals("7 outstanding")
    }
}
