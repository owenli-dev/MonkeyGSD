package com.team11.monkeygsd

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * Short button text so it fits beside the Today/Tomorrow chips:
 * "Category" when nothing is selected, the name when one is, "N categories" for several.
 */
fun categoryFilterLabel(selected: Collection<String>): String {
    val picked = TASK_CATEGORIES.filter { it in selected }
    return when (picked.size) {
        0 -> "Category"
        1 -> picked.single()
        else -> "${picked.size} categories"
    }
}

/**
 * Category filter as a single button that opens a menu with a checkbox per
 * category. Ticking toggles that category; the menu stays open so several can
 * be picked, and closes when tapping outside. Takes one line of the header and
 * adds no scrollable area.
 */
@Composable
internal fun CategoryFilterDropdown(
    selected: List<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag(CATEGORY_FILTERS_TAG)
        ) {
            Text("${categoryFilterLabel(selected)} ${if (expanded) "▲" else "▼"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TASK_CATEGORIES.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    leadingIcon = {
                        Checkbox(checked = category in selected, onCheckedChange = null)
                    },
                    onClick = { onToggle(category) },
                    modifier = Modifier.testTag(categoryFilterOptionTag(category))
                )
            }
        }
    }
}

internal fun categoryFilterOptionTag(category: String) = "categoryFilterOption:$category"
