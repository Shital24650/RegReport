# Agile Delivery Workflow Evidence

## Purpose and evidence boundary

This document records a practical, repository-based delivery workflow for RegReport. GitHub Issues and Pull Requests are the tracking tools used here. This is **not evidence of Jira usage, a production Scrum team, or a real multi-person sprint**.

The workflow is intentionally small and documentation-only. It does not change transaction-service behavior, database schemas, or banking calculations.

## Work item

| Field | Value |
|---|---|
| Story | [Issue #27](https://github.com/Shital24650/RegReport/issues/27) |
| Type | QA workflow improvement |
| Priority | Medium |
| Risk | Low |
| Scope | Documentation and traceability |
| Delivery branch | `docs/phase-16-agile-workflow-evidence` |
| Planned increment | One small, reviewable PR |

### User story

As a QA engineer working on RegReport, I want a small, testable change to move through a visible backlog-to-release workflow so that requirements, implementation, verification, review, and completion are traceable.

## Backlog refinement

### In scope
- Record a testable story and acceptance criteria.
- Break the work into small tasks.
- Link requirements to verification.
- Document review, CI, and completion expectations.

### Out of scope
- Jira administration or Jira integration.
- Claiming a team sprint, stakeholder sign-off, or production release.
- Changes to application code, database behavior, or live banking data.

### Task breakdown and dependencies

| Task | Output | Depends on | Verification |
|---|---|---|---|
| T1 — Refine story | Issue #27 with outcome, scope, priority, risk, AC | None | Inspect issue fields/body |
| T2 — Define traceability | This document's AC-to-test matrix | T1 | Review every AC row |
| T3 — Define workflow | Status flow, review gates, DoR/DoD | T1 | Review workflow section |
| T4 — Submit increment | Linked PR with this document | T2, T3 | PR references #27 |
| T5 — Verify and close | CI/review evidence and issue closure | T4 | Successful checks, merged PR, closed issue |

## Acceptance-criteria traceability

| ID | Acceptance criterion | Verification / evidence |
|---|---|---|
| AC1 | Story has a clear outcome and testable criteria | Issue #27 user story and checklist |
| AC2 | Work is decomposed with dependencies | Task breakdown above |
| AC3 | Priority, risk, and scope are recorded | Work item and backlog refinement |
| AC4 | Test plan maps criteria to evidence | This traceability matrix and test plan |
| AC5 | Linked PR contains the deliverable | PR referencing `Closes #27` |
| AC6 | CI and review are recorded before merge | PR checks and review conversation |
| AC7 | Definition of Done and closure evidence exist | DoD below; issue closure after merge |
| AC8 | No sensitive data or unsupported claims are added | Documentation-only diff and secret scanning |

## Lightweight workflow and status transitions

Use these states for a small work item:

1. **Backlog** — issue captured; not yet selected.
2. **Ready** — story is understandable, scoped, and has testable acceptance criteria.
3. **In Progress** — implementation branch and work have started.
4. **In Review** — PR opened; linked issue, CI, and review are in progress.
5. **Done** — required checks pass, review findings are resolved, PR is merged, and issue is closed.

A blocked item stays visible with a blocker note; do not silently move it to Done. Reopen the issue if verification fails after a change.

### Review and defect handling

- Report a defect with observed result, expected result, reproducible steps, environment, and safe evidence.
- Classify severity by impact and priority by urgency; do not equate the two.
- Link the defect to the affected story/PR.
- Keep the item open until a fix is reviewed and the relevant regression check passes.
- Never attach credentials, customer data, or unredacted sensitive banking records.

## Test plan

| Check | Method | Pass condition |
|---|---|---|
| Story completeness | Inspect Issue #27 | Outcome, scope, priority, risk, AC, tasks and DoD are present |
| Traceability | Compare AC list to matrix | Every AC has a verification path |
| Link integrity | Open issue and PR references | Links resolve to the intended work item |
| Documentation quality | Review Markdown tables, headings and links | Content is readable and internally consistent |
| Repository safety | Run PR CI and secret scanning | Required checks succeed; no secret is introduced |
| Completion gate | Inspect PR and issue after review | PR merged and issue closed with evidence |

## Definition of Ready

- User/business outcome is stated.
- Acceptance criteria are specific and testable.
- Scope and exclusions are explicit.
- Priority and risk are recorded.
- Tasks and verification approach are understood.

## Definition of Done

- All acceptance criteria are satisfied.
- Deliverable is limited to the agreed scope.
- Documentation and links are reviewed.
- Required CI checks pass.
- Review findings are resolved or explicitly documented.
- PR is merged by the repository owner.
- Issue is closed with the merged PR and verification evidence.

## Example iteration review

At completion, record:
- What was delivered: the issue-to-PR traceability artifact.
- What verified it: linked issue, reviewed PR, CI results, and secret scanning.
- What remains: no Jira execution evidence; no claim of a team sprint or production deployment.
- Improvement opportunity: use a real Jira board and team ceremonies only when those tools and participants are actually available.

## Evidence links

- Work item: [RegReport Issue #27](https://github.com/Shital24650/RegReport/issues/27)
- Delivery branch: [docs/phase-16-agile-workflow-evidence](https://github.com/Shital24650/RegReport/tree/docs/phase-16-agile-workflow-evidence)
- Pull request: added when the increment is submitted.
