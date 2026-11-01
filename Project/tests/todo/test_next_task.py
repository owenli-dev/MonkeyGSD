"""
test_next_task.py

Tests for `ToDo.next_task`. See docstring in `__init__.py`.
"""

from datetime import datetime
from unittest.mock import MagicMock

import pymysql
import pytest

from src.todo import Task, ToDo
from todo import GROCERIES, REPORT, all_tasks, db, needs_db, todo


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
