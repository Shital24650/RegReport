# Phase 18 — Practical banking reconciliation (synthetic exercise)

## Purpose and scope
This is a reproducible QA exercise comparing a synthetic internal ledger extract with a synthetic external bank statement. The Python implementation uses only the standard library and does not change the RegReport production application. All names, references, dates, accounts and amounts are fabricated.

## Run
From the repository root:

```bash
python3 -m unittest discover -s reconciliation/phase-18 -p 'test_*.py' -v
python3 reconciliation/phase-18/reconcile.py
```

The default report date is 2026-12-09 and the default settlement timing tolerance is two calendar days. Override these with `--report-date YYYY-MM-DD` and `--timing-tolerance-days N`. Generated CSV reports are written to `reconciliation/phase-18/output/` (ignored by Git).

## Matching and exception rules
- References are grouped by the explicit related_reference on bank rows (or bank_reference if no related reference is supplied).
- Exact matching requires one ledger row, one bank payment row, the same account and currency, and equal signed amounts.
- A repeated internal reference is a duplicate internal exception. Multiple external rows are treated as a partial settlement only when every payment row is explicitly marked SETTLEMENT; otherwise they are duplicate external references.
- Fees are separate positive-charge FEE rows linked to a transaction. The fee-adjusted bank amount is settlement amount plus fee charge; it must equal the ledger amount. The fee remains separately visible in control totals.
- Reversals are signed negative amounts and must be explicitly marked REVERSAL on both sides.
- Partial settlements may contain multiple SETTLEMENT rows; their signed sum must equal the ledger amount.
- A settlement more than two calendar days from the ledger booking date is flagged DELAYED_SETTLEMENT (or PARTIAL_SETTLEMENT_DELAYED). The tolerance is configurable and is a simplified training rule, not a bank-specific SLA.
- Currency is never converted. Any currency disagreement is an exception; INR, USD, GBP and EUR are reported separately.
- Unmatched and exception rows receive aging based on the latest source date, relative to the report date: 0–2, 3–7, 8–30 and 31+ days. Reconciled outcomes are excluded from the open exception aging report.

## Output files
- `reconciliation_results.csv`: one deterministic result per reference, amounts, row counts, status and explanation.
- `exception_report.csv`: unresolved exceptions with age and aging bucket.
- `currency_control_totals.csv`: ledger totals, bank settlement totals, separately identified fees, fee-adjusted totals, amount variance and count variance for each currency.

Control totals are aggregate checks, not substitutes for transaction-level matching. A zero batch variance alone does not prove that every transaction is correct. Counts are reported separately because settlement splitting can legitimately produce more bank rows than ledger rows.

## Test coverage
Automated tests cover exact signed matches, amount and currency mismatch, fee adjustment, reversal, partial settlement, delayed settlement, duplicate references, bank-only and ledger-only items, aging, per-currency controls, invalid values and generated reports.

## Limitations
This exercise does not implement FX conversion, fee schedules, chargebacks, disputed items, tolerance-based amount matching, many-to-many allocation, bank holidays, time zones, intraday cut-offs, settlement networks, suspense accounts, general-ledger balancing, EOD close or regulatory sign-off. It is not a production reconciliation engine and does not use real statements or customer data.
