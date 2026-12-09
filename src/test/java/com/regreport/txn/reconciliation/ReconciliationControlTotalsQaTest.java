package com.regreport.txn.reconciliation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class ReconciliationControlTotalsQaTest {

    private final ControlTotalsHarness harness = new ControlTotalsHarness();

    @Test
    void reportsMatchingCountAndAmountControlsPerCurrency() {
        var result = harness.compare(
                List.of(tx("I-1", "10.00", "INR"), tx("I-2", "20.00", "INR"),
                        tx("I-3", "5.50", "USD")),
                List.of(tx("E-1", "10.00", "INR"), tx("E-2", "20.00", "INR"),
                        tx("E-3", "5.50", "USD")));

        assertEquals(0, result.get("INR").countVariance());
        assertMoney("0.00", result.get("INR").amountVariance());
        assertEquals(0, result.get("USD").countVariance());
        assertMoney("0.00", result.get("USD").amountVariance());
    }

    @Test
    void detectsPositiveExternalCountAndAmountVariance() {
        var result = harness.compare(
                List.of(tx("I-1", "10.00", "INR")),
                List.of(tx("E-1", "10.00", "INR"), tx("E-2", "2.25", "INR")));

        var inr = result.get("INR");
        assertEquals(1, inr.countVariance());
        assertMoney("2.25", inr.amountVariance());
    }

    @Test
    void detectsNegativeExternalAmountVariance() {
        var result = harness.compare(
                List.of(tx("I-1", "15.00", "INR")),
                List.of(tx("E-1", "12.75", "INR")));

        assertEquals(0, result.get("INR").countVariance());
        assertMoney("-2.25", result.get("INR").amountVariance());
    }

    @Test
    void neverCombinesDifferentCurrenciesIntoOneTotal() {
        var result = harness.compare(
                List.of(tx("I-INR", "100.00", "INR")),
                List.of(tx("E-USD", "100.00", "USD")));

        assertEquals(List.of("INR", "USD"), result.keySet().stream().toList());
        assertMoney("-100.00", result.get("INR").amountVariance());
        assertMoney("100.00", result.get("USD").amountVariance());
        assertEquals(1, result.get("INR").internalCount());
        assertEquals(0, result.get("INR").externalCount());
        assertEquals(0, result.get("USD").internalCount());
        assertEquals(1, result.get("USD").externalCount());
    }

    @Test
    void handlesEmptyAndOneSidedBatches() {
        assertTrue(harness.compare(List.of(), List.of()).isEmpty());

        var result = harness.compare(List.of(), List.of(tx("E-1", "7.00", "EUR")));
        assertEquals(1, result.get("EUR").externalCount());
        assertEquals(-1, result.get("EUR").countVariance());
        assertMoney("7.00", result.get("EUR").amountVariance());
    }

    @Test
    void usesExactDecimalArithmeticAndIgnoresScale() {
        var result = harness.compare(
                List.of(tx("I-1", "10.0", "INR"), tx("I-2", "0.10", "INR")),
                List.of(tx("E-1", "10.00", "INR"), tx("E-2", "0.100", "INR")));

        assertMoney("0.00", result.get("INR").amountVariance());
    }

    @Test
    void rejectsNullCollectionsAndInvalidRows() {
        assertThrows(IllegalArgumentException.class, () -> harness.compare(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> harness.compare(List.of(), null));
        assertThrows(IllegalArgumentException.class,
                () -> harness.compare(List.of(new Row(" ", new BigDecimal("1.00"), "INR")), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> harness.compare(List.of(tx("BAD-AMOUNT", "0.00", "INR")), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> harness.compare(List.of(tx("BAD-CURRENCY", "1.00", "inr")), List.of()));
    }

    private static Row tx(String reference, String amount, String currency) {
        return new Row(reference, new BigDecimal(amount), currency);
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    record Row(String reference, BigDecimal amount, String currency) { }

    record CurrencyControl(int internalCount, int externalCount,
                           BigDecimal internalAmount, BigDecimal externalAmount,
                           int countVariance, BigDecimal amountVariance) { }

    static final class ControlTotalsHarness {
        Map<String, CurrencyControl> compare(List<Row> internal, List<Row> external) {
            validate(internal, "internal");
            validate(external, "external");

            Map<String, List<Row>> left = byCurrency(internal);
            Map<String, List<Row>> right = byCurrency(external);
            TreeSet<String> currencies = new TreeSet<>();
            currencies.addAll(left.keySet());
            currencies.addAll(right.keySet());

            Map<String, CurrencyControl> result = new TreeMap<>();
            for (String currency : currencies) {
                List<Row> internalRows = left.getOrDefault(currency, List.of());
                List<Row> externalRows = right.getOrDefault(currency, List.of());
                BigDecimal internalTotal = total(internalRows);
                BigDecimal externalTotal = total(externalRows);
                result.put(currency, new CurrencyControl(
                        internalRows.size(), externalRows.size(), internalTotal, externalTotal,
                        externalRows.size() - internalRows.size(),
                        externalTotal.subtract(internalTotal)));
            }
            return java.util.Collections.unmodifiableMap(result);
        }

        private static Map<String, List<Row>> byCurrency(List<Row> rows) {
            Map<String, List<Row>> grouped = new TreeMap<>();
            for (Row row : rows) grouped.computeIfAbsent(row.currency(), key -> new java.util.ArrayList<>()).add(row);
            return grouped;
        }

        private static BigDecimal total(List<Row> rows) {
            return rows.stream().map(Row::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        private static void validate(List<Row> rows, String side) {
            if (rows == null) throw new IllegalArgumentException(side + " rows must not be null");
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                if (row == null || row.reference() == null || row.reference().isBlank())
                    throw new IllegalArgumentException(side + " row " + i + " has no reference");
                if (row.amount() == null || row.amount().signum() <= 0)
                    throw new IllegalArgumentException(side + " row " + i + " amount must be positive");
                if (row.currency() == null || !row.currency().matches("[A-Z]{3}"))
                    throw new IllegalArgumentException(side + " row " + i + " currency must be 3 uppercase letters");
            }
        }
    }
}
