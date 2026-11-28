# AI-assisted development workflow

This solution uses the OpenAI Codex GPT-5-based coding agent inside IntelliJ IDEA, with PowerShell and Git operating on the local fork. No explicit model override was selected during the recorded workflow; the exact hosted model revision is not exposed by the local repository. Codex assists with repository inspection, test design, implementation, command execution, and review. The developer remains responsible for the requirements, design choices, executed verification, commits, and submission.

## Configuration and guardrails

The subsequent principal review used the session-disclosed `gpt-6-astra` model, including a separate read-only review context. This identifies that review's configuration rather than changing the historical model description above.

`AGENTS.md` is the repository-specific instruction set. Its key gates are compatibility characterization before refactoring, exact preservation of the legacy floating-point calculation, inward architectural dependencies, exactly two business endpoints, real PostgreSQL integration tests, and removal of unused or speculative code.

The workflow uses:

- Codex for focused source changes, test generation, diff review, and command orchestration.
- Separate read-only Codex review passes for requirements traceability, legacy arithmetic risks, architecture, and final adversarial review. Their conclusions are treated as suggestions until checked against source and test results.
- Git for baseline capture, diff inspection, and small verified commits.
- Maven/JUnit/AssertJ for repeatable builds and assertions.
- Docker/Testcontainers/PostgreSQL for migration, persistence, and HTTP integration evidence.
- Springdoc-generated OpenAPI as the single API contract, checked against the running application.

No raw conversations, credentials, tokens, private paths, or fabricated human approvals are stored in the repository.

## Reproducible loop

For each change:

1. Read the root requirements and relevant source.
2. Identify observable invariants and likely regression risks.
3. Add or select a test that would fail for the missing or broken behaviour.
4. Make one narrowly scoped change.
5. Run the targeted tests and inspect their assertions and output.
6. Inspect the complete diff for correctness, dead code, accidental API changes, and documentation drift.
7. Correct findings and run the full regression suite.
8. Commit the verified, independently understandable change.

Representative prompts are intentionally short and evidence-oriented:

> Characterize the untouched calculator at every eligibility boundary. Use explicit expected balances and include values that distinguish `new BigDecimal(double)` from decimal-string conversion.

> Review this adapter for N+1 queries, duplicate parents, lazy-loading leaks, transaction mistakes, and unintended mutation. Cite the exact code and propose the smallest correction.

> Compare the generated OpenAPI paths with the requirement for exactly two business operations, then execute GET/POST/GET against a clean PostgreSQL database and report observed values.

## Validation record

The original SHA and baseline results, final commands, test counts, runtime smoke-test evidence, and review findings are recorded in `docs/verification.md`. That record distinguishes successful execution from environmental limitations. AI-proposed production code is accepted only after relevant automated tests, diff inspection, and the final adversarial review pass.
