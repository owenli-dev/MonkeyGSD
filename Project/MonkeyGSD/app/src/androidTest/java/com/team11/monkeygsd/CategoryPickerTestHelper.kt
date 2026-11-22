package com.team11.monkeygsd

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** Opens the task form's category picker and chooses [category] from the fixed list. */
fun ComposeTestRule.pickCategory(category: String) {
    onNodeWithTag(CATEGORY_FIELD_TAG).performScrollTo().performClick()
    waitForIdle()
    onNodeWithTag(categoryOptionTag(category)).performClick()
    waitForIdle()
}
