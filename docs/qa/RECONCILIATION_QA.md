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

## Important limitations

- All fixtures are synthetic and exist only in automated tests.
- The comparator is a test-only harness, not application functionality.
- Matching uses a stable reference plus exact currency and numeric amount; it does not model fees, FX conversion, reversals, partial settlements, timing windows, or many-to-one matching.
- It does not prove ledger balancing, settlement, end-of-day close, regulatory reporting completeness, or production reconciliation.
- No production database, external bank feed, Oracle environment, or real customer data is used.
- Passing these tests demonstrates the stated test scenarios only; it is not evidence of operational reconciliation capability.
