# MonkeyGSD

## 1. What is this?

MonkeyGSD is an Android to-do list app for students who want to beat
procrastination. It keeps all your tasks in one place, shows you the **one task
to do next**, lets you narrow the list to today, tomorrow, a category or a search,
and **reminds you** before each task is due. Tasks are saved on the phone, so they
are still there when you come back. Built by Team 11 for SE 101 (Fall 2026).

## 2. How do I run it?

### Prerequisites

- **Android Studio** 2026.2 or newer (download from developer.android.com/studio).
  It includes the JDK the project needs (JDK 25); you do not install Java separately.
- **Git**
- About **8 GB RAM** and **15 GB free disk space** (Android Studio and the emulator).
- An **Android emulator** (created in step 5 below) or an Android phone running
  **Android 8.0 (API 26) or newer**.

### Steps

1. Clone the repository:
   ```bash
   git clone https://git.uwaterloo.ca/se101-fall2026/projects/project-team-11.git
   ```
2. Open **Android Studio** → **Open** → select the folder
   `project-team-11/Project/MonkeyGSD`
   (the one that contains `app/` and `build.gradle.kts`, **not** the repository root).
3. Click **Trust Project** if asked.
4. Wait for **Gradle sync** to finish (progress bar at the bottom right).
   The first sync downloads dependencies and can take 5–15 minutes.
   If it reports a JDK problem: **File → Settings → Build, Execution, Deployment →
   Build Tools → Gradle → Gradle JDK** → choose the JDK bundled with Android Studio.
5. Create an emulator if you do not have one:
   **Device Manager** (phone icon on the right) → **+ → Create Virtual Device →
   Pixel 6** → a system image with **API 34 or newer** → **Finish**.
   Start it and wait for the home screen.
6. Select the emulator in the device list at the top and press the green **Run ▶**
   (Shift+F10). The app installs and opens.
7. When the app asks to send notifications, choose **Allow**, so reminders work.

**Command-line alternative** (from `Project/MonkeyGSD`, with an emulator running):
```bash
./gradlew installDebug
```
On Windows use `gradlew.bat installDebug`.

## 3. How do I use it?

<p align="center">
  <img src="../docs/screenshot.png" alt="MonkeyGSD task list with the Next up card, filters and two tasks" width="300">
</p>

- **Add a task:** tap **Add task** at the bottom. Enter a description, pick a
  **category** (School, Work, Personal, Health, Other), and set the **start** and
  **due** date and time, either by typing `yyyy-MM-dd HH:mm` or with the
  📅 calendar button. Choose how long before the due time you want a **reminder**
  (hours and minutes; 1 hour by default), then tap **Add**.
- **See what's next:** the **Next up** card at the top always shows the unfinished
  task with the earliest due date and time, or "You're all caught up!" when nothing
  is left.
- **Track progress:** the header shows how many tasks are **completed** and
  **outstanding**.
- **Edit or finish a task:** tap **Edit** on a task, change anything (tick
  **Finished** to complete it, untick to reopen it), then **Save** or **Cancel**.
- **Delete a task:** tap **Delete** and confirm. This cannot be undone.
- **Narrow the list:**
  - **Today** / **Tomorrow** show unfinished tasks due on those days (both together
    show either day).
  - **Category** opens a menu; tick one or more categories.
  - **Search tasks** filters by words in the description as you type.
  - Filters combine. **Clear filters** turns them all off.
- **Reminders:** you get a notification before each unfinished task is due, at the
  time you chose. Notifications must be allowed for the app.

## 4. How do I test it?

From `Project/MonkeyGSD` (on Windows use `gradlew.bat` instead of `./gradlew`):

- **Unit tests** (fast, no emulator needed — about 120 tests):
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Android tests** (database, screens and full user flows — about 225 tests,
  10–15 minutes). Start an emulator first, then:
  ```bash
  ./gradlew :app:connectedDebugAndroidTest
  ```
  In Android Studio you can instead right-click `app/src/test` or
  `app/src/androidTest` and choose **Run 'All Tests'**.

**Use a disposable emulator for Android tests:** they **delete all tasks** in the
app before and after each test, and some briefly change the emulator's font size
and dark mode (then restore them). If more than one device is connected, set
`ANDROID_SERIAL` to the emulator's serial number.

Test results are written to `app/build/reports/`.

### Troubleshooting

- **Tests report 0 tests or "Failed to install APK":** the emulator is still
  booting or is in a bad state. Wait for the home screen; if it persists, use
  Device Manager → ⋮ → **Wipe Data**, then **Cold Boot Now**.
- **Emulator or Android Studio "not responding":** close other apps; the emulator
  needs several GB of free memory.
- **App crashes after pulling new code:** uninstall the app from the emulator
  and run it again.

## 5. Who built it?

Team 11 — **Calo Zheng, Owen Li, Qixuan Ding, Mehmet Ozden Guler, Prisha Lala** —
for SE 101 *Introduction to Methods of Software Engineering*, University of
Waterloo, Fall 2026.

**Licence:** this is a course project and is not published, so no open-source
licence is granted. All rights reserved by the authors.

No passwords or credentials are stored in this repository.
