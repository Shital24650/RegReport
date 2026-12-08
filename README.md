# RegReport — Transaction Service

A Java 21 / Spring Boot transaction ingestion API that forms the first service in a banking-domain regulatory reporting platform.

> **Current scope:** Step 1 only. The reporting batch service, dashboard, ELK stack and Kubernetes deployment are intentionally not included yet.

## Architecture

```mermaid
flowchart LR
    Client[API Client] -->|JWT Bearer Token| API[Spring MVC Controllers]
    API --> SEC[Spring Security + JWT Filter]
    SEC --> SVC[Transaction Service]
    SVC --> REPO[Spring Data JPA]
    REPO --> DB[(Oracle Database)]
    AUTH[Authentication Service] --> USERS[(APP_USER)]
    AUTH --> JWT[Signed JWT]
```

## Technology

- Java 21; Spring Boot 3.5.x
- Spring MVC, Spring Security, Jakarta Validation
- Spring Data JPA / Hibernate; Oracle Database Free / XE; Flyway
- JUnit 5, Mockito, Spring Security Test

## Design choices

- Monetary values use `BigDecimal`, never floating-point types.
- API request/response records are separate from JPA entities.
- JWT authentication is stateless; passwords use BCrypt.
- ADMIN can write; ADMIN and ANALYST can read.
- A database unique constraint protects transaction references against concurrent duplicates.
- Flyway owns schema changes; Hibernate uses `ddl-auto=validate`.
- Database credentials and JWT secrets are environment-provided.
- Bootstrap administrator creation is opt-in and requires both username and a 14+ character password.

## Run locally

Requirements: Java 21, Maven 3.9+, Docker.

1. Start Oracle Database Free / XE, create a schema named `REGREPORT`, and grant it session/table/sequence privileges.
2. Copy `.env.example` to `.env`, then export the values into your shell. Spring does not automatically load `.env`.
3. Generate a JWT secret with `openssl rand -base64 32` and set `JWT_SECRET_BASE64`.
4. Run `mvn clean verify`, then `mvn spring-boot:run`.

The first run applies the Flyway migration. The optional bootstrap admin is created only when both bootstrap environment variables are supplied.

## API

All transaction endpoints require `Authorization: Bearer <token>`.

| Method | Endpoint | Access |
|---|---|---|
| POST | `/api/auth/login` | Public |
| POST | `/api/transactions` | ADMIN |
| GET | `/api/transactions` | ADMIN, ANALYST |
| GET | `/api/transactions/{id}` | ADMIN, ANALYST |
| PUT | `/api/transactions/{id}` | ADMIN |
| DELETE | `/api/transactions/{id}` | ADMIN |

## Verification

Unit tests are included but have **not yet been executed** in this environment. Oracle integration tests using Testcontainers still need to be added and run. Do not claim a passing build until `mvn clean verify` succeeds against a configured environment.

## Next milestone

After Step 1 is built and verified against Oracle, implement `report-service` with Spring Batch restartability, chunk processing, retry/skip policies and measurable parallel execution.
