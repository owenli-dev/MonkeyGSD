"""HTTP workflows isolated from the shared team database."""
from datetime import date, datetime, timedelta

import pymysql
import pytest

from src.app import create_app
from src.todo import Task


class MemoryToDo:
    def __init__(self):
        self.tasks = {}
        self.opened = self.closed = 0

    def connect_db(self):
        self.opened += 1

    def close_db(self):
        self.closed += 1

    def all_tasks(self):
        return sorted(self.tasks.values(), key=lambda task: (task.due, task.item))

    def get_task(self, item):
        return self.tasks.get(item)

    def add(self, task):
        if task.item in self.tasks:
            raise ValueError("A task with that item string already exists")
        self.tasks[task.item] = task

    def update(self, task):
        if task.item not in self.tasks:
            raise ValueError("No task with that item string exists")
        self.tasks[task.item] = task

    def delete(self, task):
        del self.tasks[task.item]

    def today(self):
        return [t for t in self.tasks.values() if not t.done and t.due.date() == date.today()]

    def tomorrow(self):
        return [t for t in self.tasks.values() if not t.done and t.due.date() == date.today() + timedelta(days=1)]

    def next_task(self):
        return next((t for t in self.all_tasks() if not t.done), None)


@pytest.fixture
def web():
    store = MemoryToDo()
    app = create_app({"TESTING": True, "SECRET_KEY": "test", "TODO_FACTORY": lambda: store})
    client = app.test_client()
    client.get("/tasks/new")
    with client.session_transaction() as session:
        token = session["csrf_token"]
    return client, store, token


def fields(token, **changes):
    return dict({"csrf_token": token, "item": "Lab / report? & café", "type": "School",
                 "started": "2026-11-01T09:00", "due": "2026-11-02T17:00", "done": ""}, **changes)


def test_full_task_lifecycle(web):
    client, store, token = web
    data = fields(token)
    item = data["item"]
    assert client.post("/tasks/new", data=data).status_code == 302
    assert item in store.tasks
    assert client.get("/tasks/edit", query_string={"item": item}).status_code == 200
    assert client.post("/tasks/edit", data=fields(token, type="Work")).status_code == 302
    assert store.tasks[item].type == "Work"
    assert client.post("/tasks/complete", data={"csrf_token": token, "item": item}).status_code == 302
    done = store.tasks[item].done
    assert done is not None
    client.post("/tasks/complete", data={"csrf_token": token, "item": item})
    assert store.tasks[item].done == done
    assert client.post("/tasks/edit", data=data).status_code == 302
    assert store.tasks[item].done is None
    assert client.get("/tasks/delete", query_string={"item": item}).status_code == 200
    assert item in store.tasks  # confirmation is read-only
    assert client.post("/tasks/delete", data={"csrf_token": token, "item": item}).status_code == 302
    assert not store.tasks
    assert store.opened == store.closed


def test_filters_include_only_expected_tasks(web):
    client, store, token = web
    today = datetime.combine(date.today(), datetime.min.time())
    for name, delta, done in [("overdue", -1, None), ("today-task", 0, None),
                              ("tomorrow-task", 1, None), ("finished", 0, today), ("later", 5, None)]:
        store.add(Task(name, "School", today, today + timedelta(days=delta), done))
    for view, present, absent in [
        ("today", "today-task", ["tomorrow-task", "overdue", "finished", "later"]),
        ("tomorrow", "tomorrow-task", ["today-task", "overdue", "finished", "later"]),
        ("next", "overdue", ["today-task", "tomorrow-task", "finished", "later"]),
    ]:
        response = client.get("/", query_string={"view": view})
        assert response.status_code == 200
        assert f"<td>{present}</td>" in response.text
        for name in absent:
            assert f"<td>{name}</td>" not in response.text
    assert "<td>finished</td>" in client.get("/").text


@pytest.mark.parametrize("changes", [{"item": " "}, {"item": "x" * 256}, {"type": ""},
    {"type": "x" * 256}, {"started": ""}, {"due": "invalid"}, {"done": "invalid"},
    {"due": "2026-11-01T12:00+01:00"}, {"due": "0001-01-01T12:00"}])
def test_invalid_forms_preserve_input_without_writing(web, changes):
    client, store, token = web
    response = client.post("/tasks/new", data=fields(token, **changes))
    assert response.status_code == 400
    assert 'role="alert"' in response.text
    assert not store.tasks


def test_duplicate_keeps_original(web):
    client, store, token = web
    client.post("/tasks/new", data=fields(token))
    response = client.post("/tasks/new", data=fields(token, type="Different"))
    assert response.status_code == 400
    assert "already exists" in response.text
    assert next(iter(store.tasks.values())).type == "School"


@pytest.mark.parametrize("path", ["/tasks/new", "/tasks/edit", "/tasks/delete", "/tasks/complete"])
@pytest.mark.parametrize("token", ["", "wrong", "é"])
def test_invalid_csrf_rejected(web, path, token):
    client, store, _ = web
    assert client.post(path, data=fields(token)).status_code == 400
    assert not store.tasks


def test_missing_task_and_invalid_view(web):
    client, _, _ = web
    assert client.get("/tasks/edit?item=missing").status_code == 404
    assert client.get("/tasks/delete?item=missing").status_code == 404
    assert client.get("/?view=invalid").status_code == 400
    assert client.get("/tasks/complete").status_code == 405


def test_empty_views(web):
    client, _, _ = web
    for view in ("all", "today", "tomorrow", "next"):
        response = client.get("/", query_string={"view": view})
        assert response.status_code == 200
        assert "No tasks in this view" in response.text


def test_html_is_escaped(web):
    client, _, token = web
    client.post("/tasks/new", data=fields(token, item="<script>alert(1)</script>"))
    response = client.get("/")
    assert "<script>" not in response.text
    assert "&lt;script&gt;" in response.text


@pytest.mark.parametrize("failure", [ValueError("missing secret settings"), pymysql.OperationalError(2003, "private host")])
def test_connection_failure_is_safe_and_closed(web, failure):
    client, store, _ = web
    def fail():
        store.opened += 1
        raise failure
    store.connect_db = fail
    response = client.get("/")
    assert response.status_code == 503
    assert "private host" not in response.text
    assert "missing secret" not in response.text
    assert store.opened == store.closed


def test_query_failure_closes_connection(web):
    client, store, _ = web
    def fail():
        raise pymysql.OperationalError(2013, "private details")
    store.all_tasks = fail
    response = client.get("/")
    assert response.status_code == 503
    assert "private details" not in response.text
    assert store.opened == store.closed
