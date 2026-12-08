package com.regreport.txn.service;

import com.regreport.txn.domain.*;
import com.regreport.txn.dto.*;
import com.regreport.txn.exception.*;
import com.regreport.txn.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {
    @Mock TransactionRepository repository;
    @InjectMocks TransactionService service;
    private CreateTransactionRequest request;

    @BeforeEach
    void setUp() {
        request = new CreateTransactionRequest("TX-1001", "ACC-2001", new BigDecimal("125.5000"),
                "INR", TransactionType.DEBIT, Instant.parse("2026-12-01T10:15:30Z"), "Test payment");
    }

    @Test
    void createStoresValidTransaction() {
        when(repository.existsByTransactionReference("TX-1001")).thenReturn(false);
        when(repository.saveAndFlush(any(BankTransaction.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TransactionResponse response = service.create(request);
        assertEquals("TX-1001", response.transactionReference());
        assertEquals(new BigDecimal("125.5000"), response.amount());
        assertEquals(TransactionStatus.RECEIVED, response.status());
        verify(repository).saveAndFlush(any(BankTransaction.class));
    }

    @Test
    void createRejectsDuplicateReferenceBeforeInsert() {
        when(repository.existsByTransactionReference("TX-1001")).thenReturn(true);
        assertThrows(DuplicateTransactionException.class, () -> service.create(request));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getByIdRejectsMissingTransaction() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }
}
