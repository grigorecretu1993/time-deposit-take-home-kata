# Verification record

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

` .\mvnw.cmd -f java\pom.xml clean verify ` completed successfully against a newly created Testcontainers database:

- Unit/characterization invocations: 24.
- PostgreSQL/HTTP integration tests: 11.
- Failures: 0.
- Errors: 0.
- Skipped: 0.
- Flyway: V1 validated and applied to an empty schema.
- Hibernate: schema validation succeeded.

The suite verifies all eligibility boundaries, exact legacy rounding traps, mixed and repeated calls, object identity, unchanged fields, schema types/nullability/foreign key, decimal and date round-trips, empty/multiple withdrawals, mixed updates, rollback on precision overflow, pessimistic lock conflict, empty database behaviour, HTTP GET/POST/GET, unchanged withdrawals, generated OpenAPI paths/operations, and Swagger UI availability.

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
- `/swagger-ui.html`: `200`.

The exact temporary application process and Compose service were stopped afterwards. No volume or user data was deleted.

The exact README `spring-boot:run` command was also executed successfully and reached the OpenAPI endpoint before being stopped.
