package com.app.bankingapi.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.dto.AccountTypeCreateRequest;
import com.app.bankingapi.dto.AccountTypeResponse;
import com.app.bankingapi.dto.AccountTypeUpdateRequest;
import com.app.bankingapi.entity.AccountType;
import com.app.bankingapi.exception.AccountTypeAlreadyExistsException;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountTypeRepository;

@Service
public class AccountTypeService {

    private final AccountTypeRepository accountTypeRepository;
    private final AdminAuditService adminAuditService;

    public AccountTypeService(AccountTypeRepository accountTypeRepository, AdminAuditService adminAuditService) {
        this.accountTypeRepository = accountTypeRepository;
        this.adminAuditService = adminAuditService;
    }

    @Transactional(readOnly = true)
    public List<AccountTypeResponse> listActive() {
        return accountTypeRepository.findAllByActiveTrueOrderByTypeNameAsc().stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AccountTypeResponse> listAll() {
        return accountTypeRepository.findAllByOrderByTypeNameAsc().stream()
                .map(this::toResponse).toList();
    }

    @Transactional
    public AccountTypeResponse create(AccountTypeCreateRequest request) {
        return create(request, null, null);
    }

    @Transactional
    public AccountTypeResponse create(AccountTypeCreateRequest request, Long adminId, String reason) {
        String name = normalizeName(request.typeName());
        if (accountTypeRepository.existsByTypeNameIgnoreCase(name)) {
            throw new AccountTypeAlreadyExistsException(name);
        }

        AccountType type = new AccountType();
        type.setTypeName(name);
        type.setDescription(normalizeDescription(request.description()));
        type.setActive(true);
        AccountTypeResponse response = toResponse(accountTypeRepository.save(type));
        if (adminId != null) {
            adminAuditService.record(adminId, "ACCOUNT_TYPE", response.id().toString(), "ACCOUNT_TYPE_CREATED",
                    reason, "Name=" + response.typeName() + "; description=" + response.description());
        }
        return response;
    }

    @Transactional
    public AccountTypeResponse update(Long id, AccountTypeUpdateRequest request) {
        return update(id, request, null, null);
    }

    @Transactional
    public AccountTypeResponse update(Long id, AccountTypeUpdateRequest request, Long adminId, String reason) {
        AccountType type = accountTypeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Account type not found: " + id));
        String name = normalizeName(request.typeName());
        if (accountTypeRepository.existsByTypeNameIgnoreCaseAndIdNot(name, id)) {
            throw new AccountTypeAlreadyExistsException(name);
        }

        String previousName = type.getTypeName();
        String previousDescription = type.getDescription();
        boolean previousActive = type.isActive();
        type.setTypeName(name);
        type.setDescription(normalizeDescription(request.description()));
        type.setActive(request.active());
        AccountTypeResponse response = toResponse(accountTypeRepository.save(type));
        if (adminId != null) {
            adminAuditService.record(adminId, "ACCOUNT_TYPE", id.toString(), "ACCOUNT_TYPE_UPDATED",
                    reason, "Name=" + previousName + " -> " + name
                            + "; description=" + previousDescription + " -> " + response.description()
                            + "; active=" + previousActive + " -> " + request.active());
        }
        return response;
    }

    private String normalizeName(String name) {
        return name.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private AccountTypeResponse toResponse(AccountType type) {
        return new AccountTypeResponse(type.getId(), type.getTypeName(), type.getDescription(), type.isActive());
    }
}
