package com.nexumcraft.platform.audit.repository;

import java.util.UUID;

import com.nexumcraft.platform.audit.domain.AuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 审计日志数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    /**
     * 按时间倒序查询平台范围内的审计记录。
     *
     * @param platformId 平台标识
     * @return 审计记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<AuditLog> findByPlatformIdOrderByCreatedAtDescIdDesc(String platformId);
}
