---
name: Bug report
about: Report a reproducible defect in RegReport
title: "bug: "
labels: bug
assignees: ""
---

## Summary
Describe the observable problem in one or two sentences. Avoid assumptions about root cause.

## Component
- [ ] txn-service
- [ ] report-service
- [ ] dashboard
- [ ] database / migrations
- [ ] CI / build
- [ ] Other

## Environment
- Application version / commit:
- Branch / build / CI run:
- Java / Node version (if relevant):
- Database / profile:
- OS / browser (if relevant):

## Preconditions
List required configuration and synthetic test data.

## Steps to reproduce
1.
2.
3.

## Reproducibility
- Attempts (for example, 3/3):
- Frequency / conditions:

## Expected result

## Actual result
Include observed status code or error text where relevant. Do not guess.

## Evidence
Attach sanitized request/response, logs, screenshots, failing test output, or CI run URL. Include correlation IDs when useful. Remove tokens, credentials, cookies, personal data, and production banking data.

## Impact
Which workflow, users, data, or control is affected? State the credible business/technical consequence and scope.

## Proposed severity
- [ ] S1 — Critical
- [ ] S2 — High
- [ ] S3 — Medium
- [ ] S4 — Low

**Severity rationale:** Explain the impact supporting this rating.

## Proposed priority
- [ ] P0 — Immediate
- [ ] P1 — Urgent
- [ ] P2 — Normal
- [ ] P3 — Low

**Priority rationale:** Explain urgency, exposure, workaround, and any deadline. Final severity/priority are confirmed during triage.

## Workaround
Describe a safe workaround, or write "None known".

## Initial investigation
What has been checked? Include suspected cause only if supported by evidence.

## Regression test
What automated or manual test should fail before the fix and pass after it?

## Triage notes (maintainers)
- Triage outcome:
- Confirmed severity / priority:
- Owner:
- Related / duplicate issue:
- Next action:
