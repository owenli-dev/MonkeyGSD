# MonkeyGSD

An Android to-do list app that helps students beat procrastination by
organising and reminding them of their tasks. Built by Team 11.

## Requirements

- Android Studio (version: Rabbit 2)
- JDK 25 (the JDK bundled with Android Studio works)
- Android SDK Platform 37.0 for compilation (Gradle downloads missing build tools)
- An Android emulator (Pixel device image, API 37 used for local testing)
- About 8 GB RAM and 15 GB free disk space

## Build and run

1. Clone the repo:
   ```
   git clone <your GitLab repo URL>
   ```
2. Open Android Studio, choose **Open**, and select the `MonkeyGSD`
   folder (the one containing `app/` and `build.gradle.kts`).
3. Wait for Gradle sync to finish (the first sync downloads dependencies
   and can take several minutes).
4. Create an emulator if you don't have one:
   **Tools → Device Manager → Create Device → Pixel → API 37**.
5. Press the green **Run** button (or Shift+F10) with the emulator selected.

## Use the app

- **Add task** opens a form for the description, category, start date, due date,
  and finished status. Enter dates as `yyyy-MM-dd HH:mm` in the device's time zone.
- **Edit** on a task opens the same form with its saved details filled in.
  Change any details and press **Save**, or **Cancel** to discard the draft.
  Changing the Finished checkbox completes or reopens the task.
- Tasks keep their IDs when edited, so tasks with identical descriptions can
  be edited independently. Changing the due date updates the list's due-date order.
- **Delete** asks for confirmation before removing the selected task.
- **Today** and **Tomorrow** filter the list to unfinished tasks due on those
  calendar dates in the device's time zone. Select both to see their union;
  deselect both to return to all tasks, including finished tasks.
- The **Next up** card remains global when filters are active. Adding, editing,
  finishing, reopening, or deleting a task updates the filtered list automatically.
- Filters survive screen recreation. The date refreshes at midnight, on returning
  to the app, and when the device clock or time zone changes.

## Run the tests

- JVM date-parser, next-task, and day-filter tests: `./gradlew :app:testDebugUnitTest`.
- Instrumented tests (database, dialogs, and app integration): start an emulator, then right-click
  `app/src/androidTest/...` and choose **Run Tests**, or run
  `./gradlew :app:connectedDebugAndroidTest` from the project folder.
- Use a disposable test emulator: the app integration/acceptance tests clear its
  task database before and after each test. Set `ANDROID_SERIAL` to its serial
  number when multiple devices are connected.

## Project structure

- `data/`: Room database (Task entity, TaskDao, AppDatabase)
- `TaskViewModel.kt`: exposes tasks to the UI
- `AllTasksScreen.kt`: the all-tasks screen (Jetpack Compose)
- `AddTaskDialog.kt`, `EditTaskDialog.kt`: shared validated task form and edit wrapper

## Troubleshooting

- **Gradle sync fails:** check that the KSP version matches the Kotlin version.
- **App crashes after changing the Task class:** uninstall the app from the
  emulator, or bump the database version.
- **Emulator won't start:** make sure hardware acceleration is enabled and
  you have enough free disk space.

## Team

Calo, Owen, Qixuan, Mehmet, Prisha
