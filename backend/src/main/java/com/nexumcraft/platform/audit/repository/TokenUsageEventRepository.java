package com.nexumcraft.platform.audit.repository;

import com.nexumcraft.platform.audit.domain.TokenUsageEvent;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Token 用量明细持久化接口。 */
public interface TokenUsageEventRepository extends JpaRepository<TokenUsageEvent, UUID> {
    /**
     * 按平台和 Runtime 事件幂等键查询明细。
     *
     * @param platformId 平台标识
     * @param eventId Hook 事件标识
     * @param runId Runtime 运行标识
     * @return 已存在的明细
     */
    Optional<TokenUsageEvent> findByPlatformIdAndEventIdAndRunId(
            String platformId, String eventId, String runId);
}
