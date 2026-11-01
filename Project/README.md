# Team 11 To-Do Application

A basic Flask interface over the existing MySQL backend: add, update, delete,
complete, and reopen tasks, with All, Today, Tomorrow, and Next views.

## Setup and run

Requires Python 3.10+ and a writable MySQL database (the course uses Aiven).
From the repository root:

```sh
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -e './Project[test]'
cd Project
```

Create `src/.env` locally (ignored by Git), using your own credentials:

```dotenv
SE101_DB_HOST=your-service-host
SE101_DB_PORT=your-service-port
SE101_DB_USER=your-writable-user
SE101_DB_PASSWORD=your-password
SE101_DB_NAME=team_11
SE101_DB_CA=/absolute/path/to/ca.pem
SE101_SECRET_KEY=replace-with-a-long-random-string
```

Download the CA certificate from your Aiven service page. Generate a secret with
`python -c 'import secrets; print(secrets.token_hex(32))'` and keep it stable across
restarts. Otherwise the app generates a temporary key on startup. Environment
variables override `src/.env`. Do not commit real credentials.

```sh
python -m flask --app src.app init-db
python -m flask --app src.app run
```

Open [the local application](http://127.0.0.1:5000). `init-db` creates the table
without deleting tasks; it does not migrate an incompatible older schema.
`schema.sql` is available for manual setup; `src/schema.sql` is its identical
packaged copy used by the CLI. Keep both copies synchronized when changing schema.

The development server is for local development and the lab demo. This is a shared
list with no accounts or access control; public hosting and private user lists are
outside scope. Database connection problems show an error page; check terminal
logs and database settings to diagnose them.

## Usage

- Add a unique task name, type, start, and due time. Completion is optional.
  Names/types must contain 1–255 characters.
- Edit changes type and dates. Names remain fixed as backend identifiers.
  Clear Completed to reopen a task.
- Mark complete records the server's current time. Repeating it keeps that time.
- Delete opens a confirmation page before removing the task.
- Today/Tomorrow show unfinished tasks on those calendar dates. Next shows the
  earliest due unfinished task, including overdue work. All includes completed work.

All dates use the server's local timezone, without conversion. No JavaScript or
frontend build step is required.

## Verification and submission

From `Project/`, run safe local checks with no database access:

```sh
SE101_NO_DB=1 python -m pytest -q
```

See [test instructions](docs/how-to-run-tests.md),
[requirements](docs/requirements.md), and [test report](docs/test_report.md).
The course instructions below remain applicable. Team members must complete the
charter/backlog, arrange independent test ownership and review, disclose AI use in
the merge request, record the demo, and tag the reviewed release. These steps
require team participation and are not claimed complete here.

---

# The SE 101 Term Project

Your team will devise, design, build, test and demonstrate a working piece of software,
using Scrum, in GitLab, over four sprints.

## What you can build

1. **A web-accessible To-Do application.** Evolve the warm-up from Lab 5 into something
   genuinely usable by someone who is not you.
2. **An Android To-Do application.** It can be built and tested entirely on the Android
   emulator; a phone helps for the demo but is not required. See the handbook, §2.6.
3. **Something you propose.** It must be comparable in scope, and it must be approved
   through your charter before you start. Ambitious proposals are welcome; the failure mode
   is over-reach, so be honest about scope.

Options 1 and 2 are not lesser choices. A well-built To-Do application beats an ambitious
half-finished anything.

## Scope, honestly

SE 101 is a **0.25-unit course**. Across the project you have roughly two hours per person
per week outside class, plus the Thursday lab. For a team of five over five weeks that is
on the order of fifty to sixty person-hours **in total**, including everything you write
down.

Scope accordingly. The single most common way this project fails is a team planning as if
they had a term-long capstone and then delivering nothing. **A small thing that works,
is tested, and is demonstrated beats a large thing that does not.** Your charter should
describe something you could finish in half the time available, because you will not have
half the time you think you do.

## Deliverables and marks

The project is worth **45% of the course**. The course outline assesses it as three
components. The marks below are given in **course percentage points**, not as percentages of
the project, so they add to 45 and you can check them directly against the outline.

| Course % | Component | Where |
|---|---|---|
| 5 | **Charter and backlogs** | docs/charter.md, GitLab issue boards |
| 10 | **Presentation and review sessions** — three rounds, marked per member | live, in the lab slot |
| 30 | **Software, tests and documentation** | src/, tests/, docs/, tagged `v1.0` |
| **45** | | |

Inside the 30, expect the weight to fall roughly like this: **source code and build 12**,
**tests and test report 10**, **documentation 4**, and **progress and git hygiene 4** —
commits, issues, boards, role rotation. That is guidance on where to spend your effort, not a
second rubric; the marking rubric issued later in the term is what a TA will actually use.

Two things to notice. The charter and backlogs are worth 5 points, not because they do not
matter — they set up everything else — but because they are cheap to produce well and the
marks are in the software. And the review sessions are marked **per member**, so 10 of your
45 depend on your own answers about your own work, not on your team's.

Note what is **not** on this list, deliberately: there is no separate user manual (put setup
and usage in your README), no presentation deck (the live review is the presentation), and
no per-sprint retrospective document (one issue comment per sprint is enough). The time
that would have gone into those should go into working software.

### A note on the sprint review mark
It is recorded **per member, not per team**. Each of you is asked questions directly, and
answers for your own contribution. A team where one person can answer everything and four
cannot is a team with a problem, and the marks will say so.

## Working rules

**Role rotation.** For each substantial piece of work: one member implements, a *different*
member writes the tests, a *third* reviews the merge request. This is checked mechanically
against GitLab metadata across the whole project, not just the warm-up.

**Labels.** Every issue carries type::, priority::, severity::, and once sprints begin,
sprint::. The board is expected to be *live* — reflecting what is actually happening, not
reconstructed the night before a review.

**AI use is disclosed in each merge request**, exactly as in Lab 5: the description says who
did what, plus one line on generative-AI use from each member who worked on it --- what for, what
it produced, what you checked or changed --- or "none". The template is in Step 3 of the Lab 5
README, and handbook §5.7 says what a specific line contains. There is no separate AI log for the
project. At the sprint reviews you may be asked about your own lines.

**Definition of done.** Agree one, write it in the charter, and hold to it. "Merged with
tests passing and reviewed by someone who did not write it" is a reasonable starting point.

**Tag your release** when you are finished:

    git tag v1.0
    git push origin v1.0

## Sprint reviews

Three rounds. Ten minutes at the interim rounds, longer at the final one:

- **Demo working software.** Not slides, not a walkthrough of code. Something running.
- **Answer questions**, individually, about what you personally did.

For the final round, your recorded demo video is submitted in advance so that the live time
is spent on questions rather than on watching. Put it in docs/.

If a review arrives and there is nothing running, say so plainly at the start. It is a bad
outcome but a recoverable one, and it is much better than fifteen minutes of explaining why
the thing that does not work would have worked.

## Getting help

The clinic in the Friday seminar slot exists for this. So do the TAs. A team that is stuck
and says nothing until December is the one failure mode we cannot help with.

## Deadlines

All dates are in **Part 3 of the SE 101 Course Handbook** on Learn.
