package com.regreport.report.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionRecord(
        Long transactionId,
        String transactionReference,
        String accountReference,
        BigDecimal amount,
        String currency,
        String transactionType,
        Instant transactionTimestamp
) {}
