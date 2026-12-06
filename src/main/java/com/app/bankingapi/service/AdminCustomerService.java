package com.app.bankingapi.service;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.dto.AdminCustomerDetailResponse;
import com.app.bankingapi.dto.AdminCustomerResponse;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.UserRepository;

@Service
public class AdminCustomerService {
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final AdminAuditService auditService;

    public AdminCustomerService(UserRepository userRepository, AccountRepository accountRepository,
            AdminAuditService auditService) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<AdminCustomerResponse> search(String search, Pageable pageable) {
        String term = search == null || search.isBlank() ? null : search.trim();
        return userRepository.searchCustomers(term, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdminCustomerDetailResponse get(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found: " + userId));
        if (!"USER".equals(user.getRole())) {
            throw new EntityNotFoundException("Customer not found: " + userId);
        }
        List<AccountResponse> accounts = accountRepository.findByUser_Id(userId).stream()
                .map(this::toAccountResponse).toList();
        return new AdminCustomerDetailResponse(user.getId(), user.getFullName(), user.getEmail(),
                maskPhone(user.getPhoneNumber()), user.getRole(), user.isSuspended(), user.getCreatedAt(), accounts);
    }

    @Transactional
    public AdminCustomerResponse suspend(Long userId, Long adminId, String reason) {
        return setSuspended(userId, adminId, true, reason);
    }

    @Transactional
    public AdminCustomerResponse reactivate(Long userId, Long adminId, String reason) {
        return setSuspended(userId, adminId, false, reason);
    }

    private AdminCustomerResponse setSuspended(Long userId, Long adminId, boolean suspended, String reason) {
        if (userId.equals(adminId)) {
            throw new IllegalArgumentException("Administrators cannot suspend or reactivate their own access");
        }
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found: " + userId));
        if (!"USER".equals(user.getRole())) {
            throw new IllegalArgumentException("This action is limited to customer accounts");
        }
        if (user.isSuspended() != suspended) {
            user.setSuspended(suspended);
            user.setTokenVersion(user.getTokenVersion() + 1);
            userRepository.save(user);
            auditService.record(adminId, "CUSTOMER", userId.toString(),
                    suspended ? "CUSTOMER_SUSPENDED" : "CUSTOMER_REACTIVATED", reason,
                    suspended ? "Customer login and existing bearer tokens disabled" : "Customer login re-enabled");
        }
        return toResponse(user);
    }

    private AdminCustomerResponse toResponse(User user) {
        return new AdminCustomerResponse(user.getId(), user.getFullName(), user.getEmail(),
                maskPhone(user.getPhoneNumber()), user.getRole(), user.isSuspended(), user.getCreatedAt());
    }

    private AccountResponse toAccountResponse(Account account) {
        return new AccountResponse(account.getId(), account.getAccountNumber(),
                account.getAccountType().getTypeName(), account.getBalance(), account.getStatus().name(),
                account.getUser().getEmail());
    }

    private String maskPhone(String phone) {
        return phone == null || phone.length() < 4 ? null : "***" + phone.substring(phone.length() - 4);
    }
}
