package com.nexumcraft.platform.session.repository;

import java.util.Optional;
import java.util.UUID;

import com.nexumcraft.platform.session.domain.SessionBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Nexum 会话业务绑定持久化接口。 */
public interface SessionBindingRepository extends JpaRepository<SessionBinding, UUID> {
    Optional<SessionBinding> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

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
