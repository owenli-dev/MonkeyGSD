"""
test_today.py

Tests for `ToDo.today`. See docstring in `__init__.py`.

Decisions carried over from earlier labs: only the date part of `due`
matters (any time of day today counts), and nothing due today is an
empty list, not None and not an exception.
"""

from datetime import date, datetime, time, timedelta

import pytest

from src.todo import ToDo
from todo import GROCERIES, REPORT, db, needs_db, todo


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
