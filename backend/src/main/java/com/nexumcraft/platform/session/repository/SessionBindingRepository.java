package com.nexumcraft.platform.session.repository;

import java.util.Optional;
import java.util.UUID;

import com.nexumcraft.platform.session.domain.SessionBinding;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Nexum 会话业务绑定持久化接口。 */
public interface SessionBindingRepository extends JpaRepository<SessionBinding, UUID> {
    Optional<SessionBinding> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    /**
     * 锁定工作区绑定，防止个人 Skill 对账并发覆盖快照。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @return 当前平台工作区绑定
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select binding from SessionBinding binding
            where binding.platformId = :platformId
              and binding.workspaceId = :workspaceId
            """)
    Optional<SessionBinding> findByPlatformIdAndWorkspaceIdForUpdate(
            String platformId, UUID workspaceId);

    @Modifying
    @Query(value = """
            UPDATE nexum_session_bindings
               SET last_event_sequence = :sequence,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND workspace_id = :workspaceId
               AND status = 'ACTIVE'
               AND last_event_sequence < :sequence
            """, nativeQuery = true)
    int advanceEventSequence(String platformId, UUID workspaceId, long sequence);
}
