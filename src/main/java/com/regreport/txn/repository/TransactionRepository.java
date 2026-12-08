package com.regreport.txn.repository;

import com.regreport.txn.domain.BankTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<BankTransaction, Long>,
        JpaSpecificationExecutor<BankTransaction> {
    Optional<BankTransaction> findByTransactionReference(String transactionReference);
    boolean existsByTransactionReference(String transactionReference);
}
