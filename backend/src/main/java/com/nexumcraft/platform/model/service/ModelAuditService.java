package com.nexumcraft.platform.model.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模型管理审计写入服务，失败审计使用独立事务保留记录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Service
public class ModelAuditService {
    private static final String TARGET_TYPE = "MODEL";
    private final PlatformProperties platformProperties;
    private final AuditLogRepository auditLogRepository;

    /**
     * 创建模型审计服务。
     *
     * @param platformProperties 平台配置
     * @param auditLogRepository 审计仓储
     */
    public ModelAuditService(
            PlatformProperties platformProperties, AuditLogRepository auditLogRepository) {
        this.platformProperties = platformProperties;
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * 保存模型操作审计事件。
     *
     * @param actor 操作者
     * @param entry 审计事件
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuthenticatedUser actor, ModelAuditEntry entry) {
        auditLogRepository.save(new AuditLog(
                platformProperties.getPlatformId(), actor.id(), entry.action(), TARGET_TYPE,
                String.valueOf(entry.targetId()), entry.result(),
                TraceContext.current().orElse(""), entry.details()));
    }
}
