"""Exercise the SQL boundary for the web interface's added read operations."""
from datetime import datetime
from pathlib import Path
from unittest.mock import MagicMock

import pymysql
import pytest

from src.app import create_app
from src.todo import Task, ToDo


@pytest.fixture
def connected():
    todo = ToDo()
    todo.connection = MagicMock()
    cursor = todo.connection.cursor.return_value.__enter__.return_value
    return todo, cursor


def test_all_tasks_maps_rows_and_requests_stable_order(connected):
    todo, cursor = connected
    task = Task("Example", "School", datetime(2026, 11, 1), datetime(2026, 11, 2), None)
    cursor.fetchall.return_value = [task._asdict()]
    assert todo.all_tasks() == [task]
    assert "ORDER BY due ASC, item ASC" in cursor.execute.call_args.args[0]


def test_lookup_is_parameterized_and_handles_missing(connected):
    todo, cursor = connected
    name = "a' OR 1=1; -- / café"
    cursor.fetchone.return_value = None
    assert todo.get_task(name) is None
    sql, parameters = cursor.execute.call_args.args
    assert name not in sql
    assert parameters == (name,)
    task = Task(name, "School", datetime(2026, 11, 1), datetime(2026, 11, 2), None)
    cursor.fetchone.return_value = task._asdict()
    assert todo.get_task(name) == task


@pytest.mark.parametrize("method,args", [("all_tasks", ()), ("get_task", ("name",))])
def test_reads_require_connection(method, args):
    with pytest.raises(ValueError, match="Not connected"):
        getattr(ToDo(), method)(*args)


@pytest.mark.parametrize("method,args", [("all_tasks", ()), ("get_task", ("name",))])
def test_reads_rollback_on_query_failure(connected, method, args):
    todo, cursor = connected
    cursor.execute.side_effect = pymysql.OperationalError(2013, "lost connection")
    with pytest.raises(pymysql.OperationalError):
        getattr(todo, method)(*args)
    todo.connection.rollback.assert_called_once()


def test_init_db_uses_nondestructive_packaged_schema():
    todo = MagicMock()
    app = create_app({"TESTING": True, "TODO_FACTORY": lambda: todo})
    result = app.test_cli_runner().invoke(args=["init-db"])
    assert result.exit_code == 0
    sql = todo.connection.cursor.return_value.__enter__.return_value.execute.call_args.args[0]
    assert sql == (Path(__file__).resolve().parents[1] / "schema.sql").read_text()
    assert "CREATE TABLE IF NOT EXISTS" in sql
    assert "DELETE" not in sql
    todo.connection.commit.assert_called_once()
    todo.close_db.assert_called_once()


def test_init_db_closes_after_failure():
    todo = MagicMock()
    todo.connect_db.side_effect = ValueError("private settings")
    app = create_app({"TESTING": True, "TODO_FACTORY": lambda: todo})
    result = app.test_cli_runner().invoke(args=["init-db"])
    assert result.exit_code != 0
    assert "private settings" not in result.output
    todo.close_db.assert_called_once()
