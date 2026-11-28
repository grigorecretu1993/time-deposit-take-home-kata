# XA Bank Time Deposit — Java solution

This repository contains a Java 17 Spring Boot solution to the Ikigai Digital refactoring kata. It preserves the original public domain API and its exact floating-point behaviour for valid finite balances while adding the two requested PostgreSQL-backed operations, generated OpenAPI documentation, and real-database integration coverage.

## Reviewer quick start

Prerequisites: Java 17 or newer and Docker with Docker Compose. A local Maven installation is not required.

```powershell
# From the repository root
docker compose up -d --wait postgres
.\mvnw.cmd -f java\pom.xml clean verify
.\mvnw.cmd -f java\pom.xml spring-boot:run
```

After the application reports that it has started, load/reset the demo from a second PowerShell terminal:

```powershell
$demoSql = Get-Content java\src\main\resources\db\demo\demo-data.sql -Raw
$demoSql | docker compose exec -T postgres psql -U time_deposits -d time_deposits
```

On macOS/Linux, replace `.\mvnw.cmd` with `./mvnw`, use `java/pom.xml`, and run this equivalent demo command from the second terminal:

```bash
docker compose exec -T postgres psql -U time_deposits -d time_deposits \
  < java/src/main/resources/db/demo/demo-data.sql
```

The explicit demo script is only for the disposable local database created by this Compose file: it resets deposit IDs 1–6 and their withdrawals. Withdrawal ID conflicts outside those demo deposits are left untouched. Do not run it against a database containing data you need to preserve. Rerun it before repeating the walkthrough. Production startup never inserts business data, and demo rows never enter Flyway's schema history. Open [Swagger UI](http://localhost:8080/swagger-ui.html) to invoke both operations, or retrieve the generated contract from [OpenAPI JSON](http://localhost:8080/v3/api-docs).

When finished, stop only the project service (the named volume deliberately remains intact):

```powershell
docker compose stop postgres
```

## API walkthrough

The application exposes exactly two business operations:

- `GET /api/time-deposits` returns deposits ordered by ID and withdrawals ordered by ID. An empty database returns `200 OK` with `[]`.
- `POST /api/time-deposits/update-balances` applies one interest cycle to every existing deposit in one transaction and returns `204 No Content`.

```powershell
curl.exe http://localhost:8080/api/time-deposits
curl.exe -i -X POST http://localhost:8080/api/time-deposits/update-balances
curl.exe http://localhost:8080/api/time-deposits
```

Before the POST, every demo balance is `1000.00`. Afterwards:

| ID | Plan / days | Balance | Reason |
|---:|---|---:|---|
| 1 | basic / 31 | 1000.83 | Eligible: rounded `1000 × 0.01 ÷ 12` |
| 2 | basic / 30 | 1000.00 | First 30 days earn no interest |
| 3 | student / 365 | 1002.50 | Student remains eligible through day 365 |
| 4 | student / 366 | 1000.00 | Student interest ends after day 365 |
| 5 | premium / 45 | 1000.00 | Premium starts after day 45 |
| 6 | premium / 46 | 1004.17 | Eligible: rounded `1000 × 0.05 ÷ 12` |

Deposit 1 retains both demo withdrawals; deposits without withdrawals return an empty array. Calling POST again applies another cycle to the newly persisted balances. This kata has no calendar-period ledger or idempotency key, and updates do not increment `days`.

## Architecture

```mermaid
flowchart LR
    HTTP[REST + OpenAPI adapter] --> APP[Transactional application service]
    APP --> DOMAIN[Legacy-compatible calculator + plan policies]
    APP --> PORT[Persistence port]
    JPA[JPA/PostgreSQL adapter] --> PORT
    JPA --> DB[(PostgreSQL)]
    FLYWAY[Flyway migrations] --> DB
```

