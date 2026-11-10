# MonkeyGSD

An Android to-do list app that helps students beat procrastination by
organising and reminding them of their tasks. Built by Team 11.

## Requirements

- Android Studio (version: Rabbit 2)
- JDK 17 (the JDK bundled with Android Studio works)
- An Android emulator (Pixel device image, API 34 recommended)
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
   **Tools → Device Manager → Create Device → Pixel → API 34**.
5. Press the green **Run** button (or Shift+F10) with the emulator selected.

## Run the tests

- Instrumented tests (database): start an emulator, then right-click
  `app/src/androidTest/...` and choose **Run Tests**, or run
  `./gradlew connectedAndroidTest` from the project folder.

## Project structure

- `data/`: Room database (Task entity, TaskDao, AppDatabase)
- `TaskViewModel.kt`: exposes tasks to the UI
- `AllTasksScreen.kt`: the all-tasks screen (Jetpack Compose)

## Troubleshooting

- **Gradle sync fails:** check that the KSP version matches the Kotlin version.
- **App crashes after changing the Task class:** uninstall the app from the
  emulator, or bump the database version.
- **Emulator won't start:** make sure hardware acceleration is enabled and
  you have enough free disk space.

## Team

Calo, Owen, Qixuan, Mehmet, Prisha