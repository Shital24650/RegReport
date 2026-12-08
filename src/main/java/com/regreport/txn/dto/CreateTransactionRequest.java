package com.regreport.txn.dto;

import com.regreport.txn.domain.TransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public record CreateTransactionRequest(
        @NotBlank @Size(max = 64) String transactionReference,
        @NotBlank @Size(max = 64) String accountReference,
        @NotNull @DecimalMin(value = "0.0001") @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter uppercase code") String currency,
        @NotNull TransactionType transactionType,
        @NotNull Instant transactionTimestamp,
        @Size(max = 500) String description
) {}
