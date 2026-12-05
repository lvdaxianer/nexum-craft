package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.web.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 项目操作审计服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Service
public class ProjectAuditService {
    private final AuditLogRepository auditLogRepository;

    public ProjectAuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, String action, Long projectId, String details) {
        auditLogRepository.save(new AuditLog(
                actor.platformId(), actor.id(), action, "PROJECT",
                String.valueOf(projectId), "SUCCESS",
                TraceContext.current().orElse(""), details));
    }
}
