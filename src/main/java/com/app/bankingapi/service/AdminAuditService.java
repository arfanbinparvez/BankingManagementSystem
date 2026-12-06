package com.app.bankingapi.service;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.app.bankingapi.dto.AdminActionAuditResponse;
import com.app.bankingapi.entity.AdminActionAudit;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AdminActionAuditRepository;
import com.app.bankingapi.repository.UserRepository;

@Service
public class AdminAuditService {
    private final AdminActionAuditRepository auditRepository;
    private final UserRepository userRepository;

    public AdminAuditService(AdminActionAuditRepository auditRepository, UserRepository userRepository) {
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void record(Long actorId, String targetType, String targetId,
            String action, String reason, String details) {
        AdminActionAudit audit = new AdminActionAudit();
        audit.setActor(userRepository.findById(actorId)
                .orElseThrow(() -> new EntityNotFoundException("Admin user not found")));
        audit.setTargetType(targetType);
        audit.setTargetId(targetId);
        audit.setAction(action);
        audit.setReason(reason == null || reason.isBlank() ? "No reason supplied" : reason.trim());
        audit.setDetails(details);
        auditRepository.save(audit);
    }

    @Transactional(readOnly = true)
    public Page<AdminActionAuditResponse> list(String targetType, String targetId, Pageable pageable) {
        Page<AdminActionAudit> records;
        if (targetType != null && targetId != null) {
            records = auditRepository.findByTargetTypeAndTargetId(targetType, targetId, pageable);
        } else {
            records = auditRepository.findAll(pageable);
        }
        return records.map(a -> new AdminActionAuditResponse(a.getId(), a.getActor().getId(),
                a.getTargetType(), a.getTargetId(), a.getAction(), a.getReason(), a.getDetails(), a.getOccurredAt()));
    }
}
