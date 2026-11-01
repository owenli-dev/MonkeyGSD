"""
test_todo.py

Unit- and integration-level tests for `todo.py`, the bottomest layer
of our To-Do application that abstracts away to-do logic and handles
database connections.

Database tests must run against YOUR OWN test database (for example
lab5_test on your own Aiven service), never the team database: the
`todo` fixture empties ToDoData before and after every test. They are
skipped when SE101_NO_DB=1, which check/check_local.py sets.
"""

import os
from datetime import date, datetime, time, timedelta
from pathlib import Path
from unittest.mock import MagicMock

import pymysql
import pytest

from src.todo import Task, ToDo

SCHEMA = Path(__file__).resolve().parents[1] / "schema.sql"
TEAM_DATABASE = "team_11"

needs_db = pytest.mark.skipif(
    os.environ.get("SE101_NO_DB") == "1",
    reason="SE101_NO_DB=1: no database available",
)

GROCERIES = Task(
    "Buy groceries", "Shopping",
    datetime(2026, 9, 23, 9, 0), datetime(2026, 9, 24, 17, 0), None,
)
REPORT = Task(
    "Lab report", "School",
    datetime(2026, 9, 20, 10, 0), datetime(2026, 9, 25, 17, 0),
    datetime(2026, 9, 22, 18, 30),
)


@pytest.fixture(scope="session")
def db():
    """A ToDo connected to the tester's own database for this session."""

    db = ToDo()

    try:
        db.connect_db()

        if os.environ["SE101_DB_NAME"] == TEAM_DATABASE:
            pytest.fail(
                "Refusing to run against the team database: set "
                "SE101_DB_NAME to your own test database (e.g. lab5_test)"
            )

        yield db

    finally:
        db.close_db()


@pytest.fixture
def todo(db):
    """A session-connected ToDo with an empty ToDoData table for each test."""

    with db.connection.cursor() as cursor:
        cursor.execute(SCHEMA.read_text())
        cursor.execute("DELETE FROM ToDoData")
    db.connection.commit()

    try:
        yield db

    finally:
        with db.connection.cursor() as cursor:
            cursor.execute("DELETE FROM ToDoData")
        db.connection.commit()


def all_tasks(db):
    """Every row of ToDoData as a Task (order not guaranteed)."""

    with db.connection.cursor() as cursor:
        cursor.execute("SELECT item, `type`, started, due, done FROM ToDoData")
        return [Task(**row) for row in cursor.fetchall()]


# add(task) -----------------------------------------------------------


def test_add_without_connection_raises():
    """T-ADD-01, add(): calling add() before connect_db() raises
    ValueError instead of failing somewhere inside pymysql."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.add(GROCERIES)


@needs_db
def test_add_stores_task(todo):
    """T-ADD-02, add(): a new unfinished task is stored with all five
    fields unchanged."""

    todo.add(GROCERIES)
    assert all_tasks(todo) == [GROCERIES]


@needs_db
def test_add_stores_finished_task_with_done_date(todo):
    """T-ADD-03, add(): a task that is already done keeps its done
    date (done is not reset to NULL)."""

    todo.add(REPORT)
    assert all_tasks(todo) == [REPORT]


@needs_db
def test_add_two_different_tasks(todo):
    """T-ADD-04, add(): two tasks with different items are both stored."""

    todo.add(GROCERIES)
    todo.add(REPORT)
    assert sorted(all_tasks(todo)) == sorted([GROCERIES, REPORT])


@needs_db
def test_add_duplicate_item_raises_and_keeps_original(todo):
    """T-ADD-05, add(): "the item must not already exist". Adding the
    same item again raises ValueError, and the original row is left
    exactly as it was (no second row, no overwrite)."""

    todo.add(GROCERIES)
    duplicate = GROCERIES._replace(type="Errands", due=datetime(2026, 10, 1, 12, 0))

    with pytest.raises(ValueError, match="already exists"):
        todo.add(duplicate)

    assert all_tasks(todo) == [GROCERIES]


@needs_db
def test_add_still_works_after_rejected_duplicate(todo):
    """T-ADD-06, add(): a rejected duplicate is rolled back, so the same
    connection can still add a new task afterwards."""

    todo.add(GROCERIES)

    with pytest.raises(ValueError):
        todo.add(GROCERIES)

    todo.add(REPORT)

    assert sorted(all_tasks(todo)) == sorted([GROCERIES, REPORT])


# update(task) --------------------------------------------------------


def test_update_without_connection_raises():
    """T-UPD-01, update(): calling update() before connect_db() raises
    ValueError instead of failing somewhere inside pymysql."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.update(GROCERIES)


