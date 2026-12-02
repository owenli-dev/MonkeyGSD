# Project Charter — Team 11

## Project title
MonkeyGSD

## Description
MonkeyGSD is a to-do list Android application that helps people (students in particular) defeat procrastination by organising and reminding them of their tasks.

## Objectives and goals

For a more detailed and updated description, see `docs/requirements.md`. The following requirements were originally written on November 3, 2026.

### Functional requirements

1. The app shall persist tasks so users see the same tasks when they return.
2. The app shall let users add tasks with a description, category, start date, due date, and finished status.
3. ~~The app shall notify users when they try to add a task with a duplicate description.~~ (Eliminated; duplicate descriptions are now allowed. Superseded by UC1 in `docs/requirements.md`.)
4. The app shall let users update an existing task's details, including its due date.
5. The app shall show the unfinished task with the earliest due date and time.
6. The app shall tell users when no unfinished tasks remain.
7. The app shall allow users to delete existing tasks.
8. The app shall have a "today" view showing only unfinished tasks due on this calendar day.
9. The app shall have a "tomorrow" view showing only unfinished tasks due on the following calendar day.
10. When saving or loading tasks fails, the app shall display a clear error message and allow the user to retry without restarting the app or causing unwanted side effects (e.g. deleting a task). (Not delivered in v1.0; see Scope changes below.)

### Quality requirements
1. Stability: Complete a scripted sequence of 50 task operations on the target emulator without crashes or unhandled errors.
2. Display adaptability: Keep all essential controls readable and usable on two agreed screen sizes and at 150% system font size, without overlapping or clipped text.
3. Reproducible setup: Enable a teammate who did not prepare the release to build and launch the application within 20 minutes using the documented instructions, with the required development tools already installed.
4. Performance: Display a list of 100 tasks within two seconds of opening the task list on the team’s target emulator.
5. Reliable storage: Preserve task details, deadlines, and completion status across application restarts, verified using a test dataset of 100 tasks.

## Scope

### In Scope
1. Develop an Android to-do application for students to organize coursework and other tasks, building on the existing Lab 5 project.
2. Allow users to create, view, edit, delete, complete, and reopen tasks, including their names, categories, and deadlines.
3. Provide All, Today, Tomorrow, and Next views to help users identify unfinished tasks and upcoming deadlines.
4. Persist task information and completion status across application restarts.
5. Validate user input and display clear messages when an operation fails.
6. Build and demonstrate the application on an Android emulator, with automated tests for core behavior and documented setup and usage instructions.

### Out of scope
1. User accounts, shared task lists, and collaboration between multiple users.
2. Applications for iOS, desktop, or other platforms.
3. Recurring tasks, complex subtasks, and background synchronization.
4. Generating answers or solutions to academic assignments.

### Scope changes
- **2026-11-30:** FR3 removed. Duplicate task descriptions are allowed, because tasks are identified by their id (see UC1 in `docs/requirements.md`).
- **2026-12-02:** FR10 (error message and retry when saving or loading fails) is not delivered in v1.0: it was not planned in any sprint and we ran out of time. It is recorded as defect #41 in `docs/test_report.md`.
- **2026-12-02:** Added during Sprints 2 to 4, within the in-scope goals above: date and time pickers, a fixed category list with a category filter, search, task reminder notifications with a custom reminder time, and a dashboard of completed and outstanding tasks (see `docs/requirements.md`).

## Definition of done
A piece of work is done when all of the following are true:
1. The work is merged into main through a GitLab merge request (MR).
2. All relevant tests pass.
3. A teammate who neither implemented the feature nor wrote its tests has reviewed and approved the final version of the MR.
4. The MR description names who implemented, tested, and reviewed the work. It includes an AI-use statement for each contributor, using none if they did not use AI.
5. The related issue has the required type::, priority::, and severity:: labels, plus a sprint:: label once sprints start. The issue is closed or moved to Done on the board.

## Team and roles
| Member | GitLab User ID | Role ID |
|---|---|---|
| Calo | c96zheng1 | A |
| Owen | o38li1 | B |
| Qixuan | q2ding1 | C |
| Mehmet | moguler1 | D |
| Prisha | plala1 | E |

| Sprint | Product owner | Scrum master |
|---|---|---|
| 1 | A | B |
| 2 | C | D |
| 3 | E | A |
| 4 | B | C |

During each sprint, everyone is a developer, including the product owner and the Scrum master.

## Assumptions
1. Every member has a laptop that can run Android Studio and its emulator (roughly 8 GB RAM and 15 GB free disk), and has it working by the end of Sprint 1's first week.
2. The Android Studio emulator is enough to build, test and demo the app; a physical Android phone is helpful but not required.
3. The app is single-user: one person's tasks on one device, so no accounts, login or sharing are needed.
4. Tasks are stored on the device (Room/SQLite), so the app works without a network connection or a running server.
5. Members can learn enough Android development (Android Studio, the app's language and UI toolkit) during Sprint 1 to contribute code, even though most of us have not built an Android app before.
6. Each member can give about two hours a week outside class plus the Thursday lab, and we can meet once a week outside the lab slot.
7. GitLab is available for the duration of the project's development.

## Constraints
1. The project must be doable in 50 person-hours (so that it fits the course schedule and 0.25-unit workload).
2. Team capacity is limited to the Thursday in-person meetup (lab session from 12:30 pm to 2:20 pm) and about two hours per member each week outside class.
3. Development and testing are limited to the team's Android Studio setups and emulator; there may not be a physical Android phone available.

## Risks

| Risk | How likely | How bad | What we will do about it |
|---|---|---|---|
| The planned features take longer than the available time. | High | High — essential features or testing may remain unfinished. | Prioritize task management and persistence. Demonstrate a working flow in Sprint 1 and keep tracker import and calendar export as stretch goals. Reduce scope at sprint planning if work carries over. |
| Unfamiliar Android tools or emulator problems delay development. | Medium | High — the team may be unable to build or demonstrate the app. | Verify the development environment in Sprint 1,   document setup steps, and ensure at least two members can build and run the app. Ask tutors for help when blocked. |
| Saving or loading tasks fails during development or a demonstration. | Medium | High — users may be unable to load or save tasks. | Test connectivity early, handle connection failures clearly, and prepare a tested local demonstration environment with sample data. |
| An optional integration requires more work than expected or imports incorrect deadlines. | Medium | Medium — the extension may delay core work or produce misleading tasks. | Investigate one integration before committing to it. Test with known sample data, check dates and duplicate handling, and defer the extension if it threatens core delivery. |
| Illness or competing course deadlines reduce a member’s availability. | Medium | Medium — assigned work and reviews may be delayed. | Keep issues and progress visible, share setup knowledge, and raise availability conflicts during planning. Reassign unfinished work when necessary while preserving independent testing and review. |

## Sign-off

| Member | Sign-off date |
|---|---|
| Calo | 2026-11-03 |
| Owen | 2026-11-03 |
| Qixuan | 2026-11-03 |
| Mehmet | 2026-11-03 |
| Prisha | 2026-11-03 |
