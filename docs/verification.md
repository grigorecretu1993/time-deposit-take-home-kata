# Verification record

## Baseline

- Original upstream SHA: `c4ea3585e7dd0d4d902268cae83569ca512571b4`.
- Personal fork: `https://github.com/grigorecretu1993/time-deposit-take-home-kata.git`.
- The original Java build passed one test with no failures, errors, or skips. That test asserted only `1 == 1`; it was not evidence that the calculator was correct.
- In the pre-consolidation development history, revision `f4fcf5479bcb92c37727a5bc755eac4e53d3af00` passed 35 unit/characterization and 15 PostgreSQL/HTTP invocations. Production contained 18 Java files and 429 physical lines; tests contained 5 Java files and 640 physical lines. The POM declared eight direct dependencies.

## Pre-consolidation verification history

The commit identifiers in this section belong to the development history that preceded the eight-commit submission history. They remain legitimate records of commands actually executed and are preserved by the `submission-ready` recovery branch and the local backup branch; they are not presented as tests of rewritten commit identifiers.

Environment used on Windows 11:

- Amazon Corretto 21.0.12.1; Maven compiles with `--release 17`.
- Maven Wrapper 3.9.11.
- Docker Engine and CLI 29.7.2; Docker Compose 5.5.0.
- Testcontainers 1.21.4.
- PostgreSQL 17.12 from the pinned `postgres:17-alpine` image.

The command below completed successfully against a fresh Testcontainers database:

```powershell
.\mvnw.cmd -f java\pom.xml clean verify
```

Observed results:

- 36 unit/characterization invocations.
- 13 PostgreSQL/HTTP integration invocations.
- Zero failures, errors, or skipped tests.
- Flyway V1 validated and applied to an empty schema.
- Hibernate schema validation succeeded.
- Main-worktree execution time: 27.737 seconds.
- A detached clean checkout of committed revision `3201e54` also completed `clean verify` successfully with the same 36/13 counts and no failures, errors, or skips; the temporary worktree was removed afterwards.

## Consolidated-main acceptance verification

On 2026-11-28, a fresh acceptance run was executed from the consolidated `main` based on published revision `9cca3f3450bdb59179b0f66c27a84d013a1facc1`, after applying only the four non-executable compatibility comments destined for the ninth commit:

```powershell
.\mvnw.cmd -f java\pom.xml clean verify
```

Actual results:

- 36 unit/characterization invocations.
- 13 PostgreSQL/HTTP integration invocations; 49 total.
- Zero failures, errors, or skipped tests.
- Flyway V1 validated and applied to a fresh PostgreSQL 17.12 schema.
- Hibernate schema validation succeeded.
- Build success in 35.685 seconds.

The final suite has 18 production Java files / 433 physical lines (including the four compatibility comments) and 8 test Java files / 680 physical lines. The three-file increase separates schema, persistence, and concurrency responsibilities; the test-line increase provides a focused fixture and removes SQL from business scenarios. Direct dependencies remain eight. Two brittle, overlapping tests were removed: PostgreSQL `xmin` inspection and an exact Hibernate statement count. No-update commands are now asserted at the application port, while persisted behaviour, rollback, and real locking remain covered by PostgreSQL tests.

The suite covers calculator boundaries and legacy arithmetic; identity and unchanged fields; exact decimal principal preservation; repeated compounding; schema types, nullability, keys, dates, and amounts; deposits with zero or multiple withdrawals; deterministic retrieval; precision overflow and transaction rollback; serialized concurrent requests; complete GET/POST/GET responses; exactly two OpenAPI operations; and Swagger availability.

`mvn dependency:analyze` completed successfully. It reported the expected false positives caused by Spring Boot starter aggregation (starter dependencies labelled unused and their transitive APIs labelled undeclared); no direct dependency was added or removed on that basis.

## Targeted regression and mutation evidence

The persistence precision defect was reproduced before correction with real PostgreSQL: an ineligible `1000000000000000.01` principal became `1000000000000000.00`, while the maximum `NUMERIC(19,2)` principal overflowed despite being ineligible. The current implementation preserves the exact decimal principal, applies the calculator's shared legacy-rounded interest, and rolls back the entire transaction when an eligible result exceeds the column precision.

Useful temporary mutations actually executed and then restored include:

- Allowing Basic interest on day 30: the boundary characterization failed.
- Extending Student eligibility through day 366: the boundary characterization failed.
- Replacing `new BigDecimal(double)` with `BigDecimal.valueOf(double)`: rounding compatibility tests failed.
- Converting the exact persisted principal through `double`: precision tests failed.
- Removing pessimistic locking: the concurrency test observed one cycle (`1000.83`) instead of two (`1001.66`).
- Persisting update identifiers as `id + 1`: two application tests failed with the exact unexpected update commands.

No mutation remains in the source tree.

## Runtime and demo verification

After the fresh acceptance build, its packaged JAR was started against a new task-specific Compose PostgreSQL service and the documented demo script was loaded. Actual observations:

- Initial GET: `200`, six ordered deposits, all balances `1000.00`, two withdrawals on deposit 1, and empty withdrawal arrays elsewhere.
- POST: `204` with an empty body.
- Subsequent GET: `200`, balances `1000.83`, `1000.00`, `1002.50`, `1000.00`, `1000.00`, and `1004.17` for IDs 1–6.
- Withdrawal JSON was identical before and after the update.
- `/v3/api-docs`: `200`, with only `/api/time-deposits` and `/api/time-deposits/update-balances`.
- The generated contract contained exactly two business operations: GET and POST on those paths.
- `/swagger-ui.html`: `200` after redirect handling.

Demo rollback safety was exercised by assigning withdrawal ID 1 to unrelated deposit 99 before loading the script. `psql` exited with code 3 on the duplicate key, and the unrelated row remained exactly `99:1:77.77:2026-11-28`; no demo rows were partially committed.

The application and task-specific container were stopped afterwards. The named volume was not deleted.

## Remaining numerical limitation

Interest is deliberately calculated with the legacy `double` expression and `new BigDecimal(double)` rounding order. This preserves compatibility but retains the legacy approximation when calculating interest on very large principals. The rounded interest is added to the original decimal principal, so zero interest and unchanged deposits do not lose stored precision. An interest-bearing result outside `NUMERIC(19,2)` fails and rolls back atomically.
