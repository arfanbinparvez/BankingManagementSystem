package com.app.bankingapi.service;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.app.bankingapi.dto.TransactionResponse;
import com.app.bankingapi.repository.TransactionRepository;
import com.app.bankingapi.entity.Transaction;

@Service
public class AdminTransactionService {
    private final TransactionRepository transactionRepository;

    public AdminTransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> search(UUID referenceId, String accountNumber, Long customerId,
            OffsetDateTime fromTime, OffsetDateTime toTime, Pageable pageable) {
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new IllegalArgumentException("from must be earlier than or equal to to");
        }
        String accountFilter = accountNumber == null || accountNumber.isBlank() ? null : accountNumber.trim();
        return transactionRepository.searchForAdmin(referenceId, accountFilter, customerId,
                fromTime, toTime, pageable).map(this::toResponse);
    }

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(transaction.getId(), transaction.getReferenceId(),
                transaction.getType().name(), transaction.getAmount(), transaction.getSourceAccountNumber(),
                transaction.getDestinationAccountNumber(), transaction.getStatus().name(),
                transaction.getTransactionTime());
    }
}
