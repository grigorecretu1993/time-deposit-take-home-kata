# Verification record

## Architecture refactor from 5146604

Detached clean-worktree verification of committed revision `3ca6643` also passed: 35 unit and 15 integration invocations, zero failures/errors/skips, in 27.460 seconds. The temporary worktree was removed after execution.

Baseline clean verification passed with 25 unit and 15 integration invocations. After refactoring, ` .\mvnw.cmd -f java\pom.xml clean verify ` passed in 24.113 seconds: 35 unit/characterization and 15 PostgreSQL/HTTP tests, zero failures/errors/skips. The managed-state test observes one locked select plus one changed-row update; rollback, no-write and concurrent compounding tests also pass.

Temporary mutations actually executed and rejected by tests: allowing day 30 interest; replacing `new BigDecimal(double)` with `valueOf`; converting the exact principal through double; removing pessimistic locking. The last produced 1000.83 instead of 1001.66 after two concurrent calls. All mutations were restored before clean verification.

Started the packaged JAR against a fresh `time-deposit-refactor` Compose project, loaded demo SQL, and executed GET/POST/GET. Observed six initial 1000.00 balances, POST 204, final balances 1000.83/1000.00/1002.50/1000.00/1000.00/1004.17, identical withdrawal JSON, exactly the two OpenAPI paths, and Swagger 200 after redirect. Application and project container were stopped without removing the volume.

A separate read-only review checked the final production boundaries and found no material defect. Measurements count Java source files and nonblank source lines: production 18/432 before and 18/429 after; tests 5/679 before and 5/640 after. Direct Maven dependencies remain eight. Retrieval retains two mapping stages (entity to read view to HTTP DTO); updates retain one snapshot mapping and remove the intermediate updated-record mapping.

## Principal review follow-up

The subsequent review ran ` .\mvnw.cmd -f java\pom.xml clean verify ` successfully: 25 unit/characterization invocations and 15 PostgreSQL/HTTP tests, zero failures/errors/skips, in 24.183 seconds. A temporary mutation persisting original rather than calculated balances failed two application tests; it was restored before this clean run. The additional PostgreSQL test compares row versions to prove that ineligible, unknown, zero-principal and rounded-zero-interest deposits are not rewritten.

The packaged application was started with `java -jar java/target/time-deposit-kata-1.0-SNAPSHOT.jar` against a fresh Compose project. Demo GET/POST/GET produced the documented six balances, POST 204, unchanged withdrawal JSON, exactly the two OpenAPI paths, and Swagger 200 after redirect. The application and project container were stopped. A separate read-only Codex reviewer checked the numerical boundary, fake persistence immutability, policy guard and HTTP assertions. No new clean checkout run was performed in this follow-up; the earlier clean-worktree result below applies to its named commit.

## Baseline

- Original SHA: `c4ea3585e7dd0d4d902268cae83569ca512571b4`.
- Branch/remote: `main`, `origin` = `https://github.com/grigorecretu1993/time-deposit-take-home-kata.git`.
- Original Java command: Maven 3.9.11 downloaded to a temporary directory because `mvn` was not installed on `PATH`.
- Original result: 1 test, 0 failures/errors/skips, build success. The test was vacuous: it executed the calculator and asserted only `1 == 1`, so this was not evidence of business correctness.

## Environment used

- OS: Windows 11.
- Runtime JDK: Amazon Corretto 21.0.12.1; Maven compiles with `--release 17`.
- Maven Wrapper: 3.9.11.
- Docker Engine/CLI: 29.7.2 / 29.7.2.
- Docker Compose: 5.5.0.
- Testcontainers: 1.21.4 (Spring Boot dependency management).
- Test database observed: PostgreSQL 17.12 from the documented `postgres:17-alpine` image digest.

## Executed checks

` .\mvnw.cmd -f java\pom.xml clean verify ` completed successfully against a newly created Testcontainers database after the final targeted review:

- Unit/characterization invocations: 25.
- PostgreSQL/HTTP integration tests: 14.
- Failures: 0.
- Errors: 0.
- Skipped: 0.
- Flyway: V1 validated and applied to an empty schema.
- Hibernate: schema validation succeeded.
- Main-worktree clean verification time: 34.401 seconds.
- Detached clean-worktree verification of correction commit `fb4e6ca`: build success in 24.198 seconds with the same counts and no failures, errors, or skips. The temporary worktree was removed afterwards.

The suite verifies all eligibility boundaries, exact legacy rounding traps, mixed and repeated calls, object identity, unchanged fields, schema types/nullability/foreign key, decimal and date round-trips, empty/multiple withdrawals, exact preservation of large ineligible principals, legacy-rounded interest applied to an exact decimal principal, mixed updates, rollback on precision overflow, pessimistic lock conflict, serialized concurrent success, empty database behaviour, HTTP GET/POST/GET, unchanged withdrawals, generated OpenAPI paths/operations, and Swagger UI availability.

The persistence precision defect was reproduced before correction with real PostgreSQL: `1000000000000000.01` became `1000000000000000.00`, and updating the ineligible maximum `99999999999999999.99` raised a numeric-overflow error. The targeted run reported 9 tests with 1 failure and 1 error. After retaining the decimal principal and sharing the calculator's rounded-interest method, both regressions and an eligible large-principal case pass. An interest-bearing result that exceeds `NUMERIC(19,2)` still fails and rolls back the complete update by design.

Test-strength check actually executed: Student eligibility was temporarily mutated from `< 366` to `<= 366`. The boundary test failed at day 366 (`expected 1000.0`, `was 1002.5`). The mutation was restored and the complete suite passed.

## Manual runtime smoke test

Executed locally against the Compose PostgreSQL service after explicitly loading the isolated demo SQL:

- Compose configuration rendered successfully and PostgreSQL became healthy.
- Application startup applied/validated only production migration V1; the demo rows were not recorded in Flyway history.
- Initial GET: `200`; six ordered deposits at `1000.00`, with two withdrawals on deposit 1 and empty arrays on the others.
- POST: `204` with no body.
- Subsequent GET: `200`; balances were `1000.83`, `1000.00`, `1002.50`, `1000.00`, `1000.00`, and `1004.17` for IDs 1–6.
- Withdrawal JSON before and after POST was identical; database integration tests independently assert amount/date preservation.
- `/v3/api-docs`: `200`; paths were exactly `/api/time-deposits` (GET) and `/api/time-deposits/update-balances` (POST).
- `/swagger-ui.html`: direct response `302` to `/swagger-ui/index.html`; following the redirect returned `200`.

The final smoke test repeated these observations after the precision correction. The direct POST returned `204`, the generated contract still contained only GET `/api/time-deposits` and POST `/api/time-deposits/update-balances`, and Flyway history contained only version `1`. Demo safety was also exercised by placing withdrawal ID `1` on unrelated deposit `99`; running the demo script left its deposit ID, `77.77` amount, and date unchanged.

The exact temporary application process and Compose service were stopped afterwards. No volume or user data was deleted.

The exact README `spring-boot:run` command was also executed successfully and reached the OpenAPI endpoint before being stopped.
