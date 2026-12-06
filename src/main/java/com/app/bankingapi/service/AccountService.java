package com.app.bankingapi.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.dto.AccountCreateRequest;
import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.AccountType;
import com.app.bankingapi.entity.Transaction;
import com.app.bankingapi.entity.TransactionStatus;
import com.app.bankingapi.entity.TransactionType;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.AccountNotActiveException;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.AccountTypeRepository;
import com.app.bankingapi.repository.TransactionRepository;
import com.app.bankingapi.repository.UserRepository;

@Service
public class AccountService {

    private static final int ACCOUNT_NUMBER_LENGTH = 10;
    private final SecureRandom random = new SecureRandom();

    private final AccountRepository accountRepository;
    private final AccountTypeRepository accountTypeRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public AccountService(AccountRepository accountRepository, AccountTypeRepository accountTypeRepository,
            TransactionRepository transactionRepository, UserRepository userRepository) {
        this.accountRepository = accountRepository;
        this.accountTypeRepository = accountTypeRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getId();
    }

    public User getCurrentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new EntityNotFoundException("No authenticated user");
        }
        Object principal = authentication.getPrincipal();
        String email = principal instanceof UserDetails ? ((UserDetails) principal).getUsername()
                : principal.toString();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + email));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts(Long userId) {
        return accountRepository.findByUser_Id(userId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId, String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountNumber));
        if (!account.getUser().getId().equals(userId)) {
            throw new EntityNotFoundException("Account not found: " + accountNumber);
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse createAccount(Long userId, AccountCreateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
        String requestedTypeName = request.accountTypeName().trim();
        AccountType type = accountTypeRepository.findByTypeNameIgnoreCase(requestedTypeName)
                .orElseThrow(() -> new EntityNotFoundException("Account type not found: " + requestedTypeName));
        if (!type.isActive()) {
            throw new EntityNotFoundException("Account type is not active: " + requestedTypeName);
        }
        Account account = new Account();
        account.setAccountNumber(generateAccountNumber());
        account.setAccountType(type);
        account.setBalance(request.initialDeposit() == null ? BigDecimal.ZERO : request.initialDeposit());
        account.setStatus(AccountStatus.ACTIVE);
        account.setUser(user);
        account = accountRepository.save(account);
        if (request.initialDeposit() != null && request.initialDeposit().compareTo(BigDecimal.ZERO) > 0) {
            Transaction deposit = new Transaction();
            deposit.setType(TransactionType.DEPOSIT);
            deposit.setAmount(request.initialDeposit());
            deposit.setDestinationAccountNumber(account.getAccountNumber());
            deposit.setStatus(TransactionStatus.SUCCESS);
            transactionRepository.save(deposit);
        }
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public Account findOwnedActive(Long userId, String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountNumber));
        if (!account.getUser().getId().equals(userId)) {
            throw new EntityNotFoundException("Account not found: " + accountNumber);
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Account " + accountNumber + " is not active");
        }
        return account;
    }

    private String generateAccountNumber() {
        for (int i = 0; i < 1000; i++) {
            String number = String.format(Locale.ROOT, "%0" + ACCOUNT_NUMBER_LENGTH + "d",
                    random.nextLong((long) Math.pow(10, ACCOUNT_NUMBER_LENGTH)));
            if (!accountRepository.existsByAccountNumber(number)) {
                return number;
            }
        }
        throw new IllegalStateException("Unable to generate a unique account number");
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType().getTypeName(), account.getBalance(), account.getStatus().name(),
                account.getUser().getEmail());
    }
}
