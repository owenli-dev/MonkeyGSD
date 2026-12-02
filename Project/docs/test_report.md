# Test Report — Team 11
 
**Authors:** Calo, Owen, Qixuan, Mehmet, Prisha
**Date:** November 29, 2026
**Environment:** Medium Phone emulator, API 37.0; Android Studio 2026.2.2; Kotlin 2.2.10. See `test_plan.md`.
 
## Summary
 
Fit to release as `v1.0` for the course demo. All 332 automated tests pass in two consecutive runs, and the five manual checks pass.
 
It is not fit for real users yet: FR10 (an error message and retry when saving or loading fails) is not implemented, and the app was tested on one emulator image only. 
 
## Results by category
 
| Level | Cases | Passed | Failed | Notes |
|---|---|---|---|---|
| Unit | 117 | 117 | 0 | JUnit 4, JVM. 1m 25s runtime |
| Integration | 80 | 80 | 0 | DAO, migration, WorkManager scheduling, notification worker, single-screen UI tests. |
| System | 135 | 135 | 0 | Compose UI tests through `MainActivity`, 12 `*AcceptanceTest` classes. 3m 41s runtime |
| **Total** | **332** | 332 | 0 | Two consecutive full runs, both green. |
 
Cases are `@Test` lines from `git grep -c "@Test"`, counted on 2026-11-28. Re-count if tests were added after that.
 
### Manual checks
 
These are the checks the test plan does not automate.
 
| Check (quality requirement) | Result | How it was measured |
|---|---|---|
| 50 task operations without a crash (quality 1) | Pass | 50 operations: 10 adds, 10 edits, 5 completes, 5 reopens, 10 filter or search actions, and 10 deletes without any crashes or error dialogs, ran by Owen on the Medium Phone, API 38.0, on 2026-11-29. |
| 150% font size, two screen sizes (quality 2) | Pass | Medium Phone (1080x2400) and Small Phone (720x1280), font at the largest setting. Checked All tasks, Add, Edit, Delete confirm, category menu, date and time pickers. No overlapping or clipped text. Tested by Owen, 2026-11-29. |
| 100 tasks shown within 2 s (quality 4) | Pass | 100 tasks inserted through the DAO. Time from tapping the app icon to the list showing, from a screen recording: 1.2 s, 1.4 s, 1.3 s. Slowest 1.4 s against the 2 s limit. Tested by Owen, 2026-11-29. |
| Build and launch from a fresh clone in 20 min (quality 3) | Pass | Owen cloned into a new folder and followed README.md only. Clone to running app: 14 min, mostly the first Gradle sync. Stuck once: the README didn't say to open the MonkeyGSD subfolder. Fixed in the README on 2026-11-29. |
| Notification permission denied: app works, no reminder, no crash | Pass | Fresh install, tapped "Don't allow" on the prompt. Added a task due in 1 h 2 min and used the app for 5 min. App worked normally, no notification appeared, no crash. Tested by Owen,, 2026-11-29. |
 
## Defects outstanding
 
| ID | Severity | Description | Why it is still open |
|---|---|---|---|
| 41 | Low | FR10 not implemented: when saving or loading tasks fails, the app shows no error message and offers no retry. | Not planned in any sprint; out of time. |
 
Release limits (from `test_plan.md`): none open at `severity::high` or `severity::medium`, at most three at `severity::low`.
 
## Coverage
 
Line coverage is 72% for the whole app from unit and instrumented tests together and 91% for the pure-logic files. Measured with Android Studio's *Run with Coverage* on 11-29-2026. The targets are 70% and 90% (see `test_plan.md`).

Both targets are met. Not measured: the manual checks above, and any code that does not exist yet (FR10).
 
## Smoke test
 
Run after every build. It tells you the app is fundamentally alive.
 
1. `.\gradlew.bat assembleDebug` succeeds.
2. `.\gradlew.bat testDebugUnitTest`: all 117 unit tests pass. [Measured time.]
3. `TaskDaoTest` on the emulator: 17 tests, including saving and reloading 100 tasks. [Measured time.]
4. By hand, 30 seconds: launch the app, add a task, close and reopen it, and see the task again.
## Regression suite
 
Run before shipping any change.
 
1. **Unit:** all 117 (`.\gradlew.bat testDebugUnitTest`).
2. **Instrumented:** all 215 except `ExampleInstrumentedTest`, which is the Android Studio template and checks nothing of ours (`.\gradlew.bat connectedDebugAndroidTest`). It includes the persistence, migration, reminder and system tests.
3. **Manual:** the five checks in the table above.
4. **For a change to one feature,** at least the unit tests and the feature's own classes in `test_plan.md`, then the full suite before merging. `AllTasksScreen` is shared by every screen, so a UI change needs the full instrumented run.
Full run time: [measure]. Commands and warnings are in `docs/h ow-to-run-tests.md`.
 
## Recommendation
 
The risks we accept are: no error handling for failed saves or loads (FR10, [#]), because saving is on-device and the demo does not exercise a full disk or a corrupt database; testing on one emulator image only, because the charter assumes the emulator is enough; and no automatic test runs (no CI), because the full suite is run by hand before the tag. We would not release to real users until FR10 exists and the app has been tried on a physical phone. [If a test fails or a defect above blocks release, replace this paragraph: list the issue numbers to fix and what we will rerun before deciding. Keep it to three to five sentences and consistent with the Summary.]
 