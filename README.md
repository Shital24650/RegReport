# RegReport — Banking Transaction and Regulatory Reporting Platform

RegReport is a Java 21 banking backend project built in staged milestones.

## Services

- **txn-service** (port 8080): secure transaction ingestion API using Spring Boot, Spring Security/JWT, Spring Data JPA, Oracle and Flyway.
- **report-service** (port 8081): separate Spring Batch service that reads accepted transactions from the shared Oracle schema and writes restartable report output in chunks of 500.

## Architecture

```mermaid
flowchart LR
    Client[API Client] --> TXN[txn-service :8080]
    TXN --> DB[(Shared Oracle Database)]
    DB --> BATCH[report-service :8081]
    BATCH --> META[(Spring Batch Metadata)]
    BATCH --> OUT[(REPORT_TRANSACTION)]
    Analyst[Internal Reporting Client] --> BATCH
```

## Build

Each service is an independent Maven project and is built separately:

```bash
mvn -f pom.xml clean verify
mvn -f report-service/pom.xml clean verify
```

Both target Java 21 and Spring Boot 3.5.6. Configure Oracle connection variables before running either service. See each service README for detailed setup.

## Milestones

1. **Transaction ingestion:** implemented and verified by GitHub Actions Java 21 build and unit tests.
2. **Batch reporting:** initial restartable chunk-oriented job and REST launch/summary endpoints added. CI verification is pending.
3. **Testing and integration:** expand JUnit/Mockito, Karate/WireMock, Oracle integration coverage and mutation testing.
4. **Observability:** ELK integration.
5. **Dashboard:** React reporting UI and tests.
6. **Deployment:** Docker Compose, CI/CD and Kubernetes.

## Verification discipline

Only GitHub Actions results and tests that actually ran are reported as passing. Parallel partitioning, retry/skip policies, export formats, ELK, dashboard and deployment are not yet claimed as complete.
