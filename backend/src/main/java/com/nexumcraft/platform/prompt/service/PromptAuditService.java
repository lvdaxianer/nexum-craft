package com.nexumcraft.platform.prompt.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.web.TraceContext;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Prompt 管理操作审计服务。 */
@Service
public class PromptAuditService {
    private final AuditLogRepository repository;

    /** 创建 Prompt 审计服务。 */
    public PromptAuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /** 记录成功的 Prompt 管理操作。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, String action, UUID targetId, String details) {
        repository.save(new AuditLog(
                actor.platformId(), actor.id(), actor.username(), action,
                "PROMPT", String.valueOf(targetId),
                "SUCCESS", TraceContext.current().orElse(""), details));
    }
}
