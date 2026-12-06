package com.app.bankingapi.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.app.bankingapi.entity.AdminActionAudit;

public interface AdminActionAuditRepository extends JpaRepository<AdminActionAudit, Long> {
    Page<AdminActionAudit> findByTargetTypeAndTargetId(String targetType, String targetId, Pageable pageable);
}
