package com.regreport.txn.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "BANK_TRANSACTION",
       indexes = {
           @Index(name = "IDX_TXN_ACCOUNT_TS", columnList = "ACCOUNT_REFERENCE, TRANSACTION_TIMESTAMP"),
           @Index(name = "IDX_TXN_STATUS", columnList = "STATUS")
       })
public class BankTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bank_txn_seq")
    @SequenceGenerator(name = "bank_txn_seq", sequenceName = "BANK_TXN_SEQ", allocationSize = 1)
    private Long id;

    @Column(name = "TRANSACTION_REFERENCE", nullable = false, unique = true, length = 64)
    private String transactionReference;

    @Column(name = "ACCOUNT_REFERENCE", nullable = false, length = 64)
    private String accountReference;

    @Column(name = "AMOUNT", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "TRANSACTION_TYPE", nullable = false, length = 10)
    private TransactionType transactionType;

    @Column(name = "TRANSACTION_TIMESTAMP", nullable = false)
    private Instant transactionTimestamp;

    @Column(name = "DESCRIPTION", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private TransactionStatus status;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (status == null) status = TransactionStatus.RECEIVED;
    }

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    protected BankTransaction() {}

    public BankTransaction(String transactionReference, String accountReference,
                           BigDecimal amount, String currency, TransactionType transactionType,
                           Instant transactionTimestamp, String description) {
        this.transactionReference = transactionReference;
        this.accountReference = accountReference;
        this.amount = amount;
        this.currency = currency;
        this.transactionType = transactionType;
        this.transactionTimestamp = transactionTimestamp;
        this.description = description;
        this.status = TransactionStatus.RECEIVED;
    }

    public void updateDetails(String accountReference, BigDecimal amount, String currency,
                              TransactionType transactionType, Instant transactionTimestamp,
                              String description, TransactionStatus status) {
        this.accountReference = accountReference;
        this.amount = amount;
        this.currency = currency;
        this.transactionType = transactionType;
        this.transactionTimestamp = transactionTimestamp;
        this.description = description;
        this.status = status;
    }

    public Long getId() { return id; }
    public String getTransactionReference() { return transactionReference; }
    public String getAccountReference() { return accountReference; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public TransactionType getTransactionType() { return transactionType; }
    public Instant getTransactionTimestamp() { return transactionTimestamp; }
    public String getDescription() { return description; }
    public TransactionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
