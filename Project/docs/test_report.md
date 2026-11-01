# Test Report — Team 11

The Flask implementation passes the isolated local suite. Release readiness still
requires live MySQL integration, browser checks, and independent team review.

## Results

Validation during frontend implementation:

| Category | Passed | Skipped | Notes |
|---|---|---|---|
| Flask HTTP workflow tests | 31 | 0 | Real Flask handlers/templates/sessions with an in-memory service |
| New service/CLI boundary tests | 8 | 0 | Mocked SQL connection; includes cleanup and non-destructive initialization |
| Existing backend checks | 6 | 41 | Live MySQL cases intentionally skipped with SE101_NO_DB=1 |
| Total | 45 | 41 | No failures |

Command from Project/: `SE101_NO_DB=1 python -m pytest -q`.

Editable installation and regular wheel creation succeeded without fetching
additional dependencies. The wheel was inspected for all templates, CSS, the app
module, and packaged schema. Flask route discovery succeeded. `git diff --check`
passed. No live database was initialized or modified during validation.

## Coverage and limitations

The automated web suite covers create/edit/complete/reopen/delete, all four list
views, empty lists, invalid fields, duplicates, special characters in task names,
HTML escaping, CSRF rejection, missing tasks, connection/query failures, and
connection cleanup. Service tests check parameterized lookups and CLI setup.
No line-coverage percentage was collected.

The in-memory service cannot prove actual MySQL persistence, date queries, TLS,
or network behavior. The existing database tests must run against a disposable
test database. Browser/keyboard checks, the 100-task performance target, and
independent team review have not been performed. No known local-suite failures
remain; these unverified areas prevent a complete release claim.

## Smoke and regression checks

Follow the manual smoke test in how-to-run-tests.md. For regression, run the safe
local suite, then the full suite against a disposable MySQL database, then the
browser smoke test. Never run destructive test fixtures on the team database.

## Recommendation

Ready for team review and live integration verification. Before release, record
actual test/review ownership, AI-use disclosure, and remaining course deliverables
in the merge request and team backlog. No independent review or team sign-off is
claimed by this report.
