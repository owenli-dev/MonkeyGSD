"""
todo.py

The backest of ends for our To-Do application. The bottomest layer
that abstracts away to-do logic and handles database connections.
Exposes a ToDo class with a public interface corresponding to the six
requisite functions (add, update, delete, next_task, today, tomorrow),
in addition to helper methods that initialise the database connection,
etc. The Flask backend instantiates an object from the ToDo class to
persist changes into the database.
"""

import os
from datetime import date, datetime, timedelta
from pathlib import Path
from typing import NamedTuple

import pymysql
from dotenv import load_dotenv


class Task(NamedTuple):
    item: str
    type: str
    started: datetime
    due: datetime
    done: datetime | None


class ToDo:
    """
    An abstraction of the database connection. This class exposes a
    public interface corresponding to the six requisite functions
    (add, update, delete, next_task, today, tomorrow), in addition to
    helper methods that initialise the database connection, etc.
    """

    def __init__(self) -> None:
        self.connection: pymysql.Connection | None = None

    def add(self, task: Task) -> None:
        """Add a task. The item must not already exist."""

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    INSERT INTO ToDoData (item, `type`, started, due, done)
                    VALUES (%s, %s, %s, %s, %s)
                    """,
                    task,
                )
                self.connection.commit()

        except pymysql.err.IntegrityError as error:
            self.connection.rollback()

            if error.args and error.args[0] == pymysql.constants.ER.DUP_ENTRY:
                raise ValueError(
                    "A task with that item string already exists"
                ) from error

            raise  # unknown database error occurred

        except Exception:
            self.connection.rollback()
            raise  # unknown database error occurred

    def update(self, task: Task) -> None:
        """Update an existing task, matched by its item. The item must
        already exist; its type, started, due and done are replaced."""

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                # MySQL's UPDATE row count only counts rows that actually
                # changed, so updating a task with identical values would
                # report 0 and look like a missing task. Check that the item
                # exists first (and lock the row) instead.
                cursor.execute(
                    """-- sql
                    SELECT item FROM ToDoData WHERE item = %s FOR UPDATE
                    """,
                    (task.item,),
                )

                if cursor.fetchone() is None:
                    raise ValueError("No task with that item string exists")

                cursor.execute(
                    """-- sql
                    UPDATE ToDoData
                    SET `type` = %s, started = %s, due = %s, done = %s
                    WHERE item = %s
                    """,
                    (task.type, task.started, task.due, task.done, task.item),
                )
                self.connection.commit()

        except Exception:
            self.connection.rollback()
            raise  # includes the ValueError above, after releasing the lock

    def delete(self, task: Task) -> None:
        """Delete an existing task, matched by its item. The item must
        already exist."""

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    SELECT item FROM ToDoData WHERE item = %s FOR UPDATE
                    """,
                    (task.item,),
                )

                if cursor.fetchone() is None:
                    raise ValueError("No task with that item string exists")

                cursor.execute(
                    """-- sql
                    DELETE FROM ToDoData WHERE item = %s
                    """,
                    (task.item,),
                )
                self.connection.commit()

        except Exception:
            self.connection.rollback()
            raise  # includes the ValueError above, after releasing the lock

    def next_task(self) -> Task | None:
        """Return the next upcoming unfinished task (earliest due date),
        or None if no unfinished tasks exist."""

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    SELECT item, `type`, started, due, done
                    FROM ToDoData
                    WHERE done IS NULL
                    ORDER BY due ASC
                    LIMIT 1
                    """
                )

                row = cursor.fetchone()

                if row is None:
                    return None

                return Task(**row)

        except Exception:
            self.connection.rollback()
            raise

    def all_tasks(self) -> list[Task]:
        """Return all tasks, including completed tasks, in due-date order."""
        if self.connection is None:
            raise ValueError("Not connected to the database")
        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    "SELECT item, `type`, started, due, done FROM ToDoData "
                    "ORDER BY due ASC, item ASC"
                )
                return [Task(**row) for row in cursor.fetchall()]
        except Exception:
            self.connection.rollback()
            raise

    def get_task(self, item: str) -> Task | None:
        """Look up a task by its unique item string."""
        if self.connection is None:
            raise ValueError("Not connected to the database")
        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    "SELECT item, `type`, started, due, done FROM ToDoData "
                    "WHERE item = %s", (item,),
                )
                row = cursor.fetchone()
                return Task(**row) if row else None
        except Exception:
            self.connection.rollback()
            raise

    def _get_tasks_due_by(self, due_date: date) -> list[Task]:
        """Return unfinished tasks due on the given calendar date."""

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    SELECT item, `type`, started, due, done
                    FROM ToDoData
                    WHERE done IS NULL AND DATE(due) = %s
                    """,
                    (due_date,),
                )
                return [Task(**row) for row in cursor.fetchall()]

        except Exception:
            self.connection.rollback()
            raise

    def today(self) -> list[Task]:
        """Return unfinished tasks due today, or an empty list if none."""

        return self._get_tasks_due_by(date.today())

    def tomorrow(self) -> list[Task]:
        """Return unfinished tasks due tomorrow."""

        return self._get_tasks_due_by(date.today() + timedelta(days=1))

    def connect_db(self) -> None:
        """Connect to DB using credentials from the environment."""

        load_dotenv(Path(__file__).resolve().parent / ".env")

        missing_env_fields = [
            field for field in
            (
                "SE101_DB_HOST",
                "SE101_DB_PORT",
                "SE101_DB_USER",
                "SE101_DB_PASSWORD",
                "SE101_DB_NAME",
            )
            if not os.environ.get(field)
        ]

        if missing_env_fields:
            raise ValueError(
                "Not set in the environment: "
                + ", ".join(missing_env_fields)
            )

        # A connection over the network must be encrypted, and TLS
        # needs the CA certificate that proves the server is the one
        # you think it is.
        ca = os.environ.get("SE101_DB_CA")
        if not ca:
            raise ValueError(
                "SE101_DB_CA is not set. A connection over the network "
                "must be encrypted: download ca.pem from the Aiven "
                "service page and set the environment variable "
                "SE101_DB_CA to its full path."
            )

        self.connection = pymysql.connect(
            host=os.environ["SE101_DB_HOST"],
            port=int(os.environ["SE101_DB_PORT"]),
            user=os.environ["SE101_DB_USER"],
            password=os.environ["SE101_DB_PASSWORD"],
            database=os.environ["SE101_DB_NAME"],
            ssl={"ca": ca},
            cursorclass=pymysql.cursors.DictCursor,
            connect_timeout=10,
            read_timeout=10,
            write_timeout=10,
        )

    def close_db(self) -> None:
        """Close the database connection."""

        if self.connection:
            self.connection.close()

        self.connection = None
