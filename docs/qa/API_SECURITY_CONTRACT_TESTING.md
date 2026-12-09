# REST API Security Contract Testing

## Purpose

This suite exercises the configured Spring Security filter chain for the transaction controller through the MVC test slice. Unlike the standalone MockMvc contract tests, it imports the application's `SecurityConfig` and runs requests through the security filters, including the JWT authentication filter and CORS processing.

## Coverage

| Scenario | Expected result |
|---|---|
| No bearer token on transaction read | 401 Unauthorized |
| ADMIN transaction read | Allowed |
| ANALYST transaction read | Allowed |
| ADMIN transaction create | Allowed |
| ANALYST transaction create | 403 Forbidden |
| Authenticated AUDITOR transaction read | 403 Forbidden |
| Synthetic invalid bearer token | 401 Unauthorized |
| CORS preflight from configured dashboard origin | Allowed with CORS headers |
| CORS preflight from unconfigured origin | 403 Forbidden; no allow-origin header |

The JWT service is mocked at the parsing boundary. The tests provide synthetic token strings and role claims; they do not create production credentials or verify cryptographic signature algorithms, key rotation, token expiry timestamps, or real-world identity-provider integration.

## What this proves

A passing suite demonstrates the configured request authorization rules, JWT-filter handling of a rejected token, and CORS origin policy for the tested requests within the Spring MVC test environment.

## Explicit exclusions

- No live server, deployment, browser, external identity provider, production database, or production data is used.
- The JWT parser is mocked. This is not cryptographic JWT verification, expiry validation, penetration testing, or a security certification.
- The tests do not establish infrastructure-level TLS, reverse-proxy, gateway, WAF, network, or secrets-management behavior.
- The CORS tests cover the configured local dashboard origin and one unconfigured origin only.
- The service is mocked; transaction persistence and business rules remain outside this security-focused test suite.

All test identities, token strings, and request payloads are synthetic.
