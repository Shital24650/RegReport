# Transaction REST API Contract Testing

## Purpose

This suite exercises the HTTP contract of `TransactionController` with Spring MVC's standalone MockMvc setup and a mocked `TransactionService`. It verifies how request JSON, validation, query parameters, controller responses, and the global API error envelope behave at the HTTP boundary.

## Covered endpoints and cases

| Endpoint | Scenarios |
|---|---|
| `POST /api/transactions` | 201 response, JSON representation, blank references, invalid currency, non-positive amount, unknown transaction type, malformed timestamp with a valid transaction type, malformed JSON |
| `GET /api/transactions` | Filters, status enum parsing (including invalid status), page/size/sort binding, page response shape |
| `GET /api/transactions/{id}` | Standardized 404 error envelope |
| `PUT /api/transactions/{id}` | Successful representation and request validation |
| `DELETE /api/transactions/{id}` | 204 response with empty body |

The suite uses synthetic payloads and mocks service behavior. Validation failures assert that the service is not called. Invalid enum values in query parameters are mapped to HTTP 400 by the global exception handler and asserted with the standard API error envelope.

## What this proves

A passing suite demonstrates the tested controller-level HTTP contract, Bean Validation integration, Spring MVC parameter binding, and error serialization under standalone MockMvc.

## Explicit exclusions

- Standalone MockMvc does not load the application's Spring Security filter chain. It does not prove JWT authentication, role-based authorization, CORS behavior, or CSRF configuration.
- The service is mocked; repository, Oracle, Flyway, transaction persistence, and concurrent database behavior are not exercised.
- No live server, deployed environment, external client, or production data is used.
- This is not a substitute for a full `@SpringBootTest`/Testcontainers API integration suite or consumer-driven contract testing.

All test data is synthetic. This phase includes one narrowly scoped production error-handling correction: invalid request parameter types now return HTTP 400 rather than falling through to the generic HTTP 500 handler. No endpoint contract or security policy is otherwise changed.
