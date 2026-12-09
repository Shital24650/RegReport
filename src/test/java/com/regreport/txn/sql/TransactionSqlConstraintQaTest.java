package com.regreport.txn.sql;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.sql.Timestamp;

import static org.junit.jupiter.api.Assertions.*;

@JdbcTest(properties = "spring.flyway.enabled=false")
@Sql("/sql/transaction-sql-schema.sql")
class TransactionSqlConstraintQaTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void databaseRejectsDuplicateTransactionReferences() {
        insertValidTransaction(1L, "DUP-REF", new BigDecimal("12.3400"), "CREDIT", "RECEIVED");

        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(2L, "DUP-REF", new BigDecimal("99.0000"), "DEBIT", "ACCEPTED"));
    }

    @Test
    void databaseRejectsZeroAndNegativeAmounts() {
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(1L, "ZERO-AMOUNT", new BigDecimal("0.0000"), "CREDIT", "RECEIVED"));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(2L, "NEG-AMOUNT", new BigDecimal("-0.0001"), "DEBIT", "RECEIVED"));
    }

    @Test
    void databaseRejectsUnsupportedTransactionTypesAndStatuses() {
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(1L, "BAD-TYPE", new BigDecimal("1.0000"), "TRANSFER", "RECEIVED"));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(2L, "BAD-STATUS", new BigDecimal("1.0000"), "CREDIT", "PENDING"));
    }

    @Test
    void decimalNineteenFourAcceptsMaximumPrecisionWithoutFloatingPointLoss() {
        BigDecimal maximum = new BigDecimal("999999999999999.9999");
        insertValidTransaction(1L, "MAX-AMOUNT", maximum, "CREDIT", "ACCEPTED");

        BigDecimal stored = jdbc.queryForObject(
                "SELECT AMOUNT FROM BANK_TRANSACTION WHERE TRANSACTION_REFERENCE = ?",
                BigDecimal.class, "MAX-AMOUNT");

        assertNotNull(stored);
        assertEquals(0, maximum.compareTo(stored));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(2L, "OVERFLOW-AMOUNT",
                        new BigDecimal("1000000000000000.0000"), "CREDIT", "ACCEPTED"));
    }

    @Test
    void duplicateImportRowsCanBeStagedButCannotBothBePromoted() {
        jdbc.update("INSERT INTO STAGED_TRANSACTION VALUES (?, ?, ?)",
                1L, "PROMOTE-DUP", new BigDecimal("10.0000"));
        jdbc.update("INSERT INTO STAGED_TRANSACTION VALUES (?, ?, ?)",
                2L, "PROMOTE-DUP", new BigDecimal("10.0000"));

        insertValidTransaction(1L, "PROMOTE-DUP", new BigDecimal("10.0000"), "CREDIT", "RECEIVED");
        assertThrows(DataIntegrityViolationException.class,
                () -> insertValidTransaction(2L, "PROMOTE-DUP", new BigDecimal("10.0000"), "CREDIT", "RECEIVED"));
    }

    @Test
    void databaseRejectsNullRequiredAmount() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO BANK_TRANSACTION
                    (ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE, AMOUNT, CURRENCY,
                     TRANSACTION_TYPE, TRANSACTION_TIMESTAMP, STATUS)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, 1L, "NULL-AMOUNT", "ACC-1", null, "INR", "CREDIT",
                Timestamp.valueOf("2026-12-01 10:00:00"), "RECEIVED"));
    }

    private void insertValidTransaction(long id, String reference, BigDecimal amount,
                                        String type, String status) {
        jdbc.update("""
                INSERT INTO BANK_TRANSACTION
                    (ID, TRANSACTION_REFERENCE, ACCOUNT_REFERENCE, AMOUNT, CURRENCY,
                     TRANSACTION_TYPE, TRANSACTION_TIMESTAMP, STATUS)
                VALUES (?, ?, ?, ?, 'INR', ?, ?, ?)
                """, id, reference, "ACC-SYNTHETIC", amount, type,
                Timestamp.valueOf("2026-12-01 10:00:00"), status);
    }
}
