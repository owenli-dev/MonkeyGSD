"""
test_delete.py

Tests for `ToDo.delete`. See docstring in `__init__.py`.
"""

import pytest

from src.todo import ToDo
from todo import GROCERIES, REPORT, all_tasks, db, needs_db, todo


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
