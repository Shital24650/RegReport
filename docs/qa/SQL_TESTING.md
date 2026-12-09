# SQL QA — RegReport transaction data

## Purpose

This suite demonstrates practical SQL testing against a small, isolated H2 database populated only with synthetic records. It complements the existing Java service tests by directly exercising relational queries and asserting their results.

Run from the repository root:

```bash
mvn -f pom.xml clean verify
```

The SQL tests run as part of the transaction-service Maven test suite. They do not require Oracle credentials, a running Oracle instance, or production data.

## Coverage

| SQL skill | Test evidence | Expected behavior |
|---|---|---|
| JOIN | Account reference LEFT JOIN transaction | Accounts with no accepted transactions remain visible |
| GROUP BY | Account-level grouping | One result row per account |
| Conditional aggregation | SUM(CASE WHEN...) | Separate credit and debit totals |
| COALESCE | Empty-account totals | Empty sums are reported as zero |
| WHERE / date range | Status plus `>= from` and `< to` | Only matching accepted rows inside the half-open interval |
| HAVING | Grouped staging references with COUNT(*) > 1 | Only duplicate import references are returned |
| Data integrity query | LEFT JOIN plus IS NULL | Transactions with unknown account references are detected |
| Parameterized SQL | JdbcTemplate placeholders | User values are bound as data, not concatenated into SQL |\n| Unique constraint | Duplicate transaction reference insert | Database rejects a duplicate reference |\n| CHECK constraints | Amount, transaction type and status boundary inserts | Invalid values are rejected by the database |\n| NOT NULL | Null amount insert | Required amount cannot be omitted |\n| DECIMAL(19,4) | Maximum supported amount round-trip | Exact precision is retained with BigDecimal; overflow is rejected |\n| Staging-to-core integrity | Duplicate staged rows promoted to core table | Staging may hold duplicates; core uniqueness prevents duplicate promotion |

## Synthetic fixture

The fixture creates three known accounts and five transactions:
- ACC-100: two accepted rows (credit 100.0000, debit 25.0000) and one rejected credit.
- ACC-200: one accepted debit of 75.0000.
- ACC-EMPTY: no transactions.
- TX-005 deliberately references ACC-MISSING to validate an orphan-reference query.
- Duplicate detection is tested against STAGED_TRANSACTION, a pre-promotion import table that intentionally permits repeated references. The production BANK_TRANSACTION schema has a unique transaction-reference constraint.

All monetary assertions use BigDecimal comparison to avoid floating-point rounding.\n\n## Database constraint and numeric-boundary coverage\n\n`TransactionSqlConstraintQaTest` verifies the reduced H2 fixture enforces the same key transaction constraints declared by the Oracle migration: unique transaction reference, positive amount, allowed transaction type/status values, required amount, and `DECIMAL(19,4)` maximum precision. It also demonstrates that duplicate references can be retained in the import staging table for detection but cannot both be inserted into the core transaction table.\n\nThe maximum `DECIMAL(19,4)` value tested is `999999999999999.9999`. An overflow beyond 15 integer digits is expected to fail. These are database-level tests against H2, not a live Oracle run.

## Query examples

### Account totals

```sql
SELECT a.ACCOUNT_REFERENCE,
       COUNT(t.ID) AS TRANSACTION_COUNT,
       COALESCE(SUM(CASE WHEN t.TRANSACTION_TYPE = 'CREDIT' THEN t.AMOUNT ELSE 0 END), 0)
           AS CREDIT_TOTAL,
       COALESCE(SUM(CASE WHEN t.TRANSACTION_TYPE = 'DEBIT' THEN t.AMOUNT ELSE 0 END), 0)
           AS DEBIT_TOTAL
  FROM ACCOUNT_REFERENCE a
  LEFT JOIN BANK_TRANSACTION t
    ON t.ACCOUNT_REFERENCE = a.ACCOUNT_REFERENCE
   AND t.STATUS = ?
 GROUP BY a.ACCOUNT_REFERENCE
 ORDER BY a.ACCOUNT_REFERENCE;
```

The status condition is deliberately in the JOIN condition rather than WHERE. Moving it into WHERE would remove empty accounts and effectively turn this result into an inner join.

### Half-open date range

```sql
SELECT TRANSACTION_REFERENCE
  FROM BANK_TRANSACTION
 WHERE STATUS = ?
   AND TRANSACTION_TIMESTAMP >= ?
   AND TRANSACTION_TIMESTAMP < ?
 ORDER BY ID;
```

The inclusive lower bound and exclusive upper bound avoid overlapping adjacent reporting windows. Dynamic values are bound parameters.

### Duplicate import references

```sql
SELECT TRANSACTION_REFERENCE
  FROM STAGED_TRANSACTION
 GROUP BY TRANSACTION_REFERENCE
HAVING COUNT(*) > 1;
```

### Unknown account references

```sql
SELECT t.TRANSACTION_REFERENCE
  FROM BANK_TRANSACTION t
  LEFT JOIN ACCOUNT_REFERENCE a
    ON a.ACCOUNT_REFERENCE = t.ACCOUNT_REFERENCE
 WHERE a.ACCOUNT_REFERENCE IS NULL;
```

## Compatibility and limitations

- The application schema and Flyway migration target Oracle. These tests use a reduced H2 schema that mirrors the relevant transaction constraints for fast, deterministic SQL QA in CI; it does not reproduce Oracle-specific types, sequences, or every production column.
- The queries in this test suite use broadly portable SQL constructs, but passing on H2 is not proof of Oracle execution. Oracle-specific behavior, execution plans, indexes, locking, and optimizer choices require a separately configured Oracle integration run.
- No query latency, throughput, production data quality, or production database behavior is claimed.
- This is transaction-data SQL QA, not a ledger, balance engine, settlement process, or complete banking reconciliation implementation.
