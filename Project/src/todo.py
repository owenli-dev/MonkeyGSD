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
from datetime import datetime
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
        self.tasks: list[Task] = []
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
        )

    def close_db(self) -> None:
        """Close the database connection."""

        if self.connection:
            self.connection.close()

        self.connection = None

    def _create_test_db_table(self) -> None:
        """
        Create the ToDoDataTest table if it does not already exist.
        Used strictly for testing.
        """

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    CREATE TABLE IF NOT EXISTS ToDoDataTest (
                        item VARCHAR(255) PRIMARY KEY,
                        `type` VARCHAR(255),
                        started DATETIME,
                        due DATETIME,
                        done DATETIME
                    )
                    """
                )

        except Exception:
            raise  # unknown database error occurred

    def _drop_test_db_table(self) -> None:
        """
        Drop the ToDoDataTest table if it exists.
        Used strictly for testing.
        """

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    DROP TABLE IF EXISTS ToDoDataTest
                    """
                )

        except Exception:
            raise  # unknown database error occurred

    def _get_all_tasks_from_test_table(self) -> list[Task]:
        """
        Get all tasks as a list (order not guaranteed) from the
        ToDoDataTest table. Used strictly for testing.
        """

        if self.connection is None:
            raise ValueError("Not connected to the database")

        try:
            with self.connection.cursor() as cursor:
                cursor.execute(
                    """-- sql
                    SELECT * FROM ToDoData
                    """
                )
                rows = cursor.fetchall()

            tasks = [
                Task(
                    row["item"], row["type"],
                    row["started"], row["due"], row["done"]
                )
                for row in rows
            ]

            return tasks

        except Exception:
            raise  # unknown database error occurred
