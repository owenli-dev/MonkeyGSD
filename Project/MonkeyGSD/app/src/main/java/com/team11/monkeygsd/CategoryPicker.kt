package com.team11.monkeygsd

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A read-only "Category" field that opens a menu of [TASK_CATEGORIES].
 * [stored] is the task's raw category; it is shown through [displayCategory],
 * so an unknown value appears as "Other" until the user picks something.
 */
@Composable
internal fun CategoryPicker(
    stored: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = displayCategory(stored),
            onValueChange = {},
            readOnly = true,
            label = { Text("Category") },
            trailingIcon = { Text(if (expanded) "▲" else "▼") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        // A transparent layer over the field, so tapping anywhere on it opens the menu
        // (a read-only text field would otherwise just take focus).
        Box(
            Modifier
                .matchParentSize()
                .testTag(CATEGORY_FIELD_TAG)
                .semantics {
                    role = Role.DropdownList
                    contentDescription = "Choose category"
                }
                .clickable { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TASK_CATEGORIES.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    onClick = {
                        onPick(category)
                        expanded = false
                    },
                    modifier = Modifier.testTag(categoryOptionTag(category))
                )
            }
        }
    }
}
