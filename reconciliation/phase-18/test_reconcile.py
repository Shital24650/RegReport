import csv
import sys
import tempfile
import unittest
from datetime import date
from decimal import Decimal
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from reconcile import parse_bank, parse_ledger, reconcile, run  # noqa: E402


class Phase18ReconciliationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = HERE / "data"
        cls.ledger = parse_ledger(list(csv.DictReader((cls.data / "internal_ledger.csv").open(encoding="utf-8"))))
        cls.bank = parse_bank(list(csv.DictReader((cls.data / "bank_statement.csv").open(encoding="utf-8"))))
        cls.results, cls.exceptions, cls.controls = reconcile(cls.ledger, cls.bank, date(2026, 12, 9), 2)
        cls.by_ref = {row["reference"]: row for row in cls.results}

    def test_exact_match_and_signed_debit(self):
        self.assertEqual(self.by_ref["REF-1001"]["status"], "MATCHED")
        self.assertEqual(self.by_ref["REF-1002"]["status"], "MATCHED")

    def test_amount_mismatch_and_explicit_fee(self):
        self.assertEqual(self.by_ref["REF-1003"]["status"], "AMOUNT_MISMATCH")
        fee = self.by_ref["REF-1008"]
        self.assertEqual(fee["status"], "BANK_FEE")
        self.assertEqual(Decimal(fee["adjusted_bank_amount"]), Decimal("1000.00"))

    def test_partial_settlement(self):
        row = self.by_ref["REF-1004"]
        self.assertEqual(row["status"], "PARTIAL_SETTLEMENT")
        self.assertEqual(row["settlement_rows"], 2)
        self.assertEqual(Decimal(row["bank_settlement_amount"]), Decimal("1200.00"))

    def test_reversal_uses_signed_amount(self):
        self.assertEqual(self.by_ref["REF-1007"]["status"], "REVERSAL_MATCHED")
        self.assertEqual(Decimal(self.by_ref["REF-1007"]["ledger_amount"]), Decimal("-400.00"))

    def test_delayed_settlement(self):
        row = self.by_ref["REF-1009"]
        self.assertEqual(row["status"], "DELAYED_SETTLEMENT")
        self.assertEqual(row["currency"], "INR")

    def test_currency_mismatch(self):
        self.assertEqual(self.by_ref["REF-1010"]["status"], "CURRENCY_MISMATCH")

    def test_duplicate_and_one_sided_references(self):
        self.assertEqual(self.by_ref["REF-DUP-01"]["status"], "DUPLICATE_INTERNAL_REFERENCE")
        self.assertEqual(self.by_ref["BANK-ONLY-01"]["status"], "EXTERNAL_ONLY")
        self.assertEqual(self.by_ref["REF-1011"]["status"], "INTERNAL_ONLY")

    def test_exception_aging_is_deterministic(self):
        exceptions = {row["reference"]: row for row in self.exceptions}
        self.assertEqual(exceptions["REF-1003"]["aging_bucket"], "3-7 days")
        self.assertEqual(exceptions["REF-1009"]["aging_bucket"], "0-2 days")
        self.assertIn("aging_bucket", exceptions["REF-1010"])

    def test_currency_control_totals_do_not_mix_currencies(self):
        controls = {row["currency"]: row for row in self.controls}
        self.assertIn("INR", controls)
        self.assertIn("EUR", controls)
        self.assertEqual(controls["EUR"]["bank_settlement_total"], "300.00")
        self.assertIn("USD", controls)  # ledger-only USD still creates a USD control row\n        self.assertEqual(controls["USD"]["bank_settlement_total"], "0")

    def test_control_total_includes_fee_adjustment_separately(self):
        inr = next(row for row in self.controls if row["currency"] == "INR")
        self.assertEqual(inr["bank_fee_total"], "10.00")
        self.assertEqual(Decimal(inr["bank_adjusted_total"]),
                         Decimal(inr["bank_settlement_total"]) + Decimal("10.00"))

    def test_invalid_amount_and_negative_fee_rejected(self):
        with self.assertRaisesRegex(ValueError, "finite, non-zero"):
            parse_ledger([{"transaction_reference":"X","account_id":"A","amount":"NaN","currency":"INR","booking_date":"2026-12-01","entry_type":"PAYMENT"}])
        with self.assertRaisesRegex(ValueError, "positive charge"):
            parse_bank([{"bank_reference":"F","related_reference":"X","account_id":"A","amount":"-1","currency":"INR","value_date":"2026-12-01","entry_type":"FEE"}])

    def test_output_files_are_generated(self):
        with tempfile.TemporaryDirectory() as tmp:
            run(self.data / "internal_ledger.csv", self.data / "bank_statement.csv",
                Path(tmp), date(2026, 12, 9), 2)
            for name in ("reconciliation_results.csv", "exception_report.csv", "currency_control_totals.csv"):
                self.assertTrue((Path(tmp) / name).is_file(), name)

    def test_zero_negative_timing_tolerance_rejected(self):
        with self.assertRaisesRegex(ValueError, "cannot be negative"):
            reconcile(self.ledger, self.bank, date(2026, 12, 9), -1)


if __name__ == "__main__":
    unittest.main(verbosity=2)
