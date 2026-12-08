package com.regreport.txn.dto;

import com.regreport.txn.domain.*;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        String transactionReference,
        String accountReference,
        BigDecimal amount,
        String currency,
        TransactionType transactionType,
        Instant transactionTimestamp,
        String description,
        TransactionStatus status,
        Instant createdAt,
        Instant updatedAt
) {}
