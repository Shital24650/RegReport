package com.regreport.txn.reconciliation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ReconciliationQaTest {

    private final ReconciliationHarness harness = new ReconciliationHarness();

    @Test
    void matchesRecordsWhenReferenceAmountAndCurrencyAgree() {
        var result = harness.reconcile(
                List.of(tx("REF-100", "125.50", "INR")),
                List.of(tx("REF-100", "125.50", "INR")));

        assertEquals(1, result.size());
        assertEquals(Status.MATCHED, result.getFirst().status());
    }

    @Test
    void reportsInternalOnlyAndExternalOnlyRecords() {
        var result = harness.reconcile(
                List.of(tx("INTERNAL-1", "10.00", "INR")),
                List.of(tx("EXTERNAL-1", "20.00", "INR")));

        assertEquals(Status.INTERNAL_ONLY, statusFor(result, "INTERNAL-1"));
        assertEquals(Status.EXTERNAL_ONLY, statusFor(result, "EXTERNAL-1"));
    }

    @Test
    void detectsAmountMismatchWithoutTreatingItAsAMatch() {
        var result = harness.reconcile(
                List.of(tx("REF-200", "100.00", "INR")),
                List.of(tx("REF-200", "100.01", "INR")));

        assertEquals(Status.AMOUNT_MISMATCH, statusFor(result, "REF-200"));
    }

    @Test
    void detectsCurrencyMismatchEvenWhenAmountsAgree() {
        var result = harness.reconcile(
                List.of(tx("REF-300", "100.00", "INR")),
                List.of(tx("REF-300", "100.00", "USD")));

        assertEquals(Status.CURRENCY_MISMATCH, statusFor(result, "REF-300"));
    }

    @Test
    void flagsDuplicateReferencesOnEitherSideAsAmbiguous() {
        var internal = List.of(tx("DUP-1", "10.00", "INR"), tx("DUP-1", "10.00", "INR"));
        var external = List.of(tx("DUP-1", "10.00", "INR"));

        var result = harness.reconcile(internal, external);

        assertEquals(1, result.size());
        assertEquals(Status.DUPLICATE_REFERENCE, result.getFirst().status());
    }

    @Test
    void flagsDuplicatesOnExternalSideAsAmbiguous() {
        var result = harness.reconcile(
                List.of(tx("DUP-2", "10.00", "INR")),
                List.of(tx("DUP-2", "10.00", "INR"), tx("DUP-2", "11.00", "INR")));

        assertEquals(Status.DUPLICATE_REFERENCE, statusFor(result, "DUP-2"));
    }

    @Test
    void returnsStableReferenceSortedResultsRegardlessOfInputOrder() {
        var first = harness.reconcile(
                List.of(tx("B-2", "2.00", "INR"), tx("A-1", "1.00", "INR")),
                List.of(tx("B-2", "2.00", "INR"), tx("A-1", "1.00", "INR")));
        var second = harness.reconcile(
                List.of(tx("A-1", "1.00", "INR"), tx("B-2", "2.00", "INR")),
                List.of(tx("A-1", "1.00", "INR"), tx("B-2", "2.00", "INR")));

        assertEquals(first, second);
        assertEquals(List.of("A-1", "B-2"), first.stream().map(Result::reference).toList());
    }

    @Test
    void rejectsNullCollectionsAndInvalidRows() {
        assertThrows(IllegalArgumentException.class, () -> harness.reconcile(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> harness.reconcile(List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> harness.reconcile(
                List.of(new Transaction(" ", new BigDecimal("1.00"), "INR")), List.of()));
        assertThrows(IllegalArgumentException.class, () -> harness.reconcile(
                List.of(tx("BAD-AMOUNT", "0.00", "INR")), List.of()));
        assertThrows(IllegalArgumentException.class, () -> harness.reconcile(
                List.of(tx("BAD-CURRENCY", "1.00", "inr")), List.of()));
    }

    @Test
    void treatsDecimalScaleAsNumericValueRatherThanText() {
        var result = harness.reconcile(
                List.of(tx("SCALE-1", "10.0", "INR")),
                List.of(tx("SCALE-1", "10.00", "INR")));

        assertEquals(Status.MATCHED, statusFor(result, "SCALE-1"));
    }

    private static Transaction tx(String reference, String amount, String currency) {
        return new Transaction(reference, new BigDecimal(amount), currency);
    }

    private static Status statusFor(List<Result> results, String reference) {
        return results.stream().filter(r -> r.reference().equals(reference))
                .findFirst().orElseThrow().status();
    }

    enum Status {
        MATCHED, INTERNAL_ONLY, EXTERNAL_ONLY, AMOUNT_MISMATCH,
        CURRENCY_MISMATCH, DUPLICATE_REFERENCE
    }

    record Transaction(String reference, BigDecimal amount, String currency) { }

    record Result(String reference, Status status) { }

    /**
     * Test-only comparator. It deliberately does not post, settle, or mutate transactions.
     */
    static final class ReconciliationHarness {
        List<Result> reconcile(List<Transaction> internal, List<Transaction> external) {
            validateCollection(internal, "internal");
            validateCollection(external, "external");

            Map<String, List<Transaction>> internalByRef = group(internal);
            Map<String, List<Transaction>> externalByRef = group(external);
            TreeSet<String> references = new TreeSet<>();
            references.addAll(internalByRef.keySet());
            references.addAll(externalByRef.keySet());

            return references.stream().map(reference -> classify(reference,
                    internalByRef.getOrDefault(reference, List.of()),
                    externalByRef.getOrDefault(reference, List.of()))).toList();
        }

        private static Map<String, List<Transaction>> group(List<Transaction> rows) {
            return rows.stream().collect(Collectors.groupingBy(Transaction::reference));
        }

        private static void validateCollection(List<Transaction> rows, String side) {
            if (rows == null) {
                throw new IllegalArgumentException(side + " rows must not be null");
            }
            for (int i = 0; i < rows.size(); i++) {
                Transaction row = rows.get(i);
                if (row == null || row.reference() == null || row.reference().isBlank()) {
                    throw new IllegalArgumentException(side + " row " + i + " has no reference");
                }
                if (row.amount() == null || row.amount().signum() <= 0) {
                    throw new IllegalArgumentException(side + " row " + i + " amount must be positive");
                }
                if (row.currency() == null || !row.currency().matches("[A-Z]{3}")) {
                    throw new IllegalArgumentException(side + " row " + i + " currency must be 3 uppercase letters");
                }
            }
        }

        private static Result classify(String reference, List<Transaction> internal,
                                       List<Transaction> external) {
            if (internal.size() > 1 || external.size() > 1) {
                return new Result(reference, Status.DUPLICATE_REFERENCE);
            }
            if (internal.isEmpty()) return new Result(reference, Status.EXTERNAL_ONLY);
            if (external.isEmpty()) return new Result(reference, Status.INTERNAL_ONLY);
            Transaction left = internal.getFirst();
            Transaction right = external.getFirst();
            if (!left.currency().equals(right.currency())) {
                return new Result(reference, Status.CURRENCY_MISMATCH);
            }
            if (left.amount().compareTo(right.amount()) != 0) {
                return new Result(reference, Status.AMOUNT_MISMATCH);
            }
            return new Result(reference, Status.MATCHED);
        }
    }
}
