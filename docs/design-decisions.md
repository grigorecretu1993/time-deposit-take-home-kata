# Design decisions and assumptions

## Compatibility before cleanup

`org.ikigaidigital.TimeDeposit` is unchanged. `TimeDepositCalculator` remains publicly default-constructible and retains `void updateBalance(List<TimeDeposit>)` with in-place mutation. Lowercase, case-sensitive plan names and unknown-plan behaviour are also preserved.

The calculator intentionally retains `double` arithmetic in the original operation order:

```text
interest = balance * annualRate / 12
roundedInterest = new BigDecimal(interest).setScale(2, HALF_UP)
newBalance = balance + roundedInterest.doubleValue()
```

Using `BigDecimal.valueOf`, rearranging the rate calculation, or rounding the final balance would be a behaviour change at floating-point boundaries. Improving the financial calculation would therefore require a separately agreed migration, not a refactoring hidden in this submission.

PostgreSQL uses `NUMERIC(19,2)` because persisted amounts need an explicit cent-scale representation. `TimeDepositCalculator.calculateBalance` accepts the exact `BigDecimal` principal and returns its updated value. A private rounded-interest method is shared with the legacy mutation API. The calculator alone converts the interest input to double and adds the rounded interest to the exact decimal principal. Thus zero interest preserves every persisted cent, including at the maximum database value. API reads also use `BigDecimal`.

For eligible deposits, the interest input is still the `double` approximation of the principal; this is required to preserve the legacy algorithm and can lose sub-ULP detail at large magnitudes. Only the principal is preserved exactly. If the exact principal plus rounded interest exceeds `NUMERIC(19,2)`, PostgreSQL rejects the update and the operation rolls back in full. Supporting interest outside that database range or changing the rate arithmetic to decimal arithmetic would be separate business decisions.

## Small policy model

`InterestPlanPolicy` is a package-private enum containing each recognized plan's annual rate and additional eligibility predicate. The global first-30-days restriction is applied once: Basic has no further restriction, Student expires after day 365, and Premium starts after day 45. `TimeDepositCalculator` owns the shared interest/rounding path without a factory, inheritance hierarchy, or Spring-aware domain service.

To add a genuinely requested plan, add one enum constant with its external plan name, rate, and day predicate, then add explicit boundary and rounding cases to `TimeDepositCalculatorTest`. Existing plan implementations do not need modification. A rule requiring new inputs—notably withdrawal-dependent interest—would first require a deliberate domain/API compatibility decision rather than another enum constant.

## Persistence mapping

The specification's logical camel-case names map to conventional unquoted PostgreSQL names:

| Logical name | Physical name |
|---|---|
| `timeDeposits` | `time_deposits` |
| `planType` | `plan_type` |
| `timeDepositId` | `time_deposit_id` |

Flyway owns the schema; Hibernate runs with `ddl-auto=validate`. IDs are supplied explicitly because the required API has no create operation. The foreign-key index supports joining withdrawals by deposit ID. A `distinct` fetch join loads all deposits and withdrawals without N+1 queries, includes deposits with no withdrawals, and maps collections before the read transaction closes. No cascade or orphan removal is configured because withdrawals are read-only in this kata.

## Transactions and concurrency

An unchanged calculated balance produces no write. The application compares balances without another database read. The global early-day guard also preserves legacy null-plan behavior through day 30. A zero rate bypasses multiplication, preserving the legacy behavior of ineligible non-finite inputs without adding validation rules.

Retrieval uses one read-only transaction. Balance update uses one read/write transaction covering selection, calculation, and every balance write. It selects all current deposit rows in ID order with `PESSIMISTIC_WRITE`, so simultaneous update requests serialize instead of reading the same starting balances and losing one cycle. Each successful request compounds exactly once. Rows committed after a request's lock-select are outside that request's snapshot and will participate in a later cycle.

The persistence port accepts only an ID and new balance. Its adapter uses `getReferenceById` to access the entity already loaded in the same persistence context, without another SELECT, and changes its balance. Dirty checking writes changed entities on flush or commit; there are no bulk updates leaving managed state stale. A production requirement involving millions of deposits would need agreed batching and restart semantics rather than speculative infrastructure here.

## Explicit assumptions

- Percentages are annual rates applied monthly because the authoritative implementation divides by 12, despite the original README's terse wording.
- Updates do not advance `days`; the legacy calculator never changes it.
- Withdrawals are persisted and returned but do not affect interest because no such rule exists.
- Unknown and differently cased plan types earn no interest.
- Deposits and withdrawals are ordered by integer ID for deterministic consumers and tests.
- Invalid input and comprehensive exception translation remain out of scope as instructed.
- `204 No Content` represents a successful update because no response representation is required.
