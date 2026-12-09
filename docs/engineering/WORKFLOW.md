# Engineering workflow

This document describes the expected delivery lifecycle for RegReport.

## Lifecycle

`Issue → Prioritize → Branch → Implement → Test → Pull request → CI → Review → Merge → Close issue`

### 1. Issue and acceptance criteria

Every meaningful change should have a GitHub issue with a clear problem statement and testable acceptance criteria. Use the bug report template for defects and the feature request template for enhancements.

### 2. Prioritization

Prioritize work using:
1. Data integrity, security, and correctness risks.
2. Build or deployment blockers.
3. User-facing defects.
4. Planned features and maintainability.
5. Documentation and cleanup.

Use existing repository labels consistently. Avoid creating labels that duplicate the default GitHub labels without a clear need.

### 3. Branch and implementation

Create a short-lived branch from the latest `main`. Use the naming rules in [CONTRIBUTING.md](../../CONTRIBUTING.md). Keep commits small enough to explain and review.

### 4. Verification

Select tests based on the changed component:
- `txn-service`: validation, authorization, persistence, duplicate/idempotency behavior, and API error cases.
- `report-service`: batch processing, restart behavior, aggregation, and report correctness.
- `dashboard`: type-check, production build, and relevant UI tests.
- Cross-service changes: API/contract and end-to-end behavior where the required services and database are available.

Record exact commands, environment assumptions, and outcomes. A mocked or H2 test must not be described as a live Oracle or production integration test.

### 5. Pull request

Open a PR against `main` using the repository template. Link the issue, describe the impact, include verification evidence, and state known limitations.

### 6. Review and merge

Reviewers should check correctness, test quality, security, data integrity, maintainability, and scope. Resolve material feedback before merge. A self-review is useful but is not an independent peer review.

Merge only after applicable CI checks and required approvals are satisfied. Close the linked issue through the merge where possible.

## Work tracking

Use GitHub Issues as the source of truth for requirements and defects. Use milestones or GitHub Projects only when they add useful planning visibility; do not create empty process artifacts merely to make the repository look enterprise-like.

## Evidence integrity

Never fabricate issue history, reviewer feedback, CI results, test outcomes, coverage, performance metrics, or production readiness. Use synthetic data in examples and sanitize logs before attaching them.