@needs_db
def test_update_changes_existing_task(todo):
    """T-UPD-02, update(): an existing task's type, started, due and done
    are replaced; the item string stays the key."""

    todo.add(GROCERIES)
    updated = GROCERIES._replace(
        type="Errands",
        due=datetime(2026, 9, 25, 12, 0),
        done=datetime(2026, 9, 24, 18, 0),
    )
    todo.update(updated)
    assert all_tasks(todo) == [updated]


@needs_db
def test_update_missing_task_raises(todo):
    """T-UPD-03, update(): "the item must already exist". Updating a
    task that was never added raises ValueError, and the table stays
    empty."""

    with pytest.raises(ValueError, match="No task with that item"):
        todo.update(GROCERIES)

    assert all_tasks(todo) == []


@needs_db
def test_update_can_mark_task_done(todo):
    """T-UPD-04, update(): an unfinished task can be marked done by
    setting its done date."""

    todo.add(GROCERIES)
    finished = GROCERIES._replace(done=datetime(2026, 9, 24, 16, 30))
    todo.update(finished)
    assert all_tasks(todo) == [finished]


@needs_db
def test_update_identical_values_succeeds(todo):
    """T-UPD-05, update(): updating a task with the same values still
    succeeds (existence is checked with SELECT ... FOR UPDATE, so a
    zero MySQL changed-row count is not treated as missing)."""

    todo.add(GROCERIES)
    todo.update(GROCERIES)
    assert all_tasks(todo) == [GROCERIES]


@needs_db
def test_update_does_not_affect_other_tasks(todo):
    """T-UPD-06, update(): changing one task leaves every other row
    untouched."""

    todo.add(GROCERIES)
    todo.add(REPORT)
    updated_report = REPORT._replace(type="Personal")
    todo.update(updated_report)
    assert sorted(all_tasks(todo)) == sorted([GROCERIES, updated_report])


@needs_db
def test_update_still_works_after_rejected_missing(todo):
    """T-UPD-07, update(): a rejected missing-item update is rolled
    back, so the same connection can still update an existing task
    afterwards."""

    todo.add(GROCERIES)

    with pytest.raises(ValueError):
        todo.update(REPORT)

    updated = GROCERIES._replace(type="Errands")
    todo.update(updated)
    assert all_tasks(todo) == [updated]


# delete(task) --------------------------------------------------------


def test_delete_without_connection_raises():
    """T-DEL-01, delete(): calling delete() before connect_db() raises
    ValueError instead of failing somewhere inside pymysql."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.delete(GROCERIES)


@needs_db
def test_delete_removes_existing_task(todo):
    """T-DEL-02, delete(): an existing task is successfully removed from
    the database, leaving other rows intact."""

    todo.add(GROCERIES)
    todo.add(REPORT)

    todo.delete(GROCERIES)

    assert all_tasks(todo) == [REPORT]


@needs_db
def test_delete_missing_task_raises(todo):
    """T-DEL-03, delete(): "the item must already exist". Deleting a
    task that was never added raises ValueError, and the table stays empty."""

    with pytest.raises(ValueError, match="No task with that item"):
        todo.delete(GROCERIES)

    assert all_tasks(todo) == []


@needs_db
def test_delete_does_not_affect_other_tasks(todo):
    """T-DEL-04, delete(): deleting a specific task leaves every other row
    completely untouched."""

    task1 = GROCERIES
    task2 = REPORT
    task3 = GROCERIES._replace(item="Call mom", type="Personal")

    todo.add(task1)
    todo.add(task2)
    todo.add(task3)

    todo.delete(task2)

    assert sorted(all_tasks(todo)) == sorted([task1, task3])


@needs_db
def test_delete_still_works_after_rejected_missing(todo):
    """T-DEL-05, delete(): a rejected missing-item delete is rolled
    back safely, ensuring the connection remains healthy and can still
    delete an existing task afterwards."""

    todo.add(GROCERIES)

    # Attempt to delete a task that doesn't exist (triggers ValueError & rollback)
    with pytest.raises(ValueError):
        todo.delete(REPORT)

    # Subsequent valid deletion should succeed on the same connection
    todo.delete(GROCERIES)

    assert all_tasks(todo) == []


@needs_db
def test_delete_matches_item_only(todo):
    """T-DEL-06, delete(): it matches by item, regardless of the
    task's other fields."""

    todo.add(GROCERIES)
    different_fields = GROCERIES._replace(type="Errands")

    todo.delete(different_fields)

    assert all_tasks(todo) == []


