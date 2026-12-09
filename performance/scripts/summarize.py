#!/usr/bin/env python3
"""Convert k6 summary-export JSON files into a compact, reproducible report."""

import argparse
import json
from pathlib import Path


def metric_values(metrics, prefix, required_fragment=None):
    candidates = [
        (name, metric)
        for name, metric in metrics.items()
        if name == prefix or name.startswith(prefix + "{")
    ]
    if required_fragment:
        tagged = [(name, metric) for name, metric in candidates if required_fragment in name]
        if tagged:
            candidates = tagged
    if not candidates:
        return {}
    candidates.sort(key=lambda item: (item[0] == prefix, len(item[0])))
    return candidates[0][1].get("values", {})


def number(values, *keys):
    for key in keys:
        value = values.get(key)
        if isinstance(value, (int, float)):
            return value
    return None


def load_profile(path):
    if not path.exists():
        return None
    data = json.loads(path.read_text(encoding="utf-8"))
    metrics = data.get("metrics", {})
    duration = metric_values(metrics, "http_req_duration", "scenario:transaction_search")
    requests = metric_values(metrics, "http_reqs")
    failed = metric_values(metrics, "http_req_failed")
    checks = metric_values(metrics, "checks")
    return {
        "requests": number(requests, "count"),
        "rate": number(requests, "rate"),
        "median": number(duration, "med", "p(50)"),
        "p95": number(duration, "p(95)"),
        "p99": number(duration, "p(99)"),
        "failed_rate": number(failed, "rate"),
        "checks_passed": number(checks, "passes"),
        "checks_failed": number(checks, "fails"),
    }


def fmt(value, suffix=""):
    return "n/a" if value is None else f"{value:.2f}{suffix}"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--results-dir", required=True)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--database", required=True)
    parser.add_argument("--seeded-records", type=int, required=True)
    parser.add_argument("--k6-version", required=True)
    parser.add_argument("--runner", required=True)
    args = parser.parse_args()

    results_dir = Path(args.results_dir)
    profiles = [
        ("Baseline (1 VU, 20s)", "baseline-summary.json"),
        ("Concurrency (5 VUs, 30s)", "five-vu-summary.json"),
    ]
    rows = []
    for label, filename in profiles:
        values = load_profile(results_dir / filename)
        if values is None:
            rows.append(f"| {label} | unavailable | — | — | — | — | — | — |")
            continue
        rows.append(
            f"| {label} | {values['requests'] or 0} | "
            f"{fmt(values['rate'], ' req/s')} | {fmt(values['median'], ' ms')} | "
            f"{fmt(values['p95'], ' ms')} | {fmt(values['p99'], ' ms')} | "
            f"{fmt((values['failed_rate'] or 0) * 100, '%')} | "
            f"{values['checks_passed'] or 0} / {values['checks_failed'] or 0} |"
        )

    report = f"""# RegReport live k6 benchmark

## Environment
- Commit: {args.commit}
- Target: actual RegReport transaction API (GET /api/transactions)
- Database: {args.database}
- Test data: {args.seeded_records} synthetic transactions
- k6: {args.k6_version}
- Runner: {args.runner}
- Workload: search-only; no write traffic during measured profiles
- Think time: 0.2 seconds per VU iteration

## Measurements

| Profile | Requests | Throughput | Median | p95 | p99 | Failed requests | Checks passed / failed |
|---|---:|---:|---:|---:|---:|---:|---:|
{chr(10).join(rows)}

Raw k6 summary JSON files are included beside this report. The reported latency uses the tagged transaction_search scenario when present; k6 setup/login is not part of that scenario's duration.

## Guardrails
- HTTP request failure rate below 1%.
- p95 below 5,000 ms.
- p99 below 10,000 ms.
- Zero failed functional checks.

These are deliberately broad CI guardrails, not service-level objectives or production capacity claims. Results describe one disposable GitHub-hosted runner and ephemeral Oracle Free instance. They are not directly comparable to production or differently sized environments. Repeat with controlled infrastructure before drawing capacity conclusions.
"""
    results_dir.mkdir(parents=True, exist_ok=True)
    (results_dir / "benchmark.md").write_text(report, encoding="utf-8")

    exit_file = results_dir / "exit-codes.txt"
    if exit_file.exists():
        (results_dir / "profile-exit-codes.txt").write_text(
            exit_file.read_text(encoding="utf-8"), encoding="utf-8"
        )


if __name__ == "__main__":
    main()