The domain remains free of Spring and JPA. The inbound adapter maps application read models to API records. For updates, the outbound adapter retains the exact decimal principal while the application service asks the legacy-compatible calculator for the rounded interest. The application service owns both transaction boundaries. See [design decisions](docs/design-decisions.md) for the reasoning and trade-offs.

## Build and test layout

```powershell
.\mvnw.cmd -f java\pom.xml test          # unit + characterization tests
.\mvnw.cmd -f java\pom.xml clean verify  # also runs PostgreSQL and HTTP *IT tests
```

Failsafe runs `*IT` classes during `verify`; Docker unavailability is a test failure, not a silent skip. The integration suite starts PostgreSQL 17 with Testcontainers and verifies migrations, constraints, decimal/date mapping, retrieval, updates, rollback, locking, HTTP behaviour, Swagger, and the generated contract. See the [execution record](docs/verification.md) and [AI workflow](docs/ai-workflow.md).

## Original exercise instructions (preserved)

# Time Deposit Refactoring Kata - Take-Home Assignment

## XA Bank Time Deposit

### Context
A junior developer implemented domain logic for a time deposit system but did not complete the API functionality. Your task is to refactor the existing codebase to implement all required functionalities based on the provided business requirements, ensuring no breaking changes occur.

### Requirements

1. **API Endpoints**:
    - Create a RESTful API endpoint to update the balances of all time deposits in the database.
    - Create a RESTful API endpoint to retrieve all time deposits.
        - The GET endpoint should return a list of all time deposits with the following schema:
            - `id`
            - `planType`
            - `balance`
            - `days`
            - `withdrawals`

2. **Database Setup**:
    - Store all time deposit plans in a database.
    - Define the following tables:
        - `timeDeposits`:
            - `id`: Integer (primary key)
            - `planType`: String (required)
            - `days`: Integer (required)
            - `balance`: Decimal (required)
        - `withdrawals`:
            - `id`: Integer (primary key)
            - `timeDepositId`: Integer (foreign key, required)
            - `amount`: Decimal (required)
            - `date`: Date (required)

3. **Interest Calculation**:
    - Implement logic to calculate monthly interest based on the plan type:
        - **Basic Plan**: 1% interest
        - **Student Plan**: 3% interest (no interest after 1 year)
        - **Premium Plan**: 5% interest (interest starts after 45 days)
    - No interest is applied for the first 30 days for any existing plans.

4. **Refactoring Constraints**:
    - Do not introduce breaking changes to the shared `TimeDeposit` class or modify the `updateBalance` method signature.
    - Ensure the design is extensible to accommodate future complexities in interest calculations.

5. **Code Quality**:
    - Adhere to SOLID principles, design patterns, and clean code practices where applicable.

6. **AI-Assisted Development**:
    - Set up an AI harness or agent workflow and use it throughout the development for this take-home exercise.
    - Briefly document the tools and setup used (e.g., LLMs, coding assistants, agentic frameworks, configuration).
    - Ensure your AI setup is practical and reproducible.
    - Include any custom rules, system prompts, or agent configurations used.
    - Include a brief summary of which parts of the solution were AI-assisted and why.

### Important Guidelines
- The existing `TimeDepositCalculator.updateBalance` method is functioning correctly. Ensure its behavior remains unchanged after refactoring.
- The final solution must include **exactly two API endpoints**. Do not develop additional endpoints.
- **Do not** create a pull request or a new branch in the ikigai-digital repository. Instead, fork the repository into your own GitHub repository and develop the solution there.
- Handling invalid input or exceptions is not required.
- Use any tools, frameworks, or libraries you find suitable.
- In case of ambiguity, make logical assumptions and justify them in code comments.

### Preferred Stack
- Use an OpenAPI Swagger contract.
- Embrace Hexagonal Architecture.
- Follow atomic commit practices.
- Utilize testcontainers.
- Leverage AI-assisted development tools for code generation, testing, and refactoring.

### Submission Instructions
- Provide clear instructions on how to trigger the endpoints using the Swagger contract.
- Email the link to your public GitHub repository.
