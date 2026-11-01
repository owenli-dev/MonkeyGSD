"""
test_update.py

Tests for `ToDo.update`. See docstring in `__init__.py`.
"""

from datetime import datetime

import pytest

from src.todo import ToDo
from todo import GROCERIES, REPORT, all_tasks, db, needs_db, todo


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
