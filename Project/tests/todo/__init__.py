"""
tests/todo/*.py

Unit- and integration-level tests for `todo.py`, the bottomest layer
of our To-Do application that abstracts away to-do logic and handles
database connections.

This file (`__init__.py`) groups together common fixtures, constants,
and helper functions used by the `test_*.py` files.

Database tests must run against YOUR OWN test database (for example
lab5_test on your own Aiven service), never the team database: the
`todo` fixture empties ToDoData before and after every test. They are
skipped when SE101_NO_DB=1, which check/check_local.py sets.
"""

import os
from datetime import datetime
from pathlib import Path

import pytest

from src.todo import Task, ToDo

SCHEMA = Path(__file__).resolve().parents[2] / "schema.sql"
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
    """Get every row of ToDoData as a Task (order not guaranteed)."""

    with db.connection.cursor() as cursor:
        cursor.execute("SELECT item, `type`, started, due, done FROM ToDoData")
        return [Task(**row) for row in cursor.fetchall()]
