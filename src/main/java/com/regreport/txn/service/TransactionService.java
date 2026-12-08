package com.regreport.txn.service;

import com.regreport.txn.domain.*;
import com.regreport.txn.dto.*;
import com.regreport.txn.exception.*;
import com.regreport.txn.repository.TransactionRepository;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TransactionService {
    private final TransactionRepository repository;

    public TransactionService(TransactionRepository repository) { this.repository = repository; }

    public TransactionResponse create(CreateTransactionRequest request) {
        if (repository.existsByTransactionReference(request.transactionReference())) {
            throw new DuplicateTransactionException("Transaction reference already exists: " + request.transactionReference());
        }
        BankTransaction transaction = new BankTransaction(request.transactionReference(), request.accountReference(),
                request.amount(), request.currency(), request.transactionType(), request.transactionTimestamp(), request.description());
        try {
            return toResponse(repository.saveAndFlush(transaction));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new DuplicateTransactionException("Transaction reference already exists: " + request.transactionReference());
        }
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(Long id) {
        return repository.findById(id).map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> search(String accountReference, TransactionStatus status, Pageable pageable) {
        Specification<BankTransaction> specification = Specification.where(null);
        if (accountReference != null && !accountReference.isBlank()) {
            specification = specification.and((root, query, cb) -> cb.equal(root.get("accountReference"), accountReference));
        }
        if (status != null) {
            specification = specification.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return repository.findAll(specification, pageable).map(this::toResponse);
    }

    public TransactionResponse update(Long id, UpdateTransactionRequest request) {
        BankTransaction transaction = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        transaction.updateDetails(request.accountReference(), request.amount(), request.currency(),
                request.transactionType(), request.transactionTimestamp(), request.description(), request.status());
        return toResponse(repository.save(transaction));
    }

    public void delete(Long id) {
        BankTransaction transaction = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        repository.delete(transaction);
    }

    private TransactionResponse toResponse(BankTransaction t) {
        return new TransactionResponse(t.getId(), t.getTransactionReference(), t.getAccountReference(), t.getAmount(),
                t.getCurrency(), t.getTransactionType(), t.getTransactionTimestamp(), t.getDescription(), t.getStatus(),
                t.getCreatedAt(), t.getUpdatedAt());
    }
}
