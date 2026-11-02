# To-Do application: Quickstart

1. Create `Project/src/.env` with your database credentials:
    ```dotenv
    SE101_DB_HOST=uw-se101-labs-mysql-db-uw-se101-labs.k.aivencloud.com
    SE101_DB_PORT=19294
    SE101_DB_USER=[YOUR WRITABLE USER]
    SE101_DB_PASSWORD=[YOUR PASSWORD]
    SE101_DB_NAME=team_11
    SE101_DB_CA=[/absolute/path/to/ca.pem]
    ```

2. Run
    ```sh
    python -m flask --app src.app init-db
    python -m flask --app src.app run
    ```

3. Open the local application at http://127.0.0.1:5000.

## Manual browser smoke test

A good manual smoke test is:

1. Initialize and start Flask using the above instructions.
2. Add a unique task due today and one due tomorrow; reload to check persistence.
3. Check All, Today, Tomorrow, and Next against those due dates.
4. Edit a type/date; complete a task and check it leaves filtered views.
5. Reopen it by clearing Completed in Edit.
6. Try a duplicate name and invalid form; confirm original data remains.
7. Open Delete and cancel, then confirm deletion and reload.
