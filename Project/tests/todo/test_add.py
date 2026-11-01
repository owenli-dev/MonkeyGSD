"""
test_add.py

Tests for `ToDo.add`. See docstring in `__init__.py`.
"""

from datetime import datetime

import pytest

from src.todo import ToDo
from todo import GROCERIES, REPORT, all_tasks, db, needs_db, todo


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
