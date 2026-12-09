# Defect management workflow

This guide defines how defects are reported, assessed, investigated, fixed, retested, and closed in RegReport. GitHub Issues and pull requests are the tracking system used by this repository. This is a documented workflow, not a claim of Jira usage or production incident experience.

## 1. Defect lifecycle

| State | Meaning | Exit condition / evidence |
|---|---|---|
| New | A reporter has submitted a defect. | Required fields and safe evidence are present. |
| Needs triage | The team is checking validity, scope, impact, and duplication. | Severity, priority, owner, component, and next action are recorded. |
| Accepted | The defect is reproducible or sufficiently evidenced and approved for work. | A fix approach and acceptance criteria are agreed. |
| In progress | Investigation or implementation is underway. | Root cause or contributing condition is understood; fix is proposed. |
| Fixed | A change intended to address the defect is available. | Fix PR is linked and relevant automated checks pass. |
| Ready for retest | The fix is available in a testable build/environment. | Tester has the build/commit and reproduction data needed. |
| Verified | Retest passes and targeted regression checks pass. | Verification evidence and tested commit/build are recorded. |
| Closed | The defect is resolved and closure criteria are met. | Fix, verification, and regression evidence are linked. |

Alternative outcomes: **Duplicate** (link the canonical issue), **Not a bug / Invalid** (explain the evidence), **Cannot reproduce** (record attempts and request missing details), or **Won't fix** (document the rationale and accepted risk). Keep the issue open while more information or retesting is required. Reopen a verified/closed issue if the same defect is reproduced again; link the new evidence and affected commit/build.

GitHub does not enforce these workflow states automatically in this repository. Record transitions in issue comments and use the issue's open/closed state honestly.

## 2. Severity: how bad is the impact?

Severity describes the consequence if the defect occurs. Assess the worst credible impact supported by evidence, not speculation.

| Severity | Definition | RegReport-oriented example |
|---|---|---|
| S1 — Critical | Broad outage, material data corruption/loss, unauthorized disclosure, or a control failure with immediate serious impact. | Confirmed corruption of persisted transaction records across requests. |
| S2 — High | Major business workflow unavailable or materially incorrect, with no reasonable workaround. | Transaction ingestion consistently rejects valid requests for a supported currency. |
| S3 — Medium | Limited functionality is incorrect or impaired; a practical workaround exists. | A search filter returns an incomplete page for a narrow supported query. |
| S4 — Low | Cosmetic, wording, or minor usability issue with no material functional/data impact. | A dashboard label is misleading while the underlying value is correct. |

Examples are hypothetical test scenarios, not claims that these incidents occurred.

## 3. Priority: how soon should it be addressed?

Priority determines work order and is agreed during triage. It is informed by severity, exposure, frequency, affected users/workflows, deadlines, dependencies, and workaround availability. Severity and priority are related but not interchangeable.

| Priority | Target handling | Typical decision |
|---|---|---|
| P0 — Immediate | Stop/restrict affected release or workflow; notify responsible maintainers immediately. | Active critical security, data-integrity, or service-wide failure. |
| P1 — Urgent | Schedule the next available fix; do not ship the affected change without an explicit risk decision. | High-impact core workflow failure or serious regression. |
| P2 — Normal | Plan into an upcoming iteration/release. | Bounded functional defect with manageable impact. |
| P3 — Low | Backlog and address when capacity allows. | Minor cosmetic or low-impact issue. |

These are triage guidelines, not contractual response-time SLAs. If severity and priority differ, document why (for example, a high-severity issue in an unexposed feature may have a different immediate priority after containment).

## 4. Triage checklist

The triager should record:

1. Is the report in scope and not already tracked?
2. Which component, endpoint, workflow, and commit/build are affected?
3. Can another person reproduce it using the supplied steps and synthetic data?
4. What was expected and what actually happened? Include status codes and sanitized error details where relevant.
5. What is the credible impact on availability, correctness, confidentiality, data integrity, or reporting?
6. How often does it occur, and is there a safe workaround?
7. What severity and priority are justified, and why?
8. What additional evidence or owner is needed?
9. What test will prove the fix and prevent regression?

Do not assign severity solely from emotional wording, HTTP status code, or the reporter's requested priority.

## 5. Evidence and reproducibility standard

A useful defect report includes:
- A concise, observable title and affected component.
- Environment, application version/commit, configuration/profile, and relevant dependency versions.
- Preconditions and numbered, minimal reproduction steps.
- Expected result and actual result.
- Reproducibility rate (for example, 3/3 attempts) and timestamp/time zone when relevant.
- Sanitized request/response, correlation ID, logs, screenshot, failing test output, or CI run link.
- Impact, severity rationale, workaround, and suspected cause only when supported.
- A proposed regression test or acceptance condition.

Use synthetic accounts, references, and transaction payloads. Never attach production banking data, personal data, access tokens, passwords, API keys, session cookies, or unredacted secrets. Sanitize logs before posting. If sensitive data is accidentally exposed, remove access where possible and notify the repository owner immediately; do not copy it into another comment.

## 6. Fix, retest, and regression

1. Link the fix branch and pull request to the defect issue.
2. Add a focused automated test that fails before the fix when practical and passes after it.
3. Run the narrowest relevant test first, then the service's broader verification command.
4. Record the exact tested commit/build and CI run; distinguish automated checks from manual retesting.
5. Retest the original reproduction steps and relevant boundary/error paths.
6. Run targeted regression tests for adjacent behavior, especially transaction validation, idempotency, persistence, search, and report generation where relevant.
7. Close only after expected behavior is verified and evidence is linked. If retest fails, reopen or keep the issue open and attach the new failure details.

A green build alone does not prove the reported behavior is fixed; the original scenario must be retested.

## 7. Closure criteria

A defect can be closed as fixed when:
- The cause and affected behavior are understood sufficiently to explain the change.
- The fix is merged through an approved pull request.
- The original reproduction steps pass in the target test environment.
- Relevant regression tests and required CI checks pass.
- Verification evidence identifies the tested commit/build.
- Documentation or operational notes are updated when needed.

For non-fix outcomes, close only with a clear reason and a link to the duplicate/canonical issue or documented risk decision.

## 8. Example (synthetic)

**Title:** `bug: duplicate transaction reference is accepted during concurrent submission`

- Component: txn-service
- Environment: local test profile, Java 21, synthetic test data
- Steps: submit two concurrent requests with the same transaction reference.
- Expected: one request is accepted; the other receives the documented duplicate-reference error; only one record is persisted.
- Actual: fill in only after observing a real test result; do not invent an outcome.
- Evidence: sanitized request IDs, response status/body, relevant logs, and test output.
- Initial assessment: investigate the persistence unique constraint and exception translation; confirm with a deterministic concurrency test before assigning final severity.
- Regression: test the race path and assert exactly one persisted record.

This is a sample report structure only. It does not assert that the defect exists in the current application.
