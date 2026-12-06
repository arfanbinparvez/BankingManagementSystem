package com.app.bankingapi.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.dto.DepositRequest;
import com.app.bankingapi.dto.TransactionResponse;
import com.app.bankingapi.dto.TransferRequest;
import com.app.bankingapi.dto.WithdrawRequest;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.Transaction;
import com.app.bankingapi.entity.TransactionStatus;
import com.app.bankingapi.entity.TransactionType;
import com.app.bankingapi.exception.AccountNotActiveException;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.exception.InsufficientFundsException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.TransactionRepository;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public TransactionService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public TransactionResponse deposit(String accountNumber, Long userId, DepositRequest request) {
        Account account = findLockedActiveOwned(userId, accountNumber);
        account.setBalance(account.getBalance().add(request.amount()));
        accountRepository.save(account);
        return recordTransaction(TransactionType.DEPOSIT, request.amount(), null, account.getAccountNumber());
    }

    @Transactional
    public TransactionResponse withdraw(String accountNumber, Long userId, WithdrawRequest request) {
        Account account = findLockedActiveOwned(userId, accountNumber);
        if (account.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException("Insufficient balance in account " + accountNumber);
        }
        account.setBalance(account.getBalance().subtract(request.amount()));
        accountRepository.save(account);
        return recordTransaction(TransactionType.WITHDRAWAL, request.amount(), account.getAccountNumber(), null);
    }

    @Transactional
    public TransactionResponse transfer(Long userId, TransferRequest request) {
        if (request.sourceAccountNumber().equals(request.destinationAccountNumber())) {
            throw new IllegalArgumentException("Source and destination accounts must differ");
        }
        String firstNumber = request.sourceAccountNumber().compareTo(request.destinationAccountNumber()) < 0
                ? request.sourceAccountNumber() : request.destinationAccountNumber();
        String secondNumber = request.sourceAccountNumber().compareTo(request.destinationAccountNumber()) < 0
                ? request.destinationAccountNumber() : request.sourceAccountNumber();
        Account first = accountRepository.findByAccountNumberLocked(firstNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + firstNumber));
        Account second = accountRepository.findByAccountNumberLocked(secondNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + secondNumber));

        Account lockedSource = first.getAccountNumber().equals(request.sourceAccountNumber()) ? first : second;
        Account lockedDestination = first.getAccountNumber().equals(request.destinationAccountNumber()) ? first : second;

        if (!lockedSource.getUser().getId().equals(userId)) {
            throw new EntityNotFoundException("Account not found: " + request.sourceAccountNumber());
        }

        if (lockedSource.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Account " + lockedSource.getAccountNumber() + " is not active");
        }
        if (lockedDestination.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Destination account " + lockedDestination.getAccountNumber()
                    + " is not active");
        }
        if (lockedSource.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException("Insufficient balance in account " + lockedSource.getAccountNumber());
        }

        lockedSource.setBalance(lockedSource.getBalance().subtract(request.amount()));
        lockedDestination.setBalance(lockedDestination.getBalance().add(request.amount()));
        accountRepository.save(lockedSource);
        accountRepository.save(lockedDestination);

        return recordTransaction(TransactionType.TRANSFER, request.amount(),
                lockedSource.getAccountNumber(), lockedDestination.getAccountNumber());
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactions(Long userId, Pageable pageable) {
        List<String> accountNumbers = accountRepository.findByUser_Id(userId).stream()
                .map(Account::getAccountNumber).toList();
        if (accountNumbers.isEmpty()) {
            return Page.empty(pageable);
        }
        return transactionRepository.findByAccountNumbers(accountNumbers, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long userId, UUID referenceId) {
        List<String> accountNumbers = accountRepository.findByUser_Id(userId).stream()
                .map(Account::getAccountNumber).toList();
        if (accountNumbers.isEmpty()) {
            throw new EntityNotFoundException("Transaction not found: " + referenceId);
        }
        Transaction transaction = transactionRepository.findOwnedByReferenceId(referenceId, accountNumbers)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found: " + referenceId));
        return toResponse(transaction);
    }

    private TransactionResponse recordTransaction(TransactionType type, BigDecimal amount,
            String sourceAccountNumber, String destinationAccountNumber) {
        Transaction transaction = new Transaction();
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setSourceAccountNumber(sourceAccountNumber);
        transaction.setDestinationAccountNumber(destinationAccountNumber);
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction = transactionRepository.save(transaction);
        return toResponse(transaction);
    }

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(transaction.getId(), transaction.getReferenceId(),
                transaction.getType().name(), transaction.getAmount(),
                transaction.getSourceAccountNumber(), transaction.getDestinationAccountNumber(),
                transaction.getStatus().name(), transaction.getTransactionTime());
    }

    private Account findLockedActiveOwned(Long userId, String accountNumber) {
        Account account = accountRepository.findByAccountNumberLocked(accountNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountNumber));
        if (!account.getUser().getId().equals(userId)) {
            throw new EntityNotFoundException("Account not found: " + accountNumber);
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Account " + accountNumber + " is not active");
        }
        return account;
    }
}
