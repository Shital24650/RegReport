#!/usr/bin/env python3
"""Deterministic, test-only reconciliation of synthetic ledger and bank CSV files."""
from __future__ import annotations

import argparse
import csv
from collections import defaultdict
from datetime import date
from decimal import Decimal, InvalidOperation
from pathlib import Path

ZERO = Decimal("0")
VALID_CURRENCIES = {"INR", "USD", "GBP", "EUR"}
LEDGER_TYPES = {"PAYMENT", "REVERSAL"}
BANK_TYPES = {"PAYMENT", "SETTLEMENT", "REVERSAL", "FEE"}
RECONCILED = {"MATCHED", "BANK_FEE", "REVERSAL_MATCHED", "PARTIAL_SETTLEMENT"}


def money(raw: str, field: str) -> Decimal:
    try:
        value = Decimal(raw)
    except (InvalidOperation, TypeError):
        raise ValueError(f"{field} must be a valid decimal amount")
    if not value.is_finite() or value == ZERO:
        raise ValueError(f"{field} must be a finite, non-zero amount")
    return value


def read_csv(path: Path, required: set[str]) -> list[dict[str, str]]:
    with path.open(newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        if reader.fieldnames is None or not required.issubset(set(reader.fieldnames)):
            missing = sorted(required - set(reader.fieldnames or []))
            raise ValueError(f"{path.name} is missing required columns: {', '.join(missing)}")
        return list(reader)


def parse_ledger(rows: list[dict[str, str]]) -> list[dict]:
    parsed = []
    for number, row in enumerate(rows, 2):
        ref = (row.get("transaction_reference") or "").strip()
        account = (row.get("account_id") or "").strip()
        currency = (row.get("currency") or "").strip()
        kind = (row.get("entry_type") or "").strip().upper()
        if not ref or not account:
            raise ValueError(f"ledger row {number}: reference and account_id are required")
        if currency not in VALID_CURRENCIES:
            raise ValueError(f"ledger row {number}: unsupported currency '{currency}'")
        if kind not in LEDGER_TYPES:
            raise ValueError(f"ledger row {number}: entry_type must be PAYMENT or REVERSAL")
        parsed.append({
            "reference": ref, "account": account, "currency": currency,
            "amount": money(row.get("amount", ""), f"ledger row {number} amount"),
            "date": date.fromisoformat(row.get("booking_date", "")), "kind": kind,
        })
    return parsed


def parse_bank(rows: list[dict[str, str]]) -> list[dict]:
    parsed = []
    for number, row in enumerate(rows, 2):
        bank_ref = (row.get("bank_reference") or "").strip()
        related = (row.get("related_reference") or "").strip()
        account = (row.get("account_id") or "").strip()
        currency = (row.get("currency") or "").strip()
        kind = (row.get("entry_type") or "").strip().upper()
        if not bank_ref or not account:
            raise ValueError(f"bank row {number}: bank_reference and account_id are required")
        if currency not in VALID_CURRENCIES:
            raise ValueError(f"bank row {number}: unsupported currency '{currency}'")
        if kind not in BANK_TYPES:
            raise ValueError(f"bank row {number}: unsupported entry_type '{kind}'")
        amount = money(row.get("amount", ""), f"bank row {number} amount")
        if kind == "FEE" and amount < ZERO:
            raise ValueError(f"bank row {number}: fee amount must be a positive charge")
        if kind != "FEE" and amount == ZERO:
            raise ValueError(f"bank row {number}: transaction amount cannot be zero")
        parsed.append({
            "bank_reference": bank_ref, "reference": related or bank_ref,
            "account": account, "currency": currency, "amount": amount,
            "date": date.fromisoformat(row.get("value_date", "")), "kind": kind,
        })
    return parsed


def age_bucket(days: int) -> str:
    if days <= 2:
        return "0-2 days"
    if days <= 7:
        return "3-7 days"
    if days <= 30:
        return "8-30 days"
    return "31+ days"


def reconcile(ledger: list[dict], bank: list[dict], report_date: date, timing_tolerance_days: int = 2) -> tuple[list[dict], list[dict], list[dict]]:
    if timing_tolerance_days < 0:
        raise ValueError("timing_tolerance_days cannot be negative")
    ledger_by_ref: dict[str, list[dict]] = defaultdict(list)
    bank_by_ref: dict[str, list[dict]] = defaultdict(list)
    for row in ledger:
        ledger_by_ref[row["reference"]].append(row)
    for row in bank:
        bank_by_ref[row["reference"]].append(row)

    results = []
    exceptions = []
    for ref in sorted(set(ledger_by_ref) | set(bank_by_ref)):
        left = ledger_by_ref.get(ref, [])
        right = bank_by_ref.get(ref, [])
        fees = [r for r in right if r["kind"] == "FEE"]
        settlements = [r for r in right if r["kind"] != "FEE"]
        status = "UNCLASSIFIED"
        reason = ""
        ledger_amount = sum((r["amount"] for r in left), ZERO)
        bank_amount = sum((r["amount"] for r in settlements), ZERO)
        fee_amount = sum((r["amount"] for r in fees), ZERO)
        currency = left[0]["currency"] if left else (right[0]["currency"] if right else "")
        account = left[0]["account"] if left else (right[0]["account"] if right else "")
        latest_date = max([r["date"] for r in left + right], default=report_date)

        if len(left) > 1:
            status, reason = "DUPLICATE_INTERNAL_REFERENCE", "More than one ledger row uses this transaction reference."
        elif not left:
            status, reason = "EXTERNAL_ONLY", "Statement reference has no internal ledger transaction."
        elif not settlements:
            status, reason = "INTERNAL_ONLY", "Ledger transaction has no bank settlement line."
        elif len(settlements) > 1 and not all(r["kind"] == "SETTLEMENT" for r in settlements):
            status, reason = "DUPLICATE_EXTERNAL_REFERENCE", "Multiple bank rows exist but are not explicitly marked as partial settlements."
        elif len(settlements) > 1 and len({(r["account"], r["currency"]) for r in settlements}) != 1:
            status, reason = "INVALID_PARTIAL_SETTLEMENT", "Partial settlement lines disagree on account or currency."
        elif any(r["account"] != left[0]["account"] for r in settlements + fees):
            status, reason = "ACCOUNT_MISMATCH", "Internal and external account identifiers differ."
        elif any(r["currency"] != left[0]["currency"] for r in settlements + fees):
            status, reason = "CURRENCY_MISMATCH", "Internal and external currency codes differ."
        elif left[0]["kind"] == "REVERSAL" and not all(r["kind"] == "REVERSAL" for r in settlements):
            status, reason = "REVERSAL_TYPE_MISMATCH", "Ledger reversal is not represented by bank reversal entries."
        elif left[0]["kind"] != "REVERSAL" and any(r["kind"] == "REVERSAL" for r in settlements):
            status, reason = "REVERSAL_TYPE_MISMATCH", "Bank reversal has no corresponding ledger reversal entry."
        elif bank_amount + fee_amount != ledger_amount:
            status, reason = "AMOUNT_MISMATCH", "Bank settlement plus explicit fee charges does not equal ledger amount."
        else:
            day_gap = max(abs((r["date"] - left[0]["date"]).days) for r in settlements)
            if len(settlements) > 1:
                status = "PARTIAL_SETTLEMENT"
                reason = f"{len(settlements)} explicit settlement lines sum to the ledger amount."
            elif fees:
                status = "BANK_FEE"
                reason = "Net bank settlement plus separately identified fee equals ledger amount."
            elif left[0]["kind"] == "REVERSAL":
                status = "REVERSAL_MATCHED"
                reason = "Signed reversal amount and reference agree."
            else:
                status = "MATCHED"
                reason = "Unique reference, account, currency and amount agree."
            if day_gap > timing_tolerance_days:
                status = "DELAYED_SETTLEMENT" if len(settlements) == 1 else "PARTIAL_SETTLEMENT_DELAYED"
                reason += f" Settlement date differs by {day_gap} days (tolerance {timing_tolerance_days})."

        result = {
            "reference": ref, "account_id": account, "currency": currency,
            "status": status, "ledger_amount": str(ledger_amount),
            "bank_settlement_amount": str(bank_amount), "bank_fee_amount": str(fee_amount),
            "adjusted_bank_amount": str(bank_amount + fee_amount),
            "variance_bank_adjusted_minus_ledger": str(bank_amount + fee_amount - ledger_amount),
            "ledger_rows": len(left), "settlement_rows": len(settlements), "fee_rows": len(fees),
            "reason": reason,
        }
        results.append(result)
        if status not in RECONCILED:
            age_days = max(0, (report_date - latest_date).days)
            exceptions.append({
                "reference": ref, "status": status, "currency": currency,
                "age_days": age_days, "aging_bucket": age_bucket(age_days),
                "reason": reason,
            })

    currencies = sorted({r["currency"] for r in ledger + bank})
    controls = []
    for currency in currencies:
        lrows = [r for r in ledger if r["currency"] == currency]
        brows = [r for r in bank if r["currency"] == currency and r["kind"] != "FEE"]
        frows = [r for r in bank if r["currency"] == currency and r["kind"] == "FEE"]
        ltotal = sum((r["amount"] for r in lrows), ZERO)
        btotal = sum((r["amount"] for r in brows), ZERO)
        ftotal = sum((r["amount"] for r in frows), ZERO)
        controls.append({
            "currency": currency, "ledger_count": len(lrows), "ledger_total": str(ltotal),
            "bank_settlement_count": len(brows), "bank_settlement_total": str(btotal),
            "bank_fee_count": len(frows), "bank_fee_total": str(ftotal),
            "bank_adjusted_total": str(btotal + ftotal),
            "adjusted_variance_bank_minus_ledger": str(btotal + ftotal - ltotal),
            "count_variance_settlements_minus_ledger": len(brows) - len(lrows),
        })
    return results, exceptions, controls


def write_csv(path: Path, rows: list[dict], fields: list[str]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)


def run(ledger_path: Path, bank_path: Path, output_dir: Path, report_date: date, tolerance: int) -> tuple[list[dict], list[dict], list[dict]]:
    ledger = parse_ledger(read_csv(ledger_path, {"transaction_reference", "account_id", "amount", "currency", "booking_date", "entry_type"}))
    bank = parse_bank(read_csv(bank_path, {"bank_reference", "related_reference", "account_id", "amount", "currency", "value_date", "entry_type"}))
    results, exceptions, controls = reconcile(ledger, bank, report_date, tolerance)
    write_csv(output_dir / "reconciliation_results.csv", results, list(results[0]) if results else ["reference", "status"])
    write_csv(output_dir / "exception_report.csv", exceptions, ["reference", "status", "currency", "age_days", "aging_bucket", "reason"])
    write_csv(output_dir / "currency_control_totals.csv", controls, ["currency", "ledger_count", "ledger_total", "bank_settlement_count", "bank_settlement_total", "bank_fee_count", "bank_fee_total", "bank_adjusted_total", "adjusted_variance_bank_minus_ledger", "count_variance_settlements_minus_ledger"])
    return results, exceptions, controls


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ledger", type=Path, default=Path(__file__).parent / "data/internal_ledger.csv")
    parser.add_argument("--bank", type=Path, default=Path(__file__).parent / "data/bank_statement.csv")
    parser.add_argument("--output", type=Path, default=Path(__file__).parent / "output")
    parser.add_argument("--report-date", type=date.fromisoformat, default=date(2026, 12, 9))
    parser.add_argument("--timing-tolerance-days", type=int, default=2)
    args = parser.parse_args()
    results, exceptions, controls = run(args.ledger, args.bank, args.output, args.report_date, args.timing_tolerance_days)
    print(f"Processed {len(results)} references; {len(exceptions)} unresolved exceptions.")
    for row in results:
        print(f"{row['reference']}: {row['status']}")
    for row in controls:
        print(f"{row['currency']} adjusted control variance: {row['adjusted_variance_bank_minus_ledger']}")


if __name__ == "__main__":
    main()
