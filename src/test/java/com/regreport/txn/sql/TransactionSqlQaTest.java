package com.regreport.txn.sql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@JdbcTest(properties = "spring.flyway.enabled=false")
@Sql("/sql/transaction-sql-schema.sql")
class TransactionSqlQaTest {
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertSyntheticFixtures() {
        jdbc.update("INSERT INTO ACCOUNT_REFERENCE (ACCOUNT_REFERENCE, ACCOUNT_NAME) VALUES (?, ?)",
                "ACC-100", "Synthetic Retail");
        jdbc.update("INSERT INTO ACCOUNT_REFERENCE (ACCOUNT_REFERENCE, ACCOUNT_NAME) VALUES (?, ?)",
                "ACC-200", "Synthetic Business");
        jdbc.update("INSERT INTO ACCOUNT_REFERENCE (ACCOUNT_REFERENCE, ACCOUNT_NAME) VALUES (?, ?)",
                "ACC-EMPTY", "Synthetic Empty");

        insertTransaction(1L, "TX-001", "ACC-100", "100.0000", "CREDIT",
                "2026-12-01 09:00:00", "ACCEPTED");
        insertTransaction(2L, "TX-002", "ACC-100", "25.0000", "DEBIT",
                "2026-12-01 10:00:00", "ACCEPTED");
        insertTransaction(3L, "TX-003", "ACC-100", "50.0000", "CREDIT",
                "2026-12-02 10:00:00", "REJECTED");
        insertTransaction(4L, "TX-004", "ACC-200", "75.0000", "DEBIT",
                "2026-12-02 12:00:00", "ACCEPTED");
        // Deliberate orphan reference to exercise a LEFT JOIN integrity query.
        insertTransaction(5L, "TX-005", "ACC-MISSING", "10.0000", "CREDIT",
                "2026-12-02 13:00:00", "ACCEPTED");
    }

    private void insertTransaction(long id, String reference, String account, String amount,
                                   String type, String timestamp, String status) {
        jdbc.update("""
                INSERT INTO BANK_TRANSACTION
                    (ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE, AMOUNT, CURRENCY,
                     TRANSACTION_TYPE, TRANSACTION_TIMESTAMP, STATUS)
                VALUES (?, ?, ?, ?, 'INR', ?, ?, ?)
                """,
                id, reference, account, new BigDecimal(amount), type,
                Timestamp.valueOf(timestamp), status);
    }

    @Test
    void joinsAccountsAndAggregatesAcceptedCreditsAndDebits() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.ACCOUNT_REFERENCE,
                       COUNT(t.ID) AS TRANSACTION_COUNT,
                       COALESCE(SUM(CASE WHEN t.TRANSACTION_TYPE = 'CREDIT' THEN t.AMOUNT ELSE 0 END), 0)
                           AS CREDIT_TOTAL,
                       COALESCE(SUM(CASE WHEN t.TRANSACTION_TYPE = 'DEBIT' THEN t.AMOUNT ELSE 0 END), 0)
                           AS DEBIT_TOTAL
                  FROM ACCOUNT_REFERENCE a
                  LEFT JOIN BANK_TRANSACTION t
                    ON t.ACCOUNT_REFERENCE = a.ACCOUNT_REFERENCE
                   AND t.STATUS = ?
                 GROUP BY a.ACCOUNT_REFERENCE
                 ORDER BY a.ACCOUNT_REFERENCE
                """, "ACCEPTED");

        assertEquals(3, rows.size());
        assertEquals("ACC-100", rows.get(0).get("ACCOUNT_REFERENCE"));
        assertEquals(2L, ((Number) rows.get(0).get("TRANSACTION_COUNT")).longValue());
        assertMoney("100.0000", rows.get(0).get("CREDIT_TOTAL"));
        assertMoney("25.0000", rows.get(0).get("DEBIT_TOTAL"));

        assertEquals("ACC-200", rows.get(1).get("ACCOUNT_REFERENCE"));
        assertEquals(1L, ((Number) rows.get(1).get("TRANSACTION_COUNT")).longValue());
        assertMoney("0.0000", rows.get(1).get("CREDIT_TOTAL"));
        assertMoney("75.0000", rows.get(1).get("DEBIT_TOTAL"));

        assertEquals("ACC-EMPTY", rows.get(2).get("ACCOUNT_REFERENCE"));
        assertEquals(0L, ((Number) rows.get(2).get("TRANSACTION_COUNT")).longValue());
    }

    @Test
    void filtersByStatusAndHalfOpenTimestampRangeUsingBoundParameters() {
        List<String> references = jdbc.query("""
                SELECT TRANSACTION_REFERENCE
                  FROM BANK_TRANSACTION
                 WHERE STATUS = ?
                   AND TRANSACTION_TIMESTAMP >= ?
                   AND TRANSACTION_TIMESTAMP < ?
                 ORDER BY ID
                """,
                (rs, rowNum) -> rs.getString("TRANSACTION_REFERENCE"),
                "ACCEPTED",
                Timestamp.valueOf("2026-12-01 00:00:00"),
                Timestamp.valueOf("2026-12-02 00:00:00"));

        assertEquals(List.of("TX-001", "TX-002"), references);
    }

    @Test
    void findsDuplicateReferencesInAnImportStagingTableWithHaving() {
        jdbc.update("INSERT INTO STAGED_TRANSACTION VALUES (?, ?, ?)",
                1L, "IMPORT-DUP-1", new BigDecimal("10.0000"));
        jdbc.update("INSERT INTO STAGED_TRANSACTION VALUES (?, ?, ?)",
                2L, "IMPORT-DUP-1", new BigDecimal("10.0000"));
        jdbc.update("INSERT INTO STAGED_TRANSACTION VALUES (?, ?, ?)",
                3L, "IMPORT-UNIQUE", new BigDecimal("20.0000"));

        List<String> duplicates = jdbc.query("""
                SELECT TRANSACTION_REFERENCE
                  FROM STAGED_TRANSACTION
                 GROUP BY TRANSACTION_REFERENCE
                HAVING COUNT(*) > 1
                 ORDER BY TRANSACTION_REFERENCE
                """, (rs, rowNum) -> rs.getString(1));

        assertEquals(List.of("IMPORT-DUP-1"), duplicates);
    }

    @Test
    void identifiesTransactionsWhoseAccountReferenceIsMissing() {
        List<String> orphanReferences = jdbc.query("""
                SELECT t.TRANSACTION_REFERENCE
                  FROM BANK_TRANSACTION t
                  LEFT JOIN ACCOUNT_REFERENCE a
                    ON a.ACCOUNT_REFERENCE = t.ACCOUNT_REFERENCE
                 WHERE a.ACCOUNT_REFERENCE IS NULL
                 ORDER BY t.ID
                """, (rs, rowNum) -> rs.getString(1));

        assertEquals(List.of("TX-005"), orphanReferences);
    }

    @Test
    void treatsUserSuppliedFilterAsDataRatherThanSql() {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM BANK_TRANSACTION
                 WHERE ACCOUNT_REFERENCE = ?
                """, Integer.class, "ACC-100' OR '1'='1");

        assertEquals(0, count);
    }

    private void assertMoney(String expected, Object actual) {
        assertNotNull(actual);
        assertEquals(0, new BigDecimal(expected).compareTo((BigDecimal) actual));
    }
}
