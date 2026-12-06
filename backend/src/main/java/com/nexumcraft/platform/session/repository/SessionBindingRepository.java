package com.nexumcraft.platform.session.repository;

import java.util.UUID;

import com.nexumcraft.platform.session.domain.SessionBinding;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Nexum 会话业务绑定持久化接口。 */
public interface SessionBindingRepository extends JpaRepository<SessionBinding, UUID> {
    Optional<SessionBinding> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);
}
