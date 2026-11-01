# Running tests

From the repository root install with `python -m pip install -e './Project[test]'`,
then change into `Project/`.

## Safe local suite

```sh
SE101_NO_DB=1 python -m pytest -q
```

Web workflow tests use an in-memory service. Live database tests are skipped.
Run web tests alone with `python -m pytest tests/test_web.py -q`.

## MySQL integration tests

Use a disposable database, never `team_11`: existing fixtures delete all rows in
ToDoData before and after each test. They explicitly refuse `team_11`; ensure
any other selected database also contains no important data.

Set SE101_DB_HOST, SE101_DB_PORT, SE101_DB_USER, SE101_DB_PASSWORD, SE101_DB_NAME,
and SE101_DB_CA for that database. Environment variables override `src/.env`.
Unset SE101_NO_DB, then run `python -m pytest -q`. Fixtures create the table.

## Manual browser smoke test

1. Initialize and start Flask following the README.
2. Add a unique task due today and one due tomorrow; reload to check persistence.
3. Check All, Today, Tomorrow, and Next against those due dates.
4. Edit a type/date; complete a task and check it leaves filtered views.
5. Reopen it by clearing Completed in Edit.
6. Try a duplicate name and invalid form; confirm original data remains.
7. Open Delete and cancel, then confirm deletion and reload.

Independent review and live MySQL/browser verification are required before release.
