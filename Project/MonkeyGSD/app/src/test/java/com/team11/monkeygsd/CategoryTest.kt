package com.team11.monkeygsd

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryTest {
    @Test
    fun theFixedListHasTheFiveAgreedCategories() {
        assertEquals(listOf("School", "Work", "Personal", "Health", "Other"), TASK_CATEGORIES)
    }

    @Test
    fun newTasksDefaultToOther() {
        assertEquals("Other", DEFAULT_CATEGORY)
        assertEquals(true, DEFAULT_CATEGORY in TASK_CATEGORIES)
    }

    @Test
    fun everyListedCategoryIsShownAsItself() {
        TASK_CATEGORIES.forEach { assertEquals(it, displayCategory(it)) }
    }

    @Test
    fun differentCapitalisationMapsToTheListedCategory() {
        assertEquals("School", displayCategory("school"))
        assertEquals("School", displayCategory("SCHOOL"))
        assertEquals("Work", displayCategory("wOrK"))
    }

    @Test
    fun surroundingSpacesAreIgnored() {
        assertEquals("Health", displayCategory("  health "))
    }

    @Test
    fun unknownFreeTextIsShownAsOther() {
        assertEquals("Other", displayCategory("Physics"))
        assertEquals("Other", displayCategory("Groceries"))
        assertEquals("Other", displayCategory("Schoolwork"))
    }

    @Test
    fun blankCategoryIsShownAsOther() {
        assertEquals("Other", displayCategory(""))
        assertEquals("Other", displayCategory("   "))
    }
}
