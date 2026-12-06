package com.app.bankingapi.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.bankingapi.entity.AccountType;

public interface AccountTypeRepository extends JpaRepository<AccountType, Long> {

    Optional<AccountType> findByTypeNameIgnoreCase(String typeName);

    boolean existsByTypeNameIgnoreCase(String typeName);

    boolean existsByTypeNameIgnoreCaseAndIdNot(String typeName, Long id);

    List<AccountType> findAllByOrderByTypeNameAsc();

    List<AccountType> findAllByActiveTrueOrderByTypeNameAsc();
}
