package com.regreport.txn.service;

import com.regreport.txn.domain.*;
import com.regreport.txn.dto.*;
import com.regreport.txn.exception.DuplicateTransactionException;
import com.regreport.txn.repository.TransactionRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankingTransactionQaTest {
    private static final Instant TIMESTAMP = Instant.parse("2026-12-01T10:15:30Z");

    @Mock TransactionRepository repository;
    @InjectMocks TransactionService service;

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    private CreateTransactionRequest request(BigDecimal amount, String currency,
                                               TransactionType type, String reference,
                                               String account, String description) {
        return new CreateTransactionRequest(reference, account, amount, currency, type,
                TIMESTAMP, description);
    }

    @Test
    void acceptsMinimumSupportedAmountAndMaximumDecimalPrecision() {
        CreateTransactionRequest minimum = request(new BigDecimal("0.0001"), "INR",
                TransactionType.DEBIT, "TX-MIN", "ACC-1", null);
        CreateTransactionRequest maximum = request(new BigDecimal("999999999999999.9999"), "INR",
                TransactionType.CREDIT, "TX-MAX", "ACC-1", null);

        assertTrue(validator.validate(minimum).isEmpty());
        assertTrue(validator.validate(maximum).isEmpty());
    }

    @Test
    void rejectsAmountsBelowMinimum() {
        CreateTransactionRequest request = request(new BigDecimal("0.0000"), "INR",
                TransactionType.DEBIT, "TX-ZERO", "ACC-1", null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("amount")));
    }

    @Test
    void rejectsAmountWithMoreThanFourFractionDigits() {
        CreateTransactionRequest request = request(new BigDecimal("12.12345"), "INR",
                TransactionType.DEBIT, "TX-SCALE", "ACC-1", null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("amount")));
    }

    @Test
    void rejectsAmountExceedingFifteenIntegerDigits() {
        CreateTransactionRequest request = request(new BigDecimal("1000000000000000.0000"), "INR",
                TransactionType.DEBIT, "TX-OVERFLOW", "ACC-1", null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("amount")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"inr", "IN", "INRU", "12A", ""})
    void rejectsCurrencyThatIsNotThreeUppercaseLetters(String currency) {
        CreateTransactionRequest request = request(new BigDecimal("10.0000"), currency,
                TransactionType.CREDIT, "TX-CURRENCY", "ACC-1", null);

        assertTrue(validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("currency")));
    }

    @Test
    void rejectsBlankTransactionAndAccountReferences() {
        CreateTransactionRequest request = request(new BigDecimal("10.0000"), "INR",
                TransactionType.DEBIT, " ", "", null);

        var fields = validator.validate(request).stream()
                .map(v -> v.getPropertyPath().toString()).toList();

        assertTrue(fields.contains("transactionReference"));
        assertTrue(fields.contains("accountReference"));
    }

    @Test
    void rejectsDescriptionLongerThanDatabaseColumnLimit() {
        CreateTransactionRequest request = request(new BigDecimal("10.0000"), "INR",
                TransactionType.DEBIT, "TX-DESC", "ACC-1", "x".repeat(501));

        assertTrue(validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("description")));
    }

    @Test
    void mapsCreditAndDebitTypesWithoutChangingAmountSign() {
        for (TransactionType type : TransactionType.values()) {
            CreateTransactionRequest request = request(new BigDecimal("25.5000"), "INR",
                    type, "TX-" + type, "ACC-1", "banking QA");
            when(repository.existsByTransactionReference(request.transactionReference())).thenReturn(false);
            when(repository.saveAndFlush(any(BankTransaction.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            TransactionResponse response = service.create(request);

            assertEquals(type, response.transactionType());
            assertEquals(new BigDecimal("25.5000"), response.amount());
            assertEquals(TransactionStatus.RECEIVED, response.status());
        }
    }

    @Test
    void convertsDatabaseUniquenessRaceIntoDuplicateTransactionError() {
        CreateTransactionRequest request = request(new BigDecimal("25.0000"), "INR",
                TransactionType.DEBIT, "TX-RACE", "ACC-1", null);
        when(repository.existsByTransactionReference("TX-RACE")).thenReturn(false);
        when(repository.saveAndFlush(any(BankTransaction.class)))
                .thenThrow(new DataIntegrityViolationException("unique constraint"));

        assertThrows(DuplicateTransactionException.class, () -> service.create(request));
        verify(repository).saveAndFlush(any(BankTransaction.class));
    }

    @Test
    void returnsEmptyPageWhenNoTransactionsMatchSearch() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(any(org.springframework.data.jpa.domain.Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<TransactionResponse> result = service.search("ACC-MISSING",
                TransactionStatus.ACCEPTED, pageable);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    void rejectsDeleteForUnknownTransaction() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(com.regreport.txn.exception.ResourceNotFoundException.class,
                () -> service.delete(404L));
        verify(repository, never()).delete(any(BankTransaction.class));
    }

    @Test
    void updatesTransactionAmountTypeAndStatus() {
        BankTransaction existing = new BankTransaction("TX-UPDATE", "ACC-1",
                new BigDecimal("10.0000"), "INR", TransactionType.DEBIT, TIMESTAMP, "before");
        UpdateTransactionRequest update = new UpdateTransactionRequest("ACC-1",
                new BigDecimal("75.2500"), "INR", TransactionType.CREDIT, TIMESTAMP,
                "corrected transaction", TransactionStatus.ACCEPTED);
        when(repository.findById(11L)).thenReturn(Optional.of(existing));
        when(repository.save(any(BankTransaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = service.update(11L, update);

        assertEquals(new BigDecimal("75.2500"), response.amount());
        assertEquals(TransactionType.CREDIT, response.transactionType());
        assertEquals(TransactionStatus.ACCEPTED, response.status());
        assertEquals("corrected transaction", response.description());
        verify(repository).save(existing);
    }

}
