# How to run the tests

For what the tests cover, see `Project/docs/test_plan.md`.

## Before you start

- Android Studio and the emulator from the README are installed.
- **Use a disposable emulator for Android tests.** They **delete all tasks** in the app before and after each test, and some briefly change the emulator's font size and dark mode (then restore them).
- Do not run them near local midnight. The Today, Tomorrow, search and category tests use the device's date.

## Unit tests (no emulator)

From `Project/MonkeyGSD` (the folder with `gradlew.bat`):
```
.\gradlew.bat testDebugUnitTest
```

On Linux or macOS use `./gradlew`. Report can be found in `app/build/reports/tests/testDebugUnitTest/index.html`. Note that this path can vary with the Android Gradle Plugin version.

## Integration and system tests (emulator needed)

1. Start the emulator in Device Manager and wait for the home screen.
2. From `Project/MonkeyGSD`, run all instrumented tests:
   ```
   .\gradlew.bat connectedDebugAndroidTest
   ```

On Linux or macOS use `./gradlew`. Report can be found in `app/build/reports/androidTests/connected/debug/index.html`. Note that this path can vary with the Android Gradle Plugin version.

## Alternative: Run from Android Studio GUI

In Android Studio you can right-click `app/src/test` or `app/src/androidTest` and choose **Run 'All Tests'**.

### Run one test class

In Android Studio: Open the file, click the green arrow next to the class name, and choose **Run**.

## Before a release

1. Check out a clean copy of `main`.
2. Run the unit tests, then the instrumented tests. Run both again. Two green runs in a row mean no flaky tests.
3. Do the manual checks listed in `test_plan.md`.
4. Record the results in `Project/docs/test_report.md`.

## Coverage

In Android Studio, right-click a test class or folder and choose **Run with Coverage**. The test plan's targets are in its "Pass and fail criteria" section.

## If a test fails

- Read the first error line in the report, not the last.
- Rerun the single class once. If it passes the second time, it is flaky: open an issue with the test name and the error text pasted as text.
- If the emulator was not freshly booted or had leftover data, wipe it and run again.
- Do not edit another member's test to make it pass. Say so in the merge request.