# next_task() ---------------------------------------------------------


def test_next_task_without_connection_raises():
    """T-NEXT-01: a disconnected call raises the established ValueError."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.next_task()


def test_next_task_database_error_rolls_back_and_propagates():
    """T-NEXT-02: a database failure is propagated, not treated as no task."""

    db = ToDo()
    db.connection = MagicMock()
    cursor = db.connection.cursor.return_value.__enter__.return_value
    error = pymysql.err.OperationalError(2013, "Lost connection during query")
    cursor.execute.side_effect = error

    with pytest.raises(pymysql.err.OperationalError) as caught:
        db.next_task()

    assert caught.value is error
    db.connection.rollback.assert_called_once_with()


@needs_db
def test_next_task_empty_table_returns_none(todo):
    """T-NEXT-03: an empty table has no unfinished task."""

    assert todo.next_task() is None


@needs_db
def test_next_task_returns_single_task_with_all_fields(todo):
    """T-NEXT-04: return the complete stored Task, not just its item."""

    todo.add(GROCERIES)

    result = todo.next_task()

    assert isinstance(result, Task)
    assert result == GROCERIES


@needs_db
def test_next_task_returns_earliest_due_regardless_of_insertion_order(todo):
    """T-NEXT-05: due date wins over insertion order and item ordering."""

    earliest = GROCERIES._replace(item="Z earliest")
    middle = GROCERIES._replace(
        item="M middle", due=datetime(2026, 9, 24, 18, 0),
    )
    latest = GROCERIES._replace(
        item="A latest", due=datetime(2026, 9, 25, 9, 0),
    )
    for task in (latest, middle, earliest):
        todo.add(task)

    assert todo.next_task() == earliest


@needs_db
def test_next_task_ignores_finished_task_with_earlier_due_date(todo):
    """T-NEXT-06: an earlier completed task must not hide a pending task."""

    finished = REPORT._replace(due=datetime(2026, 9, 23, 12, 0))
    todo.add(finished)
    todo.add(GROCERIES)

    assert todo.next_task() == GROCERIES


@needs_db
def test_next_task_all_finished_returns_none(todo):
    """T-NEXT-07: a nonempty table with no unfinished tasks returns None."""

    todo.add(REPORT)
    todo.add(GROCERIES._replace(done=datetime(2026, 9, 24, 16, 30)))

    assert todo.next_task() is None


@needs_db
def test_next_task_compares_time_within_same_day(todo):
    """T-NEXT-08: compare full datetimes, not only calendar dates."""

    morning = GROCERIES._replace(
        item="Z morning", due=datetime(2026, 9, 24, 9, 0),
    )
    evening = GROCERIES._replace(
        item="A evening", due=datetime(2026, 9, 24, 17, 0),
    )
    todo.add(evening)
    todo.add(morning)

    assert todo.next_task() == morning


@needs_db
def test_next_task_includes_overdue_unfinished_tasks(todo):
    """T-NEXT-09: overdue tasks remain eligible; 'next' is not future-only."""

    overdue = GROCERIES._replace(
        item="Overdue task",
        started=datetime(2000, 1, 1),
        due=datetime(2000, 1, 2),
    )
    future = GROCERIES._replace(
        item="Future task", due=datetime(2099, 1, 1),
    )
    todo.add(future)
    todo.add(overdue)

    assert todo.next_task() == overdue


@needs_db
def test_next_task_equal_due_dates_returns_one_tied_task(todo):
    """T-NEXT-10: either tied minimum is valid; no tie-breaker is specified."""

    tied = GROCERIES._replace(item="Another task", type="School")
    todo.add(GROCERIES)
    todo.add(tied)

    result = todo.next_task()

    assert isinstance(result, Task)
    assert result in (GROCERIES, tied)


@needs_db
def test_next_task_repeated_reads_do_not_change_tasks(todo):
    """T-NEXT-11: querying neither consumes the next task nor changes rows."""

    later = GROCERIES._replace(
        item="Later task", due=datetime(2026, 9, 26, 12, 0),
    )
    for task in (later, REPORT, GROCERIES):
        todo.add(task)
    before = sorted(all_tasks(todo))

    assert todo.next_task() == GROCERIES
    assert todo.next_task() == GROCERIES
    assert sorted(all_tasks(todo)) == before


@needs_db
def test_next_task_reflects_completion_update(todo):
    """T-NEXT-12: completing the minimum exposes the next unfinished task."""

    later = GROCERIES._replace(
        item="Later task", due=datetime(2026, 9, 26, 12, 0),
    )
    todo.add(GROCERIES)
    todo.add(later)
    assert todo.next_task() == GROCERIES

    todo.update(GROCERIES._replace(done=datetime(2026, 9, 24, 16, 30)))

    assert todo.next_task() == later


@needs_db
def test_next_task_reads_tasks_from_another_connection(todo):
    """T-NEXT-13: tasks come from persisted database rows, not instance state."""

    todo.add(REPORT)
    todo.add(GROCERIES)
    reader = ToDo()

    try:
        reader.connect_db()
        assert reader.next_task() == GROCERIES
    finally:
        reader.close_db()


# today() -------------------------------------------------------------


def test_today_without_connection_raises():
    """T-TODAY-01: a disconnected call raises the established ValueError."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.today()


