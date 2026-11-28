# Repository engineering rules

## Scope and authority

- The root `README.md`, the unchanged `org.ikigaidigital.TimeDeposit` API, and the characterized legacy calculator behaviour are authoritative.
- Work on the Java implementation only. Keep the other language examples and the original exercise instructions.
- Provide exactly two business operations: `GET /api/time-deposits` and `POST /api/time-deposits/update-balances`. Swagger/OpenAPI resources are documentation infrastructure, not business operations.
- Use Java 17+, Maven, Spring Boot, Spring Web, Spring Data JPA, PostgreSQL, Flyway, springdoc-openapi, JUnit 5, AssertJ, and Testcontainers. Add no dependency without an implemented need.
- Never push to, open a pull request against, or otherwise modify the upstream Ikigai Digital repository. Commit only coherent, verified changes; pushing requires the repository owner's explicit approval.

## Compatibility and domain invariants

- Do not change `TimeDeposit`: preserve its package, constructor, field types, getters, and balance setter.
- Keep `TimeDepositCalculator` publicly default-constructible and preserve `public void updateBalance(List<TimeDeposit> xs)` and in-place mutation.
- Plan names are the case-sensitive strings `basic`, `student`, and `premium`; unknown plans earn no interest.
- Basic is eligible from day 31, Student from days 31 through 365 inclusive, and Premium from day 46. All plans earn no interest through day 30.
- Preserve the legacy floating-point expression order: `balance * annualRate / 12`, then `new BigDecimal(interest).setScale(2, HALF_UP)`, then add the rounded interest to the existing `Double` balance. Do not substitute `BigDecimal.valueOf`, rearrange the formula, or round the final balance.
- Each successful update request is a separate application cycle. It does not increment `days`, inspect withdrawals, or prevent repeated interest application.

## Architecture and persistence

- Dependencies point inward: REST and JPA adapters depend on application/domain code; domain code has no Spring or persistence annotations.
- Keep business rules in the calculator/policy model, orchestration and transaction boundaries in the application service, DTO mapping in the REST adapter, and database mapping in the persistence adapter.
- Use Flyway for schema changes and `spring.jpa.hibernate.ddl-auto=validate`. Use `NUMERIC(19,2)` in PostgreSQL while retaining `Double` in the compatibility API. The calculator owns double conversion, rounding and exact decimal principal addition; application code asks for the resulting balance.
- Keep the first-30-days restriction in the global policy guard and only additional eligibility restrictions in individual policies.
- Update ports accept only the deposit ID and balance. Update the entities already loaded and locked in the transaction through JPA dirty checking; do not introduce bulk updates that leave managed state stale or extra reads to recover those entities.
- Load deposits with withdrawals without N+1 queries. Return deterministic ID ordering and empty withdrawal lists, never `null`.
- Balance updates form one transaction and lock selected deposit rows to serialize concurrent update cycles. Do not add distributed locks, schedulers, messaging, or speculative endpoints.

## Testing and completion gates

- Before changing legacy logic, add characterization tests that assert independent numeric expectations at every eligibility boundary, rounding traps, repeat calls, mixed inputs, identity, and unchanged fields.
- Name unit tests `*Test` and PostgreSQL/HTTP integration tests `*IT`. Tests must be deterministic, isolated, and contain meaningful observable assertions; do not mock persistence in end-to-end tests.
- Keep business scenarios readable through the focused `TimeDepositFixture`; keep native SQL in that fixture or in tests that intentionally verify schema or PostgreSQL locking. Expected balances and HTTP payloads must remain independent of production mappers and calculators.
- A refactoring is acceptable only when the characterization suite passes unchanged. A persistence/API change requires a real PostgreSQL Testcontainers test.
- Run targeted tests while developing, then `./mvnw -f java/pom.xml clean verify` (Windows: `.\mvnw.cmd -f java\pom.xml clean verify`). Confirm the report contains both unit and integration tests and no unexpected skips.
- Before committing: inspect the diff, run `git diff --check`, remove unused code/dependencies/configuration, search for placeholders and accidental endpoints, and ensure documentation matches observed commands.
- Completion requires a clean build, clean-database Flyway validation, running application smoke tests for GET/POST/GET and OpenAPI, unchanged withdrawals, critical diff review, and a clean committed worktree. Report environmental blockers and skipped verification honestly.

