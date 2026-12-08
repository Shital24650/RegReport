package com.regreport.txn.controller;

import com.regreport.txn.domain.TransactionStatus;
import com.regreport.txn.dto.*;
import com.regreport.txn.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
    private final TransactionService service;
    public TransactionController(TransactionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(@Valid @RequestBody CreateTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public Page<TransactionResponse> search(
            @RequestParam(required = false) String accountReference,
            @RequestParam(required = false) TransactionStatus status,
            @PageableDefault(size = 20, sort = "transactionTimestamp", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.search(accountReference, status, pageable);
    }

    @GetMapping("/{id}")
    public TransactionResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    public TransactionResponse update(@PathVariable Long id,
                                      @Valid @RequestBody UpdateTransactionRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
