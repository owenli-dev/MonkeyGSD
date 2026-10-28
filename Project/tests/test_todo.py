"""
test_todo.py

Unit- and integration-level tests for `todo.py`, the bottomest layer
of our To-Do application that abstracts away to-do logic and handles
database connections.
"""

import os
from datetime import datetime

import pytest

from src.todo import Task


def test_dummy():
    task = Task("Buy groceries", "Shopping", datetime(2026, 9, 23), datetime(2026, 9, 24), None)
    assert task.item == "Buy groceries"
