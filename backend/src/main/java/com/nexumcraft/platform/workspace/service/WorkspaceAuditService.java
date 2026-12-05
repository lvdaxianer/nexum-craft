package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.web.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 工作区审计记录服务。 */
@Service
public class WorkspaceAuditService {
    private final AuditLogRepository auditLogRepository;

    public WorkspaceAuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, String action, Long targetId, String summary) {
        auditLogRepository.save(new AuditLog(
                actor.platformId(), actor.id(), action, "WORKSPACE", String.valueOf(targetId),
                "SUCCESS", TraceContext.current().orElse(""), summary));
    }
}
