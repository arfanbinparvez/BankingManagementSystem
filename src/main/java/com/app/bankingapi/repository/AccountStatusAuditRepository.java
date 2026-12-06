package com.app.bankingapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

import com.app.bankingapi.entity.AccountStatusAudit;

public interface AccountStatusAuditRepository extends JpaRepository<AccountStatusAudit, Long> {
    List<AccountStatusAudit> findByAccountNumberOrderByOccurredAtDesc(String accountNumber);
}
