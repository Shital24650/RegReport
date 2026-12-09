# Banking transaction QA matrix

This matrix describes the regression scenarios covered by the transaction-service automated tests. It is intentionally limited to behavior implemented by the current service.

| Area | Scenario | Expected result |
|---|---|---|
| Idempotency | Existing transaction reference | Reject with DuplicateTransactionException; do not insert |
| Idempotency | Two requests pass the pre-check but the database unique constraint rejects one insert | Translate DataIntegrityViolationException to DuplicateTransactionException |
| Amount | Minimum supported amount: 0.0001 | Validation accepts |
| Amount | Zero or an amount below 0.0001 | Validation rejects |
| Amount | Four fractional digits | Validation accepts when integer precision is within limit |
| Amount | More than four fractional digits | Validation rejects |
| Amount | More than 15 integer digits | Validation rejects |
| Currency | Three uppercase letters (for example INR) | Validation accepts |
| Currency | Lowercase, wrong length, or non-letter characters | Validation rejects |
| Required data | Blank transaction/account reference | Validation rejects |
| Description | More than 500 characters | Validation rejects |
| Transaction type | CREDIT and DEBIT | Type is preserved; amount remains a positive magnitude |
| Initial status | Newly created transaction | Status defaults to RECEIVED |
| Search | No matching account/status | Empty page, not an error |
| Resource lifecycle | Delete an unknown transaction | ResourceNotFoundException |

## Important coverage boundary

The current application stores transaction records but does not maintain account balances or implement a ledger posting/reconciliation engine. Therefore, these tests do **not** claim to verify available-balance calculations, double-entry accounting, settlement, or end-of-day reconciliation. Those require a balance/ledger domain and should be a separate feature with its own acceptance criteria.

## Run

From the repository root:

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

The workflow `.github/workflows/txn-service-ci.yml` runs this same Maven verification command on pull requests to `main`.
