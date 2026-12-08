# RegReport Report Service

A separate Java 21 / Spring Boot service that generates restartable transaction reports from the shared Oracle `BANK_TRANSACTION` table.

## Current implementation

- Spring Batch job with a 500-record chunk size.
- Reads only `ACCEPTED` transactions in an inclusive date range.
- Writes report rows keyed by the Spring Batch job execution ID.
- Uses a stable `requestId` as an identifying job parameter. A failed job can be restarted with the same request ID and date range; a completed request ID cannot be accidentally rerun.
- Oracle-backed Spring Batch metadata provides execution history and restart checkpoints.
- Report launch and summary REST endpoints.

## Run

Requirements: Java 21, Maven 3.9+, and the Oracle database/schema already used by txn-service.

Set `DB_HOST`, `DB_PORT`, `DB_SERVICE`, `DB_USERNAME`, and `DB_PASSWORD`, then run:

```bash
cd report-service
mvn clean verify
mvn spring-boot:run
```

The service listens on port 8081. Schema creation is deliberately not run on every startup. Before the first run, apply Spring Batch's official Oracle metadata script (`org/springframework/batch/core/schema-oracle.sql` from the resolved `spring-batch-core` dependency) and then apply `src/main/resources/db/report-schema.sql` once to the shared schema. The database user needs permission to create the required tables and indexes. This avoids rerunning non-idempotent Oracle DDL whenever the service restarts.

## API

Launch a report:

```http
POST /api/reports/transactions
Content-Type: application/json

{
  "requestId": "daily-2026-12-01",
  "fromDate": "2026-12-01",
  "toDate": "2026-12-01"
}
```

The date range is inclusive. The response contains the Spring Batch job execution ID. Query the report summary:

```http
GET /api/reports/{jobExecutionId}/summary
```

## Important boundaries

- The service reads the same Oracle schema as txn-service; it does not duplicate transaction ingestion.
- The report endpoint is currently internal and has no authentication configured. Do not expose it publicly until service authentication/authorization is added.
- Parallel partitioning, retry/skip policies, report export formats, and Oracle-container integration remain follow-up work. The automated H2 integration test exercises the complete report launch, batch read/process/write, and summary API path without requiring an Oracle server.
