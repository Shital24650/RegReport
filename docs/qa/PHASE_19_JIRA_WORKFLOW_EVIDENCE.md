# Phase 19 — Jira workflow evidence

## Purpose

This document records a real Jira workflow exercise for the RegReport QA portfolio. The work was tracked in the Jira project **My Kanban Project** (`KAN`) using an Epic, Stories, Tasks, assignees, priorities, descriptions with acceptance criteria, evidence links, workflow statuses, and a review comment.

Jira project: https://shitalparab2605.atlassian.net/browse/KAN

## Jira work items

| Key | Type | Summary | Purpose |
|---|---|---|---|
| [KAN-1](https://shitalparab2605.atlassian.net/browse/KAN-1) | Epic | QA Reconciliation Delivery – Phase 19 | Groups the portfolio QA workflow |
| [KAN-2](https://shitalparab2605.atlassian.net/browse/KAN-2) | Story | Traceable acceptance criteria for reconciliation outcomes | Defines match, exception, fee, reversal, partial/delayed settlement and control-total expectations |
| [KAN-3](https://shitalparab2605.atlassian.net/browse/KAN-3) | Story | Oracle SQL validation against synthetic ledger data | Defines SQL assertion and Oracle CI evidence expectations |
| [KAN-4](https://shitalparab2605.atlassian.net/browse/KAN-4) | Task | Defect exercise: duplicate external reference must be quarantined | Tracks a deliberately synthetic duplicate-reference scenario |
| [KAN-5](https://shitalparab2605.atlassian.net/browse/KAN-5) | Task | Review Jira QA evidence and record completion criteria | Records evidence review and explicit scope limitations |

## Acceptance criteria and linked verification

### KAN-2 — Reconciliation outcomes

The story describes expected outcomes for exact reference/amount/currency matches; missing, duplicate, amount- and currency-mismatch exceptions; fees; reversals; partial and delayed settlements; and per-currency control totals with explainable signed variances.

Verification:
- Phase 18 GitHub Actions run: https://github.com/Shital24650/RegReport/actions/runs/48275561295
- Phase 18 artifact: https://github.com/Shital24650/RegReport/actions/runs/48275561295/artifacts/16269927121
- Workflow job completed successfully. The run generated reconciliation reports from synthetic CSV fixtures.

### KAN-3 — Oracle SQL validation

The story describes CTE and analytic SQL assertions, date-window and duplicate-reference checks, bank-only/ledger-only/amount-mismatch cases, exact unambiguous MERGE behavior, control totals and decimal precision.

Verification:
- Phase 17 GitHub Actions run: https://github.com/Shital24650/RegReport/actions/runs/48274257705
- Phase 17 artifact: https://github.com/Shital24650/RegReport/actions/runs/48274257705/artifacts/16268606414
- Oracle Database Free ran ephemerally in CI. The workflow job completed successfully.

### KAN-4 — Synthetic defect exercise

The exercise states that duplicate external references must be treated as ambiguous exceptions, not silently allocated as exact matches. This is a deliberately created portfolio exercise, not a real production defect or customer incident.

Verification uses the Phase 18 CI run and artifact linked above.

## Workflow and review evidence

- Work items were created under Epic KAN-1.
- KAN-2, KAN-3 and KAN-4 were assigned to the portfolio owner and moved to In Progress during the exercise.
- KAN-5 was assigned, moved to In Progress, reviewed, had a review comment recorded, and was transitioned to Done after the checklist was completed.
- KAN-5 records the review checklist, evidence references and limitations.
- The project uses a Kanban workflow. No sprint execution or story-point estimation is claimed.

## Limitations

- All reconciliation records and defect scenarios are synthetic.
- Oracle Database Free was started ephemerally in GitHub Actions; this is not production Oracle operations.
- The Jira project demonstrates personal portfolio workflow practice, not employment on a production banking team or a commercial Scrum team.
- The available project issue types did not include Bug; KAN-4 is therefore a Task explicitly labelled as a synthetic defect exercise.
- GitHub Actions job and artifact metadata were checked. The artifact ZIP files were not independently downloaded and inspected as part of the KAN-5 review.
- No production customer data, real bank statements, live banking integrations, or production incidents were used.

## Honest portfolio claim

This evidence supports the claim that the candidate has practised creating and tracking Jira Epics, Stories and Tasks; writing acceptance criteria; assigning work; moving issues through a Kanban workflow; recording a review comment; and linking work items to automated CI evidence. It does not establish production Jira administration, commercial Scrum delivery, or real banking operations experience.
