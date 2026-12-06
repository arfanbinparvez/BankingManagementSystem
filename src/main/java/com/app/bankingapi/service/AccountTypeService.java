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

    public AccountTypeService(AccountTypeRepository accountTypeRepository) {
        this.accountTypeRepository = accountTypeRepository;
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
        String name = normalizeName(request.typeName());
        if (accountTypeRepository.existsByTypeNameIgnoreCase(name)) {
            throw new AccountTypeAlreadyExistsException(name);
        }

        AccountType type = new AccountType();
        type.setTypeName(name);
        type.setDescription(normalizeDescription(request.description()));
        type.setActive(true);
        return toResponse(accountTypeRepository.save(type));
    }

    @Transactional
    public AccountTypeResponse update(Long id, AccountTypeUpdateRequest request) {
        AccountType type = accountTypeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Account type not found: " + id));
        String name = normalizeName(request.typeName());
        if (accountTypeRepository.existsByTypeNameIgnoreCaseAndIdNot(name, id)) {
            throw new AccountTypeAlreadyExistsException(name);
        }

        type.setTypeName(name);
        type.setDescription(normalizeDescription(request.description()));
        type.setActive(request.active());
        return toResponse(accountTypeRepository.save(type));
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
