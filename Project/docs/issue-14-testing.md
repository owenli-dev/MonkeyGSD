# Issue 14 / MR 18 — add-task system testing

Tester: Qixuan Ding (`q2ding1`), with Codex assistance. Date: 10 November 2026.
Implementation under test: `435cc09a3db52b96caed0e5a572a6237460624ed` on
`issue-14-monkey-add`. Implementer: Calo Zheng. Assigned independent reviewer:
Mehmet Ozden Guler. Review/approval is still required after these test changes.

## Requirement and scope

[Issue 14](https://git.uwaterloo.ca/se101-fall2026/projects/project-team-11/-/work_items/14)
states: "As a to-do list user, I want to add a new task with a brief description,
a label/category, a start date, a due date, and a finished indicator, so that I
can keep track of work I need to do."

The issue's 10 November discussion explicitly allows duplicate descriptions;
that decision supersedes the older duplicate-rejection wording in charter FR3.
The MR also specifies rejection of blank descriptions and unparseable dates.
No new requirement is assumed for mandatory categories, due dates after start
dates, or future-only dates.

`AddTaskAcceptanceTest` drives the real `MainActivity` and Compose dialog,
through `TaskViewModel.addTask`, into the app's Room database. Tasks are entered
through the UI rather than seeded through the DAO. An independent database
connection verifies saved values, including start dates that are not displayed
on the all-tasks screen. Expected timestamps are calculated without using the
production date parser. Fixed January dates avoid daylight-saving transitions;
the expected timezone is the device's system timezone, matching the MR contract.

## Cases and expected results

| Case | Expected result |
|---|---|
| Open Add task | All five user-story fields are available; Finished defaults to unchecked; no premature validation error. |
| Add unfinished task | Dialog closes; task details/status appear; all five fields are saved correctly. |
| Add finished task | Finished status is shown and all five fields are saved correctly. |
| Empty description | Required-description message; dialog stays open; no task saved. |
| Whitespace-only description | Same rejection; whitespace cannot bypass validation. |
| Blank start date | Field exposes error semantics; no task saved. |
| Invalid start date, then correction | Invalid input is rejected; correcting only that field saves the original remaining details. |
| Blank due date | Field exposes error semantics; no task saved. |
| Nonexistent due date, then correction | 29 February 2030 is rejected; correcting it allows a valid save. |
| Cancel a filled form | Dialog closes without inserting or altering existing tasks. |
| Duplicate descriptions | Both tasks appear with separate IDs, categories, dates and completion statuses. |
| Reopen activity/database | Two UI-created tasks retain their IDs and all entered fields; finished/unfinished details remain visible. |

Pass criterion: all 12 cases pass without skipped cases, plus the existing Android
and JVM tests pass. A rejection must both expose an error and avoid saving a row;
successful insertion must preserve the actual user-supplied values, not just a count.

## Environment and cleanup

Local environment: Apple Silicon Mac, Android Studio Rabbit 2 Patch 1 bundled
Java 25, Gradle 9.6.0, AGP 9.5.1, Pixel 7 AVD `SE101_MR18_Tests`, API 37 Google
APIs ARM64 image. No extra dependencies or production-code changes were needed.

The tests clear the application's task table before and after every case. Run
them only on a disposable test emulator, never one holding tasks you want to keep.
Each independent database connection is closed after its assertions, and each
activity scenario is closed during cleanup. No external database is contacted.

From the `Project/MonkeyGSD` directory, with Java and the Android SDK configured,
start a disposable emulator and select its serial number explicitly:

```sh
ANDROID_SERIAL=emulator-5556 ./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest
```

To run only the new system tests:

```sh
ANDROID_SERIAL=emulator-5556 ./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.team11.monkeygsd.AddTaskAcceptanceTest
```

Reports are generated under `app/build/reports/androidTests/connected/debug/`
and `app/build/reports/tests/testDebugUnitTest/` and should not be committed.

## Results and recommendation

The local run completed successfully on 10 November 2026:

| Suite | Cases | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| New `AddTaskAcceptanceTest` | 12 | 12 | 0 | 0 |
| Existing `AllTasksAcceptanceTest` | 7 | 7 | 0 | 0 |
| Existing `TaskDaoTest` | 5 | 5 | 0 | 0 |
| Existing example instrumented test | 1 | 1 | 0 | 0 |
| Existing JVM `ParseDateTimeTest` | 9 | 9 | 0 | 0 |
| Total | 34 | 34 | 0 | 0 |

The app and test APKs compiled, and the full instrumented run finished with
`BUILD SUCCESSFUL` in 1 minute 46 seconds. Counts and absence of failures/skips
were checked against the generated XML reports. The first compilation exposed
two unnecessary test imports for member methods; removing those imports fixed
the test compilation. No production-code or dependency changes were made.

The tested add-task behavior satisfies the issue's user story and the MR's
documented validation and duplicate-description behavior. No blocking defect was
observed in these 12 system cases, and the existing regression tests also passed.
The test contribution is ready for Mehmet's independent review of the final MR
version. This is feature-level testing evidence, not a claim that all project
release requirements have been verified.

## Limits

Activity reopening and an independent database read establish this tested
persistence path; they do not simulate force-stopping the app process or rebooting
the device. These tests do not establish all release quality requirements, storage
failure recovery, accessibility across screen sizes/font scales, or every Android
version. Existing parser/DAO tests cover lower-level behavior; this suite adds the
user-facing integration and acceptance evidence requested in MR 18. Final product
acceptance and independent MR approval remain separate from the tester's results.

AI use (Qixuan): Used Codex to read the issue/MR and project requirements, draft
these system tests and testing notes, and execute the local build/test commands.
Codex checked the test assertions against the user story and inspected generated
reports; any fixes made during execution are described in the final results.
