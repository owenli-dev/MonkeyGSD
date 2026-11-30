# MonkeyGSD Requirements — Team 11

MonkeyGSD is a single-user Android app for students managing coursework and other deadlines. Students keep their tasks on one device and can use the task list offline.

In this document, "target emulator" refers to a Medium Phone, Android API 37.

## User stories

| As a student, I want to… | So that I can… | Acceptance criteria | GitLab |
|---|---|---|---|
| Add a task with a description, category, start time, deadline and reminder lead time | Record an assignment and decide when I need a prompt. | A task with all five fields saved appears in the task view immediately. Submitting a blank description keeps the form open and shows a field error. The saved task stores exactly the category, start, deadline and lead time the student entered. | #14, #27, #31, #32 |
| Reopen the app and see my finished and unfinished tasks in due-date order | Pick up where I left off and check what I have already done. | After closing and reopening the app, every task from the previous session is present. Tasks are listed in ascending due-time order. Finished tasks appear alongside unfinished ones. | #13 |
| See how many tasks are completed and how many are outstanding | Check my overall progress even when I am viewing a single day or category. | The header shows separate completed and outstanding counts. Adding a task increments outstanding by 1. Marking a task finished moves it from outstanding to completed immediately. The totals always reflect all saved tasks regardless of the active filter. | #38 |
| Edit a task, mark it finished or reopen it | Keep my list accurate when a deadline changes or an assignment needs more work. | Saving an edit updates only the selected task; all other tasks are unchanged. Marking a task finished changes its status immediately. Clearing the finished checkbox reopens it. Cancelling discards all edits. | #15 |
| Confirm which task I am deleting | Remove a cancelled assignment without accidentally deleting another one. | Selecting Delete shows the task's description in a confirmation dialog. Confirming removes exactly that task; cancelling leaves it intact. Tasks that share the same description are unaffected. | #16 |
| See which unfinished task is due first | Decide what to work on next, including anything already overdue. | Next up shows the unfinished task with the earliest due time, including overdue tasks. If all tasks are finished or the list is empty, Next up shows a "caught up" message. Next up updates immediately after any add, edit, complete or delete. | #17 |
| Select Today, Tomorrow or both | Plan the next two days around unfinished work. | Selecting Today shows only unfinished tasks due on the current calendar date. Selecting Tomorrow shows only unfinished tasks due on the next calendar date. Selecting both shows unfinished tasks due on either day. Finished tasks are excluded from both filters. | #18 |
| Search descriptions and filter by one or more categories | Find a particular assignment even when my list is long. | Searching "lab" matches "Lab report" and "Biology lab" (case-insensitive). Selecting two categories shows tasks in either category. Combining search, category and day filters shows only tasks that satisfy all active filters. No matches shows an explanation rather than a blank screen. | #26, #33 |
| Receive a reminder before an unfinished task is due | Leave enough time to act on the deadline. | A notification fires at due time minus lead time for each eligible unfinished task. Completing or deleting a task before its reminder time cancels the notification. If the calculated reminder time has already passed when the task is saved, no notification is scheduled. | #25, #31 |
| I want MonkeyGSD to have a recognizable logo and app icon | Easily identify it on my phone | The launcher displays the MonkeyGSD icon (not a default Android placeholder). The same icon appears on the splash or toolbar inside the app. | #24 |

## Domain model

One device holds zero or more tasks in a local Room database. Each task has one category value and zero or one pending reminder. Several tasks may share a category, description or deadline. All tasks, the filtered list and Next up are views of the same records.

| Task attribute | Meaning and rules |
|---|---|
| `id` | Automatically assigned integer that identifies one task throughout its lifetime. Editing and deletion use this ID. Two tasks named “Lab report” can be managed independently. |
| `description` | Text entered by the student. At least one non-whitespace character is required. |
| `category` | One of School, Work, Personal, Health or Other. New tasks default to Other. Older text values are matched ignoring case and surrounding spaces. Unrecognized values display and filter as Other. Editing a different field preserves the original stored category. |
| `startDate`, `dueDate` | Required instants stored in milliseconds since the Unix epoch. The form uses the device’s local date and time, to the minute. A new task defaults its start to the current time. A deadline earlier than the start is valid. |
| `isFinished` | Boolean, initially false unless the student marks the task finished. Finished tasks remain in All tasks. |
| `reminderDeltaMinutes` | Lead time before the deadline, stored in whole minutes. The default is 60 minutes, including for tasks upgraded from the earlier database version. |

A pending reminder belongs to one task ID. Its scheduled time is the task’s due time minus its lead time. For example, a task due at 17:00 with a 90-minute lead has a reminder scheduled for 15:30 if that time is still ahead.

## Use cases

The student is the primary actor in each case. Android also handles notification delivery in UC5.

### UC1 — Add a task

