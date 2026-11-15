package com.team11.monkeygsd

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.team11.monkeygsd.data.Task
import java.util.concurrent.TimeUnit

/**
 * Keeps exactly zero or one pending reminder per task. Every task mutation must
 * call [sync] (add, update, complete, reopen) or [cancel] (delete). The reminder
 * is WorkManager unique work named `reminder-<taskId>`, so scheduling again
 * with REPLACE swaps the old reminder instead of adding a duplicate.
 */
class ReminderScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    /**
     * Makes the pending reminder match [task]: (re)schedules it at the time given
     * by [reminderTimeFor], or cancels it when the task should have none
     * (finished, or its reminder time has already passed).
     */
    fun sync(task: Task, now: Long = System.currentTimeMillis()) {
        val reminderTime = reminderTimeFor(task, now)

        if (reminderTime == null) {
            cancel(task.id)
            return
        }

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(reminderTime - now, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_TASK_ID to task.id,

                    // WorkManager rejects input data over 10 KB and descriptions have
                    // no length limit, so cut it; a notification title is cut off anyway.
                    ReminderWorker.KEY_DESCRIPTION to task.description.take(MAX_DESCRIPTION_CHARS),
                    ReminderWorker.KEY_DUE_DATE to task.dueDate
                )
            )
            .build()

        workManager.enqueueUniqueWork(workName(task.id), ExistingWorkPolicy.REPLACE, request)
    }

    /** Cancels the pending reminder for [taskId], if any. */
    fun cancel(taskId: Int) {
        workManager.cancelUniqueWork(workName(taskId))
    }

    private fun workName(taskId: Int) = "reminder-$taskId"

    private companion object {
        const val MAX_DESCRIPTION_CHARS = 200
    }
}
