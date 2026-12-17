package com.nexumcraft.platform.skill.service;

import java.util.UUID;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.web.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Skill 管理操作审计服务。 */
@Service
public class SkillAuditService {
    private final AuditLogRepository repository;

    /**
     * 创建 Skill 审计服务。
     *
     * @param repository 审计仓储
     */
    public SkillAuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /**
     * 记录成功的 Skill 管理操作，只保留资源标识和安全摘要。
     *
     * @param actor 操作者
     * @param action 操作编码
     * @param targetId 资源主键
     * @param details 脱敏摘要
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, String action, UUID targetId, String details) {
        repository.save(new AuditLog(
                actor.platformId(), actor.id(), actor.username(), action,
                "SKILL", String.valueOf(targetId),
                "SUCCESS", TraceContext.current().orElse(""), details));
    }
}
