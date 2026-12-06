package com.app.bankingapi.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.dto.AccountStatusAuditResponse;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.AccountStatusAudit;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.AccountStatusAuditRepository;
import com.app.bankingapi.repository.UserRepository;

@Service
public class AccountLifecycleService {

    private final AccountRepository accountRepository;
    private final AccountStatusAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final AdminAuditService adminAuditService;

    public AccountLifecycleService(AccountRepository accountRepository,
            AccountStatusAuditRepository auditRepository, UserRepository userRepository,
            AdminAuditService adminAuditService) {
        this.accountRepository = accountRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.adminAuditService = adminAuditService;
    }

    @Transactional
    public AccountResponse closeOwnedAccount(Long userId, String accountNumber) {
        Account account = findLockedAccount(accountNumber);
        if (!account.getUser().getId().equals(userId)) {
            throw new EntityNotFoundException("Account not found: " + accountNumber);
        }
        if (account.getStatus() == AccountStatus.CLOSED) {
            return toResponse(account);
        }
        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException("Account must have a zero balance before it can be closed");
        }
        changeStatus(account, AccountStatus.CLOSED, "OWNER_CLOSED", userId, "Owner closed zero-balance account");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse freezeAccount(String accountNumber, Long adminUserId) {
        return freezeAccount(accountNumber, adminUserId, null);
    }

    @Transactional
    public AccountResponse freezeAccount(String accountNumber, Long adminUserId, String reason) {
        Account account = findLockedAccount(accountNumber);
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new IllegalArgumentException("A closed account cannot be frozen");
        }
        if (account.getStatus() != AccountStatus.FROZEN) {
            changeStatus(account, AccountStatus.FROZEN, "ADMIN_FROZE", adminUserId, reason);
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse unfreezeAccount(String accountNumber, Long adminUserId) {
        return unfreezeAccount(accountNumber, adminUserId, null);
    }

    @Transactional
    public AccountResponse unfreezeAccount(String accountNumber, Long adminUserId, String reason) {
        Account account = findLockedAccount(accountNumber);
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new IllegalArgumentException("A closed account cannot be reactivated");
        }
        if (account.getStatus() == AccountStatus.FROZEN) {
            changeStatus(account, AccountStatus.ACTIVE, "ADMIN_UNFROZE", adminUserId, reason);
        }
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccountForAdmin(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountNumber));
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public List<AccountStatusAuditResponse> getStatusHistory(String accountNumber) {
        if (!accountRepository.existsByAccountNumber(accountNumber)) {
            throw new EntityNotFoundException("Account not found: " + accountNumber);
        }
        return auditRepository.findByAccountNumberOrderByOccurredAtDesc(accountNumber).stream()
                .map(audit -> new AccountStatusAuditResponse(audit.getAccountNumber(), audit.getAction(),
                        audit.getPreviousStatus(), audit.getNewStatus(), audit.getActor().getId(),
                        audit.getOccurredAt()))
                .toList();
    }

    private Account findLockedAccount(String accountNumber) {
        return accountRepository.findByAccountNumberLocked(accountNumber)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountNumber));
    }

    private void changeStatus(Account account, AccountStatus newStatus, String action, Long actorId, String reason) {
        AccountStatus previous = account.getStatus();
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        account.setStatus(newStatus);
        accountRepository.save(account);

        AccountStatusAudit audit = new AccountStatusAudit();
        audit.setActor(actor);
        audit.setAccountNumber(account.getAccountNumber());
        audit.setAction(action);
        audit.setPreviousStatus(previous.name());
        audit.setNewStatus(newStatus.name());
        auditRepository.save(audit);
        if (action.startsWith("ADMIN_")) {
            adminAuditService.record(actorId, "ACCOUNT", account.getAccountNumber(), action,
                    reason, previous.name() + " -> " + newStatus.name());
        }
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType().getTypeName(), account.getBalance(), account.getStatus().name(),
                account.getUser().getEmail());
    }
}
