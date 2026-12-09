# Phase 25 — Advanced k6 performance profiles

## Purpose
This phase extends the existing live benchmark with three bounded, read-only profiles against the disposable RegReport transaction API.

## Profiles
- **Smoke:** 1 virtual user for 15 seconds to verify the endpoint before higher load.
- **Ramp:** stages from 1 to 3, 5, and 10 virtual users, then ramps down. This is a controlled load progression, not an exhaustion test.
- **Steady:** 5 virtual users for 30 seconds to observe a short stable interval.

Each profile authenticates with a temporary CI ADMIN account and measures only GET /api/transactions. The database is seeded with synthetic records before measurements; no write requests are sent during measured profiles.

## Measurements and guardrails
The k6 output includes request rate, failure rate, checks, and p50/p90/p95/p99 latency. The custom `phase25_search_latency` trend excludes login/setup traffic. Each profile enforces less than 1% failed HTTP requests, zero failed functional checks, p95 below 5 seconds, and p99 below 10 seconds.

These thresholds are broad CI regression guardrails, not SLAs. A passing run means only that the workload completed within those bounds on that specific ephemeral GitHub-hosted runner and Oracle Free instance.

## Safe interpretation
- Compare profiles only when commit, runner class, database version/size, seed volume, k6 version, and thresholds are comparable.
- Review percentile latency and error rate together; do not rely on average latency alone.
- Correlate changes with CPU, memory, database connections, query plans, and application logs before suggesting a bottleneck.
- Do not extrapolate these short, low-volume profiles to production capacity or customer traffic.
- Never run against production or real customer data.

## Existing evidence
The original Phase 15 and Phase 25 workflows are CI-only, ephemeral measurements. Retain their raw k6 summary artifacts with each run for reproducibility.