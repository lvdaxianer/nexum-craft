package com.nexumcraft.platform.delivery.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.web.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 交付操作审计；只记录资源标识和摘要，不记录制品正文、令牌或模型密钥。 */
@Service
public class DeliveryAuditService {
    private final AuditLogRepository auditLogRepository;

    public DeliveryAuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, String action, String targetId, String details) {
        auditLogRepository.save(new AuditLog(
                actor.platformId(), actor.id(), action, "DELIVERY", targetId, "SUCCESS",
                TraceContext.current().orElse(""), details));
    }
}
