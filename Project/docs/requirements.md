# Requirements — Team 11

This scope follows the repository's web To-Do option and six backend operations.
The separate Lab 5 handbook is not included; check additional course criteria
against it before submission.

## User stories and acceptance criteria

| ID | As a task owner, I want… | Acceptance criteria |
|---|---|---|
| R1 | to add tasks so I can track work | Unique name, type, start, due, and optional completion persist. Duplicate names show an error without overwriting data. |
| R2 | to update tasks so details stay accurate | Edit type and dates; names remain fixed as the primary key. Complete records current time; clearing Completed reopens a task. |
| R3 | to delete obsolete work | Confirmation precedes POST deletion. GET and Cancel leave data intact. |
| R4 | to see the next task so I can prioritize | Earliest due unfinished task, including overdue work, or an empty message. |
| R5 | to see today's tasks so I can plan today | Only unfinished tasks due on the server's current calendar date. |
| R6 | to see tomorrow's tasks so I can plan ahead | Only unfinished tasks due on the next calendar date. |
| R7 | to see all tasks so I can find future and completed work | All tasks sorted by due date, with edit/delete actions. |

## Domain model

One shared list contains zero or more Tasks. There are no user accounts.

| Attribute | Storage | Meaning |
|---|---|---|
| item | VARCHAR(255), primary key | Unique immutable name |
| type | VARCHAR(255) | Free-text category |
| started | DATETIME | Local start time |
| due | DATETIME | Local due time |
| done | Nullable DATETIME | Completion time; NULL means unfinished |

The web form requires nonblank names/types and valid start/due times. MySQL
DATETIME years start at 1000. Completion is optional. Dates have no timezone
offset. The backend permits arbitrary date order; the UI preserves that behavior.
Existing NULL dates display as a dash.

## Use cases

The actor uses a shared list. A reachable initialized database is the precondition.

- Create: open Add, enter details, Save, return to All with confirmation. Invalid
  input or duplicate names retain entered values and show errors without writing.
- Update/complete/reopen: open Edit and Save, or Mark complete. Changes persist;
  a missing task returns 404. Repeated completion preserves its original time.
- Delete: open confirmation, confirm, return to All. Cancel keeps the task; a
  missing task returns 404.
- Plan: choose All, Today, Tomorrow, or Next. Matching tasks or an empty message
  appear. Completed work appears only in All.
- Database outage: return a 503 page without raw connection details. Retry after
  configuration/service recovery.

## Quality requirements

- Close database connections after every request, including failures.
- Mutations require POST and a session CSRF token; escape user text in HTML and
  use parameterized SQL for lookups.
- Keep credentials and the Flask signing key outside tracked files. Preserve the
  backend's CA-based TLS connection.
- Label fields and use keyboard accessible native controls. Tables scroll on
  narrow screens. No JavaScript, CDN, or asset compilation is required.
- Target: load 100 tasks within one second on the demo machine with a healthy
  database. Live measurement is required before claiming this target is met.

Accounts, reminders, recurring tasks, renaming, timezone conversion, public
hosting, and private per-user lists are outside this implementation's scope.
