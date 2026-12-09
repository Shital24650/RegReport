# Phase 17 — Advanced SQL and Oracle validation

This is an Oracle-native QA harness. Unlike earlier H2 SQL fixtures, these scripts run through SQL*Plus against an actual Oracle Database Free instance in GitHub Actions.

## Coverage
- CTEs and conditional aggregation for account-level credit/debit totals.
- ROW_NUMBER() and analytic running balances with deterministic ordering.
- Half-open timestamp filtering (>= start and < end).
- GROUP BY / HAVING duplicate detection.
- NOT EXISTS anti-joins in both directions.
- Duplicate bank-statement reference handling and amount variance detection.
- Oracle NUMBER(19,4) precision and grouped currency control totals.
- MERGE restricted to unique, exact, account-and-currency-consistent matches.
- EXPLAIN PLAN output through DBMS_XPLAN.DISPLAY.

## Synthetic scenario
Three synthetic INR accounts and five ledger transactions are seeded. The bank statement deliberately includes a duplicate reference, one unique amount mismatch, one bank-only line, and one ledger-only transaction. MERGE must reconcile only the two unambiguous exact matches.

## CI execution
The Phase 17 workflow provisions a disposable gvenzl/oracle-free:23-slim-faststart container, creates a temporary REGREPORT schema user, runs both scripts with SQL*Plus, and uploads the execution logs. The database is destroyed at job completion.

## Local Docker execution
Start Oracle Free with a disposable password and APP_USER=REGREPORT. Wait for the container health check, then copy this folder into the container and execute:
- docker cp oracle/phase-17/. phase17-oracle:/tmp/phase17/
- docker exec phase17-oracle sqlplus -L -s 'REGREPORT/your-test-password@//localhost:1521/FREEPDB1' @/tmp/phase17/01_schema_and_seed.sql
- docker exec phase17-oracle sqlplus -L -s 'REGREPORT/your-test-password@//localhost:1521/FREEPDB1' @/tmp/phase17/02_assertions.sql

Use disposable credentials and a disposable database only. Never commit passwords or real customer/banking data.

## Interpretation boundaries
A passing run proves these statements and assertions executed successfully on the specific Oracle Free image used by CI. The plan is diagnostic output for a small synthetic dataset, not a production tuning result. No production schema, ledger, account balance, settlement, EOD, or regulatory reporting behavior is changed or certified. This does not demonstrate Oracle RAC, Data Guard, partitioning, production workload tuning, or DBA administration. H2 remains useful for fast application tests but is not presented as Oracle execution evidence.
