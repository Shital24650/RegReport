# Contributing to RegReport

Thank you for helping improve RegReport. This project uses an issue-first, branch-based workflow so that changes remain reviewable and traceable.

## 1. Start with an issue

Before implementation, create or identify an issue describing the problem or feature. Include:
- Context and expected behavior.
- Acceptance criteria that can be verified.
- Relevant component (txn-service, report-service, dashboard, database, or CI).
- Risks and dependencies where applicable.

For defects, use the [Defect management workflow](docs/qa/DEFECT_MANAGEMENT.md) and the GitHub bug-report template. Record evidence and severity/priority rationale; never include secrets or real customer/banking data.

For small documentation-only corrections, a focused pull request may be sufficient.

## 2. Create a focused branch

Use a descriptive branch name:
- `feat/<short-description>`
- `fix/<short-description>`
- `test/<short-description>`
- `docs/<short-description>`
- `chore/<short-description>`

Example: `test/txn-idempotency-cases`

Do not develop directly on `main`. Do not force-push shared branches. Keep each pull request focused on one logical change.

## 3. Commit clearly

Prefer Conventional Commit-style messages:
- `feat: add transaction search filter`
- `fix: reject duplicate transaction reference`
- `test: cover invalid transaction payloads`
- `docs: clarify local Oracle setup`
- `chore: update CI workflow`

Avoid vague messages such as `update`, `changes`, or `final code`.

## 4. Open a pull request

Open a pull request against `main` and:
- Link the issue using `Closes #<number>` when appropriate.
- Explain the change and its boundaries.
- List exact verification commands and their actual outcomes.
- Link the relevant CI run and attach sanitized evidence.
- Document known limitations, risks, and rollback considerations.

Do not merge until required checks and review expectations are satisfied. If working alone, record a self-review honestly; do not describe it as an independent peer review.

## 5. Testing and evidence standards

- Run the narrowest relevant tests first, then broader checks when practical.
- Distinguish tests that passed locally from checks that passed in GitHub Actions.
- Mark checks as not run when they were not run.
- Do not invent test counts, coverage, performance numbers, production behavior, or reviewer approvals.
- Use synthetic test data. Never commit secrets, access tokens, credentials, or real customer / banking data.
- If a dependency or external environment prevents a test, document the limitation and the next verification step.

## 6. Definition of done

A change is ready to merge when:
- Acceptance criteria are met.
- Relevant tests are added or updated.
- Build and applicable checks pass, or an explicit exception is documented and approved.
- Security, data integrity, and failure behavior have been considered.
- Documentation is updated.
- The pull request has been reviewed and its feedback resolved.
- The issue is linked and can be closed by the merge.

## 7. Review etiquette

Review comments should be specific, actionable, and respectful. Explain the risk behind requested changes. Authors should respond to each material comment and push a follow-up commit rather than silently ignoring it.

See [Engineering workflow](docs/engineering/WORKFLOW.md) for the end-to-end lifecycle.
