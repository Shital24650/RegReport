# RegReport — Banking Transaction and Regulatory Reporting Platform

RegReport is a Java 21 banking backend project built in staged milestones.

## Services

- **txn-service** (port 8080): secure transaction ingestion API using Spring Boot, Spring Security/JWT, Spring Data JPA, Oracle and Flyway.
- **report-service** (port 8081): separate Spring Batch service that reads accepted transactions from the shared Oracle schema and writes restartable report output in chunks of 500.
- **dashboard** (port 5173): React + TypeScript operations UI for JWT-authenticated transaction search and report generation.

## Architecture

```mermaid
flowchart LR
    Client[API Client] --> TXN[txn-service :8080]
    TXN --> DB[(Shared Oracle Database)]
    DB --> BATCH[report-service :8081]
    BATCH --> META[(Spring Batch Metadata)]
    BATCH --> OUT[(REPORT_TRANSACTION)]
    Dashboard[React Dashboard :5173] --> TXN
    Dashboard --> BATCH
    Analyst[Internal Reporting Client] --> BATCH
    TXN --> LOGS[(JSON log files)]
    BATCH --> LOGS
    LOGS --> LS[Logstash]
    LS --> ES[(Elasticsearch)]
    ES --> KB[Kibana]
```

## Build

Each service is an independent Maven project and is built separately:

```bash
mvn -f pom.xml clean verify
mvn -f report-service/pom.xml clean verify
```

Both target Java 21 and Spring Boot 3.5.6. Configure Oracle connection variables before running either service. See each service README for detailed setup.

## Milestones

1. **Transaction ingestion:** implemented; Java 21 build and unit tests pass in GitHub Actions.
2. **Batch reporting:** restartable chunk-oriented job and REST launch/summary endpoints implemented; report-service CI and H2 integration tests pass.
3. **Testing and integration:** report pipeline integration coverage added. H2 Oracle-compatibility tests are not a substitute for a live Oracle integration test or a txn-service-to-report-service API contract test.
4. **Observability:** structured JSON file logging and a local ELK stack are being added in the observability milestone.
5. **Dashboard:** React + TypeScript UI, JWT sign-in, paginated transaction search, report launch/summary, responsive layout and production-build CI. Durable report history and authenticated report endpoints remain follow-up work.
6. **Deployment:** broader Docker Compose deployment, CI/CD and Kubernetes.

## Verification discipline

Only GitHub Actions results and tests that actually ran are reported as passing. Parallel partitioning, retry/skip policies, export formats, a live Oracle integration run, live Oracle integration, durable report history, authenticated report-service endpoints and production deployment are not yet claimed as complete.


## QA evidence

- REST API controller contracts: `docs/qa/REST_API_CONTRACT_TESTING.md` (standalone MockMvc; service mocked).
- REST API security contracts: `docs/qa/API_SECURITY_CONTRACT_TESTING.md` (configured Spring Security filter chain, role access and CORS test slice).
- Banking transaction, SQL, reconciliation, defect-management and performance-test scope is documented under `docs/qa/` and `performance/`. SQL QA includes query-result checks plus H2 constraint and numeric-boundary tests; reconciliation QA includes synthetic row matching and per-currency batch control totals. The live k6 workflow runs the real transaction API against an ephemeral Oracle Free database and stores raw measurements as a CI artifact; this is not a production capacity claim.
- Security test evidence is limited to the scenarios and test doubles described in the security QA document; it is not a penetration test or live deployment verification.
