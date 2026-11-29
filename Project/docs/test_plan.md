# Test Plan — Team 11

**Authors:** Calo, Owen, Qixuan, Mehmet, Prisha.

**Date:** 2026-11-28.

## Introduction

This plan says how MonkeyGSD, our Android to-do app, is tested, and what the tests do not cover. It applies to `main` up to the `v1.0` tag.

The app stores tasks on the device (Room/SQLite). It lets users add, edit, delete, search and filter tasks, shows the next unfinished task, and sends a reminder notification before a task is due. The requirements are in `docs/requirements.md`.

The suite has **332 automated tests in 31 classes**: 117 unit, 80 integration, 135 system. (Counts are based on the number of `@Test` lines from `git grep -c "@Test"` on 2026-11-28.) Steps to run these tests are in `docs/how-to-run-tests.md`.

## Scope: what is covered

### Levels

| Level | What it tests | Where | Tests |
|---|---|---|---|
| Unit | Pure Kotlin logic in isolation, no Android, no database | `app/src/test` (JUnit 4, runs on the JVM) | 117 |
| Integration | One component against its real dependency: DAO on real SQLite, reminder scheduler on real WorkManager, worker on the real notification service, or one form or screen in Compose | `app/src/androidTest` (emulator) | 80 |
| System | The whole app: tasks seeded into Room, the real `MainActivity`, ViewModel and database, driven through the UI; saved data is checked through a separate database connection | `app/src/androidTest`, classes named `*AcceptanceTest` (emulator) | 135 |

The implementer writes the unit tests, and sometimes some integration tests, if necessary to establish their program's fundamental correctness (because sometimes their code is inherently tied to the larger system, such as scheduling reminder workers). The tester then writes independent integration and system tests from the issue's acceptance criteria, not from the code.

### Requirements traced to tests

