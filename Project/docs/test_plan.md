# Test Plan — Team 11

## Scope

Existing tests cover the six backend operations. Flask tests exercise the actual
request handlers, templates, forms, and sessions against an in-memory service.
They cover R1–R7, empty states, validation, duplicates, completion/reopening,
confirmation, CSRF rejection, HTML escaping, missing tasks, database outages, and
connection cleanup. Service tests cover new read queries and CLI initialization.

The existing MySQL suite checks persistence, rollback, and filtering against a
disposable database. Manual browser checks cover usability and reload persistence.

## Exclusions

Public hosting, authentication, reminders, and timezone conversion are outside
scope. Isolated web tests do not prove TLS/network connectivity or real MySQL
behavior. Manual keyboard checks and live measurement of the 100-task performance
target remain required.

## Criteria and environment

Local checks require Python 3.10+ and installed test dependencies. Integration
checks require a disposable MySQL database, CA certificate, and writable credentials;
never run them on the shared list. See how-to-run-tests.md.

Release requires passing local and live integration suites, the browser smoke
test, no known data-loss/core-workflow defects, and independent team review. No
coverage percentage is claimed without measurement. Record actual implementation,
test, and review ownership in the merge request under the role-rotation rule.
