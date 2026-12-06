package com.app.bankingapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.app.bankingapi.entity.MfaAdminAudit;
import java.util.List;

public interface MfaAdminAuditRepository extends JpaRepository<MfaAdminAudit, Long> {
    List<MfaAdminAudit> findByTarget_IdOrderByOccurredAtDesc(Long targetUserId);
}