| Requirement | Unit | Integration | System |
|---|---|---|---|
| FR1, quality 5: tasks persist; 100 tasks survive reopening | | `TaskDaoTest`, `Migration1To2Test` | `AllTasksAcceptanceTest` |
| FR2: add a task | `ParseDateTimeTest` | | `AddTaskAcceptanceTest` |
| FR4: edit a task, including due date | | `UpdateTaskIntegrationTest`, `EditTaskDialogTest` | `UpdateTaskAcceptanceTest` |
| FR5, FR6: next unfinished task; none remain | `NextTaskTest` | | `NextTaskAcceptanceTest` |
| FR7: delete a task | | `TaskDaoTest` | `DeleteTaskAcceptanceTest` |
| FR8, FR9: Today and Tomorrow views | `TaskDayFiltersTest` | `TaskDayFiltersScreenTest` | `TodayTomorrowAcceptanceTest` |
| Search by description | `TaskSearchTest` | | `SearchTasksAcceptanceTest` |
| Category picker and category filter | `CategoryTest`, `CategoryFilterTest` | `CategoryPickerFormTest` | `CategoryPickerAcceptanceTest`, `CategoryFilterAcceptanceTest` |
| Date and time pickers | `DateTimePickerTest`, `ParseDateTimeTest` | | `DateTimePickerAcceptanceTest` |
| Reminders: 1 h default, custom lead time, one reminder per task | `ReminderTimeTest`, `ReminderDeltaParseTest` | `ReminderSchedulingTest`, `ReminderNotificationTest`, `ReminderDeltaFormTest` | `CustomReminderAcceptanceTest` |
| UI redesign (hierarchy, consistency) | | | `UiRedesignAcceptanceTest` |
| Mini-dashboard of completed and outstanding tasks (#38) | [confirm which class covers it before merging this plan] | | |

`GrantNotificationPermissionRule` and `CategoryPickerTestHelper` are test helpers.

### Tested in isolation versus only end to end

- **In isolation:** Next-task selection, day filter, search, category filter, date parsing, reminder time and reminder-lead parsing. Each is a pure function.
- **Only end to end:** Screen layout, dialogs, the empty-state messages, and "filters never change saved tasks". These need the running screen.

## Scope: what is NOT covered, and why

| Not covered | Why |
|---|---|
| **FR10: error message and retry when saving or loading fails** | No merged MR implements it, so there is nothing to test. It is a known gap against the charter, listed in `test_report.md`. |
| **FR3: duplicate-description notice** | Withdrawn by the team. Duplicates are allowed, and the tests check that two tasks with the same description are handled by id (delete and filter tests). |
| **Quality 1: 50 operations without a crash** | Checked by hand with a written script, not automated. A Compose test that long is slow and flaky on an emulator. The result goes in `test_report.md`. |
| **Quality 2: 150% font size on two screen sizes** | Checked by hand on the emulator, because the tests do not change system font or screen size. |
| **Quality 4: 100 tasks displayed within 2 s** | Timed by hand (screen recording). Timing assertions on a shared emulator would fail for reasons unrelated to our code. Data volume (100 tasks) is automated in `TaskDaoTest`. |
| **Quality 3: set up in 20 minutes from a fresh clone** | A person has to do this. A teammate who did not prepare the release follows the README, with a timer. |
| **Real reminder delivery after the full delay** | The tests check the scheduled time and run the worker directly. Waiting an hour, and Android's battery management (Doze), are not reproducible on an emulator. |
| **Permission denied for notifications** | The tests grant the permission (`GrantNotificationPermissionRule`). The denied path and the system permission dialog are checked by hand. |
| **Midnight, daylight-saving and time-zone changes** | Day-based tests use the device's current date, so they can fail if run across local midnight. We avoid that by process (see Environment), not by test. |
| **Other devices** | Only one emulator image and API level. No physical phone, other Android versions (including the minimum supported one), tablets or foldables. The charter assumes the emulator is enough. |
| **Look of the launcher icon, colours and spacing** | Judged by eye in review. There are no screenshot tests. |
| **Screen readers (TalkBack) and other accessibility checks** | No time left in the project. Listed as a risk. |
| **Future database migrations** | Only the one migration that exists (1 to 2) is tested. |
| **Library code (Room, WorkManager, Compose)** | We test our use of the libraries, not the libraries. |
| **Automatic runs on every push** | There is no CI pipeline (GitLab shows Pipelines 0). Tests run by hand before each merge and before the tag. A regression can go unnoticed until someone runs the suite. |

Out of scope by the requirements, and so not tested: accounts, sharing, recurring tasks, subtasks and background sync.

## Pass and fail criteria

A release passes when all of these hold:

1. **All 332 automated tests pass**, in two full runs in a row (two runs catch flaky tests).
2. **Coverage targets are met**, measured with Android Studio's *Run with Coverage* (unit and instrumented tests together):
   - at least **90% line coverage** on the pure-logic files (next task, search, category filter, day filter, date and reminder parsing, reminder time);
   - at least **70% line coverage** on the whole app. UI code is covered mainly by system tests, so its threshold is lower.
   If a target is missed, we either add tests or record the uncovered lines and the reason in `test_report.md`.
3. **Open defects at release** (severity labels as on the issue board):
   - 0 with `severity::high`;
   - 0 with `severity::medium`;
   - at most 3 with `severity::low`, each linked in `test_report.md`.
   Any defect that loses or corrupts saved tasks is `high`.
4. **The manual checks above pass**: 50-operation script, 150% font size, 100-task display time, fresh-clone setup, and the denied-permission path.
A failing test blocks the merge. The tester pushes the failing test and says so in the MR, and the implementer fixes the code on the same branch. Nobody edits another member's test to make it pass without agreeing it in the MR.

## Entry and exit criteria

**Entry, per merge request:** the branch builds, the implementer's unit tests are pushed, and the issue has acceptance criteria. The tester then writes independent tests from those criteria.

**Exit, per merge request** (the definition of done in the charter): all relevant tests pass, and a teammate who neither implemented nor tested the work has reviewed and approved the final version.

**Entry, release testing:** every MR planned for `v1.0` is merged to `main`, and the emulator is freshly booted.

**Exit, release testing:** the pass criteria above are met, `test_report.md` records the results, and `main` is tagged `v1.0`.

## Environment

- **Emulator:** Medium Phone, API 37.0, in Android Studio 2026.2.2. Kotlin 2.2.10.
- **Frameworks:** JUnit 4 (unit); AndroidX Test, Compose UI Test and WorkManager testing (instrumented).
- **Use a disposable emulator.** System tests wipe the app's task database.
**How tests leave the world as they found it:**

| Test type | Handling |
|---|---|
| Unit | No database, nothing to clean up. |
| DAO tests | In-memory Room database, closed after each test. |
| Persistence tests | A named database file is created, closed, reopened and then deleted. |
| System tests | `clearAllTables()` before and after each test; the activity is closed after each test. |
| Reminder tests | WorkManager work and posted notifications are cancelled before and after each test. The notification permission is granted by `GrantNotificationPermissionRule`. |

**Process rules:**

- Do not run the day-based tests (Today, Tomorrow, search, category filter) near local midnight. They use the device's date.
- Do not run tests on an emulator that holds data you want to keep.
- Run the full suite from a clean checkout of `main` before tagging.