- **Goal and precondition.** The student has a task to record and the All tasks screen is open.
- **Main flow.** The student selects **Add task**, enters a description and due time, checks the start time, category, finished status and reminder, then selects **Add**. Dates can be typed as `yyyy-MM-dd HH:mm` or chosen with the date and time pickers.
- **Alternatives.** The student can accept the defaults, add an already-finished task or reuse an existing description. **Cancel** discards the draft.
- **Exceptions.** A blank description, an invalid or missing date, or an invalid reminder keeps the form open and shows a field error. Reminder hours accept 0–9999 and minutes accept 0–59. A blank component counts as zero and the total must be at least one minute.
- **Postcondition.** A successful add creates one task with a new ID. The list and Next up reflect it according to their selection rules, and UC5 determines whether to schedule a reminder.

### UC2 — Edit, complete or reopen a task

- **Goal and precondition.** A saved task needs an update and is visible in the list.
- **Main flow.** The student selects **Edit** on that task, changes a value in the prefilled form and selects **Save**. Checking **Finished** completes it. Clearing the checkbox reopens it.
- **Alternatives and exceptions.** **Cancel** discards all edits. The validation rules in UC1 also apply here. An invalid edit leaves the saved version intact. If the selected ID has already been deleted, saving cannot recreate it.
- **Postcondition.** Only the selected ID is updated. Changing its deadline can move it in the list. Changing its status can move it into or out of a day filter or Next up. The pending reminder reflects its new details.

### UC3 — Delete a task

- **Goal and precondition.** The student can see the saved task they intend to remove.
- **Main flow.** The student selects **Delete** on its row. The app displays the description and explains that deletion is permanent. The student confirms **Delete**.
- **Alternatives and exceptions.** Cancelling or dismissing the confirmation preserves the task and its reminder. Repeating a deletion for a missing ID leaves all other tasks intact.
- **Postcondition.** The selected task is removed from storage and its pending reminder is cancelled. Tasks with the same description remain. The list and Next up refresh.

### UC4 — Find work and choose the next task

- **Goal and precondition.** The student opens All tasks to plan their work. The list may be empty.
- **Main flow.** All tasks shows finished and unfinished records in ascending due-time order. Each row shows the description, deadline, category and status. **Next up** shows the description and deadline of the earliest-due unfinished task across the entire list, including overdue tasks. A tie goes to the lower task ID.
- **Progress summary.** The screen header counts every saved task once, as either **completed** or **outstanding**. Adding, completing, reopening or deleting a task updates the totals immediately. Both totals are zero when the list is empty and reflect the saved tasks when the app reopens.
- **Alternatives.** **Today** and **Tomorrow** select unfinished tasks due on those calendar dates in the device’s time zone. Selecting both includes either day. Selected categories also match any one of the choices. Search matches any part of the description, ignoring case and surrounding spaces. When day, category and search are combined, a task must satisfy each active filter. **Clear filters** restores the full list.
- **Exceptions.** With no saved tasks, the list shows an empty state. With saved tasks but no matches, it tells the student which search or filters yielded no results. When every task is finished or the database is empty, Next up tells the student they are caught up.
- **Postcondition.** Filters narrow the visible rows. The progress totals and Next up still use all saved tasks. Matching rows keep their due-time order, and filter selections survive screen recreation. Day results follow the device’s calendar at midnight and after a clock or time-zone change.

### UC5 — Receive a deadline reminder

- **Goal and precondition.** A saved task is unfinished and its reminder time is still in the future. Android notifications must be enabled for the student to see the alert.
- **Main flow.** Adding, editing or reopening an eligible task schedules one notification for its reminder time. The notification identifies the task and shows its deadline. Tapping it opens MonkeyGSD.
- **Alternatives.** Changing the deadline or lead time replaces the pending reminder. Completing or deleting the task cancels it.
- **Exceptions.** If the calculated reminder time is now or earlier, the app skips scheduling. If Android runs a reminder after the deadline or notification permission is denied, the alert is suppressed. The task remains usable.
- **Postcondition.** At most one reminder is pending per task. Receiving a reminder leaves completion status unchanged.

### UC6 — Recover from a storage failure (charter FR10)

- **Goal and precondition.** A student is opening the list or saving a change when local storage fails.
- **Main flow.** The app identifies the failed operation and lets the student retry without restarting. Once storage is available, a successful retry loads the saved list or applies the intended change once.
- **Alternatives and exceptions.** If storage is still unavailable, the error remains actionable. Retrying an add avoids duplicate records, and a failed save preserves unrelated tasks.
- **Postcondition.** After a successful retry, the list reflects the saved records and any requested change exactly once.

## Quality requirements

The following are release acceptance targets from the [project charter](charter.md).

| Quality | Acceptance criterion |
|---|---|
| Stability | Complete a scripted sequence of 50 task operations on the target Android emulator with zero crashes or unhandled errors. |
| Display adaptability | On each of the two agreed screen sizes, set system font size to 150%. Essential controls must remain readable and usable, with no overlapping or clipped text. |
| Reproducible setup | With the required tools installed, a teammate who did not prepare the release can follow the documented instructions and build and launch the app within 20 minutes. |
| Performance | With 100 saved tasks, display the list within two seconds of opening All tasks on the target emulator. |
| Reliable storage | Save 100 tasks, restart the application and compare all 100 records by ID. Task details, deadlines, reminder settings and completion status must match their saved values. |
