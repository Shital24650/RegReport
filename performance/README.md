# RegReport transaction API performance testing

This folder contains a k6 workload for the existing transaction API. It is an opt-in test harness, not a claim that a benchmark has already been run.

## Safety first

- Run only against a dedicated local or non-production test environment.
- Never point this test at production or an environment containing real customer/banking data.
- Use a dedicated test account and synthetic records. The login account must have at least ANALYST access for search; enable create traffic only with an ADMIN test account.
- Keep credentials in environment variables or a local untracked environment file. Never commit credentials, JWTs, or real transaction data.
- Write traffic is disabled by default. Set `ENABLE_WRITES=true` only after confirming the target database is disposable/test-only.
- The create scenario generates unique `PERF-` transaction references. It does not automatically delete records; reset the test database or clean up using an approved test-environment process.
- Start with one virtual user and a short duration. Increase load gradually and stop if the environment becomes unhealthy.

## API contract exercised

- Login: `POST /api/auth/login`, JSON `{ "username": "...", "password": "..." }`; reads `accessToken` from the response.
- Search: `GET /api/transactions?page=0&size=20&sort=transactionTimestamp,desc`; requires an ANALYST or ADMIN JWT.
- Create (opt-in): `POST /api/transactions`; requires an ADMIN JWT and sends a synthetic INR CREDIT record.

## Requirements

- k6 0.54.0 or compatible.
- RegReport txn-service running at the target URL with a working test database and a seeded test user.
- Environment variables: `BASE_URL`, `PERF_USERNAME`, `PERF_PASSWORD`.
- `TOKEN_REFRESH_INTERVAL_SECONDS` defaults to 600 seconds (10 minutes). Keep it shorter than the target environment's JWT lifetime; the repository default JWT lifetime is 900 seconds (15 minutes).

## Run a low-impact search baseline

Linux/macOS shell:

```bash
export BASE_URL="http://localhost:8080"
export PERF_USERNAME="your-test-user"
export PERF_PASSWORD="your-test-password"
export VUS=1
export DURATION=30s
k6 run performance/k6/transactions.js
```

PowerShell:

```powershell
$env:BASE_URL = "http://localhost:8080"
$env:PERF_USERNAME = "your-test-user"
$env:PERF_PASSWORD = "your-test-password"
$env:VUS = "1"
$env:DURATION = "30s"
k6 run performance/k6/transactions.js
```

## Run write traffic (explicit opt-in)

Only use a disposable, non-production test database and a dedicated ADMIN test account:

```bash
ENABLE_WRITES=true WRITE_VUS=1 VUS=1 DURATION=30s \
  k6 run performance/k6/transactions.js
```

PowerShell:

```powershell
$env:ENABLE_WRITES = "true"
$env:WRITE_VUS = "1"
$env:VUS = "1"
$env:DURATION = "30s"
k6 run performance/k6/transactions.js
```

## Workload progression

1. **Smoke/baseline:** 1 VU for 30 seconds; confirm authentication and endpoint correctness.
2. **Ramp-up:** increase search VUs in small steps (for example 1, 5, 10, 20), holding each step long enough to observe stable behavior.
3. **Steady-state:** hold a selected load for 5–10 minutes after warm-up.
4. **Stress:** increase load until the first agreed service objective is breached; stop before exhausting shared infrastructure.
5. **Soak:** run a moderate load for 30–60 minutes to look for resource growth and degradation.

Do not run all profiles against a shared environment without coordinating with its owner.

## Metrics and initial guardrails

k6 reports request count/rate, request duration (including p50/p90/p95/p99), failed requests, and checks. The script starts with configurable guardrails:

- HTTP request failure rate below 1%.
- p95 below 750 ms.
- p99 below 1,500 ms.
- No failed functional checks.

These are initial test thresholds, not measured RegReport SLAs or proven capacity targets. Override them with `P95_LIMIT_MS` and `P99_LIMIT_MS` after agreeing service objectives. A threshold failure is a signal to investigate, not proof of a specific root cause.

Record each real run with the commit SHA, environment/instance sizing, database type and size, test-data volume, VUs, duration, warm-up, thresholds, k6 version, and raw summary. Login requests are tagged separately as `POST /api/auth/login`; include or exclude that tag deliberately when interpreting scenario latency. Each virtual user refreshes its JWT on the configured interval (default 10 minutes) so long runs do not keep using the initial 15-minute token. Do not publish fabricated numbers.

## Interpretation checklist

- Compare p50, p95, and p99; averages alone hide tail latency.
- Correlate latency and error rate with CPU, memory, database connections, query plans, and application logs.
- Check whether response time rises as concurrency increases.
- Confirm search pagination is consistent and write requests do not create duplicate references.
- Repeat runs under the same environment before comparing changes.
- Treat local laptop/container results as local measurements, not production capacity claims.

## Live CI benchmark

The `.github/workflows/performance-live.yml` workflow runs the existing script against the real Spring Boot transaction service backed by a disposable Oracle Free database. It creates a temporary ADMIN account at runtime, seeds 200 synthetic transactions through the API, and runs two read-only search profiles:

1. Baseline: 1 virtual user for 20 seconds.
2. Concurrency check: 5 virtual users for 30 seconds.

Measured load sends GET search requests only. The seed step uses POST before the measurement; write traffic is disabled during both k6 profiles. The workflow exports raw k6 summary JSON plus `benchmark.md` as the `regreport-k6-live-benchmark` artifact. No credentials or database contents are uploaded.

The CI guardrails are deliberately broad (request failure rate below 1%, p95 below 5 seconds, p99 below 10 seconds, and no failed checks) to detect functional regressions without treating a shared hosted runner as a production benchmark.

## Verification boundary

A successful workflow run proves that the real API was exercised and measurements were captured in that particular ephemeral runner/database environment. It does not establish production throughput, an SLA, Oracle capacity, or a repeatable performance baseline for differently sized infrastructure. Record the run artifact and repeat under controlled, comparable infrastructure before making capacity claims.
