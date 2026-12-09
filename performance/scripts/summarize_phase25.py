#!/usr/bin/env python3
"""Summarize Phase 25 k6 profile exports without inventing missing measurements."""
import json
from pathlib import Path

root = Path("performance-results")
profiles = [("Smoke (1 VU, 15s)", "smoke"), ("Ramp (up to 10 VUs)", "ramp"), ("Steady (5 VUs, 30s)", "steady")]
rows = []
for label, key in profiles:
    path = root / f"phase25-{key}-summary.json"
    if not path.exists():
        rows.append(f"| {label} | unavailable | — | — | — | — | — |")
        continue
    metrics = json.loads(path.read_text(encoding="utf-8")).get("metrics", {})
    latency = metrics.get("phase25_search_latency", {}).get("values", {})
    requests = metrics.get("http_reqs", {}).get("values", {})
    failed = metrics.get("http_req_failed", {}).get("values", {})
    def fmt(value, suffix=""):
        return "n/a" if not isinstance(value, (int, float)) else f"{value:.2f}{suffix}"
    rows.append("| " + " | ".join([label, str(int(requests.get("count", 0))), fmt(requests.get("rate"), " req/s"), fmt(latency.get("med"), " ms"), fmt(latency.get("p(95)"), " ms"), fmt(latency.get("p(99)"), " ms"), fmt(failed.get("rate", 0) * 100, "%")]) + " |")
codes = root / "phase25-exit-codes.txt"
status = codes.read_text(encoding="utf-8").strip() if codes.exists() else "not available"
report = """# Phase 25 advanced k6 measurements

Measured endpoint: GET /api/transactions on the disposable RegReport service backed by ephemeral Oracle Free.
All records are synthetic; no writes occur during measured profiles.

| Profile | Requests | Throughput | Median | p95 | p99 | Failed requests |
|---|---:|---:|---:|---:|---:|---:|
""" + chr(10).join(rows) + chr(10) * 2 + "## Profile exit codes" + chr(10) * 2 + "```text" + chr(10) + status + chr(10) + "```" + chr(10) * 2 + "These are measurements from one ephemeral GitHub-hosted runner/database. CI thresholds are regression guardrails, not an SLA or production capacity claim. Compare only runs with equivalent infrastructure and workload." + chr(10)
(root / "phase25-benchmark.md").write_text(report, encoding="utf-8")
