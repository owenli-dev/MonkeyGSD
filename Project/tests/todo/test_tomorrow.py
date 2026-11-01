"""
test_tomorrow.py

Tests for `ToDo.tomorrow`. See docstring in `__init__.py`.

Decisions carried over from earlier labs: only the date part of `due`
matters (any time of day tomorrow counts), and nothing due tomorrow is
an empty list, not None and not an exception.
"""

from datetime import date, datetime, time, timedelta

import pytest

from src.todo import Task, ToDo
from todo import all_tasks, db, needs_db, todo

TODAY = date.today()
TOMORROW = TODAY + timedelta(days=1)


def at(day, hour, minute=0):
    """A datetime on `day` at hour:minute."""

    return datetime.combine(day, time(hour, minute))


def task(item, due, done=None):
    """A Task started yesterday with the given due and done."""

    return Task(item, "Test", at(TODAY - timedelta(days=1), 9), due, done)


def test_tomorrow_without_connection_raises():
    """T-TMR-01, tomorrow(): calling tomorrow() before connect_db()
    raises ValueError, like the other functions."""

    db = ToDo()
    with pytest.raises(ValueError, match="Not connected"):
        db.tomorrow()


@needs_db
def test_tomorrow_empty_table_returns_empty_list(todo):
    """T-TMR-02, tomorrow(): with no tasks at all, the answer is an
    empty list (not None, no exception)."""

    assert todo.tomorrow() == []


@needs_db
def test_tomorrow_returns_unfinished_task_due_tomorrow(todo):
    """T-TMR-03, tomorrow(): an unfinished task due tomorrow is
    returned, as a Task with all five fields intact."""

    t = task("Due tomorrow", at(TOMORROW, 17))
    todo.add(t)

    assert todo.tomorrow() == [t]


@needs_db
def test_tomorrow_any_time_of_day_counts(todo):
    """T-TMR-04, tomorrow(): only the date matters, so tasks due at the
    first minute, midday and the last minute of tomorrow all count."""

    early = task("Early", at(TOMORROW, 0, 0))
    noon = task("Noon", at(TOMORROW, 12, 0))
    late = task("Late", at(TOMORROW, 23, 59))
    for t in (early, noon, late):
        todo.add(t)

    assert sorted(todo.tomorrow()) == sorted([early, noon, late])


@needs_db
def test_tomorrow_ignores_finished_tasks(todo):
    """T-TMR-05, tomorrow(): a task due tomorrow that is already done
    is not returned."""

    todo.add(task("Already done", at(TOMORROW, 10), done=at(TODAY, 8)))

    assert todo.tomorrow() == []


@needs_db
def test_tomorrow_ignores_other_days(todo):
    """T-TMR-06, tomorrow(): unfinished tasks due yesterday, today
    (even late tonight) or the day after tomorrow are not returned."""

    for t in (
        task("Yesterday", at(TODAY - timedelta(days=1), 17)),
        task("Today late", at(TODAY, 23, 59)),
        task("Day after", at(TOMORROW + timedelta(days=1), 0, 0)),
    ):
        todo.add(t)

    assert todo.tomorrow() == []


@needs_db
def test_tomorrow_picks_only_matching_tasks_from_a_mix(todo):
    """T-TMR-07, tomorrow(): from a mix of tasks, exactly the unfinished
    ones due tomorrow come back, and the table itself is not changed."""

    wanted = task("Wanted", at(TOMORROW, 9))
    others = [
        task("Done tomorrow", at(TOMORROW, 9), done=at(TODAY, 7)),
        task("Due today", at(TODAY, 18)),
        task("Due next week", at(TODAY + timedelta(days=7), 9)),
    ]
    for t in [wanted, *others]:
        todo.add(t)

    assert todo.tomorrow() == [wanted]
    assert sorted(all_tasks(todo)) == sorted([wanted, *others])
