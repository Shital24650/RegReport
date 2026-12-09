# Synthetic Banking Reconciliation QA

## Purpose

This exercise demonstrates how QA can compare a synthetic internal transaction extract with a synthetic external statement. The implementation is deliberately confined to test code; it is not a production reconciliation service.

## Matching contract

A row is considered a match only when its reference occurs exactly once on each side and both the currency and numeric amount agree. Decimal scale is ignored (for example, 10.0 equals 10.00).

Each distinct reference produces one deterministic result, sorted lexicographically:

| Result | Meaning |
|---|---|
| MATCHED | One row on each side; amount and currency agree |
| INTERNAL_ONLY | Present only in the internal extract |
| EXTERNAL_ONLY | Present only in the external extract |
| AMOUNT_MISMATCH | Reference and currency agree, amount differs |
| CURRENCY_MISMATCH | Reference agrees, currency differs |
| DUPLICATE_REFERENCE | Reference occurs more than once on either side; no arbitrary row is selected |

Inputs are rejected when a collection is null, a row/reference is missing, the amount is null or non-positive, or currency is not three uppercase letters.

## Test coverage

The JUnit suite covers exact match, both missing-record directions, amount mismatch, currency mismatch, duplicates on each side, deterministic ordering, invalid inputs, and decimal scale comparison.

## Batch-level control totals\n\n`ReconciliationControlTotalsQaTest` adds a separate test-only batch control comparison. For each currency independently, it calculates internal and external row counts, exact BigDecimal totals, count variance, and amount variance (external minus internal). A currency present on only one side receives a zero total on the missing side. Empty batches produce no currency rows. INR and USD are never summed together.\n\nThe control-total tests cover balanced batches, positive and negative amount variances, count variances, one-sided and empty batches, decimal scale, invalid inputs, and currency isolation. These aggregate controls complement row-level matching; they do not identify which individual transaction caused a variance.\n\n## Important limitations

- All fixtures are synthetic and exist only in automated tests.
- The comparator is a test-only harness, not application functionality.
- Row matching uses a stable reference plus exact currency and numeric amount. Batch totals use exact per-currency arithmetic; neither exercise models fees, FX conversion, reversals, partial settlements, timing windows, tolerance-based matching, or many-to-one matching.
- It does not prove ledger balancing, settlement, end-of-day close, regulatory reporting completeness, or production reconciliation.
- No production database, external bank feed, Oracle environment, or real customer data is used.
- Passing these tests demonstrates the stated test scenarios only; it is not evidence of operational reconciliation capability.
