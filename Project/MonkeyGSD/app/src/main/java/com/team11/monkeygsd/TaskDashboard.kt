package com.team11.monkeygsd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

const val DASHBOARD_TAG = "taskDashboard"
const val DASHBOARD_COMPLETED_TAG = "dashboardCompleted"
const val DASHBOARD_OUTSTANDING_TAG = "dashboardOutstanding"

/**
 * A compact progress summary: "N completed" and "N outstanding".
 * It is small enough to sit on the header's app-name line, so it takes no
 * extra height and adds no scrolling of its own.
 */
@Composable
internal fun TaskDashboard(counts: TaskCounts, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.testTag(DASHBOARD_TAG),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "${counts.completed} completed",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(DASHBOARD_COMPLETED_TAG)
        )
        Text(
            "${counts.outstanding} outstanding",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(DASHBOARD_OUTSTANDING_TAG)
        )
    }
}