@needs_db
def test_today_empty_board_returns_empty_list(todo):
    """T-TODAY-02: an empty board returns an empty list."""

    assert todo.today() == []


@needs_db
def test_today_one_unfinished_task_due_today(todo):
    """T-TODAY-03: one unfinished task due today is returned."""

    task = GROCERIES._replace(
        due=datetime.combine(date.today(), time(14, 30, 45)),
    )
    todo.add(task)

    assert todo.today() == [task]


@needs_db
def test_today_excludes_unfinished_task_due_yesterday(todo):
    """T-TODAY-04: an unfinished task due yesterday is excluded."""

    yesterday = date.today() - timedelta(days=1)
    task = GROCERIES._replace(
        due=datetime.combine(yesterday, time(23, 59, 59)),
    )
    todo.add(task)

    assert todo.today() == []


@needs_db
def test_today_excludes_unfinished_task_due_tomorrow(todo):
    """T-TODAY-05: an unfinished task due tomorrow is excluded."""

    tomorrow = date.today() + timedelta(days=1)
    task = GROCERIES._replace(
        due=datetime.combine(tomorrow, time(0, 0, 1)),
    )
    todo.add(task)

    assert todo.today() == []


@needs_db
def test_today_excludes_one_completed_task_due_today(todo):
    """T-TODAY-06: a completed task due today is excluded."""

    current_date = date.today()
    task = REPORT._replace(
        due=datetime.combine(current_date, time(12, 34, 56)),
    )
    todo.add(task)

    assert todo.today() == []


@needs_db
def test_today_excludes_two_completed_tasks_due_today(todo):
    """T-TODAY-07: two completed tasks due today, also excluded."""

    current_date = date.today()
    done = datetime.combine(current_date, time(10))
    first = GROCERIES._replace(
        due=datetime.combine(current_date, time(9)),
        done=done,
    )
    second = REPORT._replace(
        due=datetime.combine(current_date, time(11)),
        done=done,
    )
    todo.add(first)
    todo.add(second)

    assert todo.today() == []


@needs_db
def test_today_includes_only_unfinished_task_due_today(todo):
    """T-TODAY-08: a completed task does not hide an unfinished one."""

    current_date = date.today()
    unfinished = GROCERIES._replace(
        due=datetime.combine(current_date, time(9)),
    )
    finished = REPORT._replace(
        due=datetime.combine(current_date, time(11)),
    )
    todo.add(unfinished)
    todo.add(finished)

    assert todo.today() == [unfinished]


@needs_db
def test_today_returns_all_unfinished_tasks_due_today(todo):
    """T-TODAY-09: every unfinished task due today is returned."""

    current_date = date.today()
    first = GROCERIES._replace(
        due=datetime.combine(current_date, time(9)),
    )
    second = REPORT._replace(
        due=datetime.combine(current_date, time(11)),
        done=None,
    )
    todo.add(first)
    todo.add(second)

    assert set(todo.today()) == {first, second}
