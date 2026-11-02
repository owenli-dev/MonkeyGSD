"""Server-rendered Flask interface for the MySQL ToDo service."""

import hmac
import os
import secrets
from datetime import datetime
from pathlib import Path

import click
import pymysql
from dotenv import load_dotenv
from flask import (
    Flask, abort, flash, g, redirect, render_template, request, session, url_for,
)

from .todo import Task, ToDo


def create_app(test_config=None):
    load_dotenv(Path(__file__).with_name(".env"))
    app = Flask(__name__)
    app.config.from_mapping(
        SECRET_KEY=os.environ.get("SE101_SECRET_KEY") or secrets.token_hex(32),
        SESSION_COOKIE_HTTPONLY=True,
        SESSION_COOKIE_SAMESITE="Lax",
        MAX_CONTENT_LENGTH=16 * 1024,
        TODO_FACTORY=ToDo,
    )
    if test_config:
        app.config.update(test_config)

    def service():
        if "todo" not in g:
            g.todo = app.config["TODO_FACTORY"]()
            try:
                g.todo.connect_db()
            except (pymysql.Error, ValueError, OSError):
                app.logger.exception("Database connection failed")
                abort(503)
        return g.todo

    @app.teardown_appcontext
    def close_service(error=None):
        todo = g.pop("todo", None)
        if todo is not None:
            todo.close_db()

    @app.context_processor
    def csrf_context():
        if "csrf_token" not in session:
            session["csrf_token"] = secrets.token_hex(32)
        return {"csrf_token": session["csrf_token"]}

    @app.before_request
    def protect_forms():
        if request.method == "POST":
            expected = session.get("csrf_token", "")
            supplied = request.form.get("csrf_token", "")
            if not expected or not hmac.compare_digest(expected.encode(), supplied.encode()):
                abort(400, description="The form expired. Reload the page and try again.")

    @app.errorhandler(pymysql.Error)
    def database_error(error):
        app.logger.exception("Database operation failed")
        return render_template("error.html", message="The database is unavailable. Please try again later."), 503

    @app.errorhandler(503)
    def unavailable(error):
        return render_template("error.html", message="Cannot connect to the database. Check the database settings and try again."), 503

    @app.errorhandler(400)
    @app.errorhandler(404)
    @app.errorhandler(413)
    def request_error(error):
        return render_template("error.html", message=error.description), error.code

    def find_task():
        task = service().get_task(request.values.get("item", ""))
        if task is None:
            abort(404, description="That task no longer exists.")
        return task

    @app.get("/")
    def index():
        view = request.args.get("view", "all")
        if view not in {"all", "today", "tomorrow", "next"}:
            abort(400, description="Choose All, Today, Tomorrow, or Next.")
        todo = service()
        if view == "next":
            task = todo.next_task()
            tasks = [task] if task else []
        elif view == "all":
            tasks = todo.all_tasks()
        else:
            tasks = sorted(getattr(todo, view)(), key=lambda task: (task.due, task.item))
        return render_template("index.html", tasks=tasks, view=view)

    def task_form(existing=None):
        values = existing._asdict() if existing else {
            "item": "", "type": "", "started": datetime.now().replace(second=0, microsecond=0),
            "due": "", "done": "",
        }
        errors = []
        if request.method == "POST":
            values = {key: request.form.get(key, "").strip() for key in Task._fields}
            if existing:
                values["item"] = existing.item
            for key, label in (("item", "Task name"), ("type", "Type")):
                if not values[key] or len(values[key]) > 255:
                    errors.append(f"{label} must contain 1 to 255 characters.")
            dates = {}
            for key in ("started", "due", "done"):
                try:
                    dates[key] = datetime.fromisoformat(values[key]) if values[key] else None
                    if key != "done" and dates[key] is None:
                        raise ValueError
                    if dates[key] and dates[key].tzinfo is not None:
                        raise ValueError
                    if dates[key] and dates[key].year < 1000:
                        raise ValueError
                except ValueError:
                    errors.append(f"Enter a valid local date and time for {key}.")
            if not errors:
                task = Task(values["item"], values["type"], **dates)
                try:
                    if existing:
                        service().update(task)
                    else:
                        service().add(task)
                except ValueError as error:
                    errors.append(str(error))
                else:
                    flash("Task updated." if existing else "Task added.")
                    return redirect(url_for("index"))
        return render_template("form.html", values=values, errors=errors, editing=existing is not None), 400 if errors else 200

    @app.route("/tasks/new", methods=["GET", "POST"])
    def add_task():
        return task_form()

    @app.route("/tasks/edit", methods=["GET", "POST"])
    def edit_task():
        return task_form(find_task())

    @app.route("/tasks/delete", methods=["GET", "POST"])
    def delete_task():
        task = find_task()
        if request.method == "POST":
            try:
                service().delete(task)
            except ValueError:
                abort(404, description="That task no longer exists.")
            flash("Task deleted.")
            return redirect(url_for("index"))
        return render_template("delete.html", task=task)

    @app.post("/tasks/complete")
    def complete_task():
        task = find_task()
        # Completing twice preserves the original completion date.
        if task.done is None:
            try:
                service().update(task._replace(done=datetime.now().replace(microsecond=0)))
            except ValueError:
                abort(404, description="That task no longer exists.")
        flash("Task marked complete.")
        return redirect(url_for("index"))

    @app.cli.command("init-db")
    def init_db():
        """Create the task table without deleting existing tasks."""
        todo = app.config["TODO_FACTORY"]()
        try:
            todo.connect_db()
            with todo.connection.cursor() as cursor:
                cursor.execute(Path(__file__).with_name("schema.sql").read_text())
            todo.connection.commit()
        except (pymysql.Error, ValueError, OSError) as error:
            raise click.ClickException("Could not initialize the database. Check your settings and connection.") from error
        finally:
            todo.close_db()
        click.echo("Task table is ready.")

    return app
