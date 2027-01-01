package com.nexumcraft.platform.session.repository;

import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 快速会话临时工作区持久化接口。 */
public interface ConversationSessionWorkspaceRepository
        extends JpaRepository<ConversationSessionWorkspace, UUID> {
    Optional<ConversationSessionWorkspace> findByPlatformIdAndId(String platformId, UUID id);

    Optional<ConversationSessionWorkspace> findByPlatformIdAndOwnerIdAndId(
            String platformId, UUID ownerId, UUID id);

    List<ConversationSessionWorkspace> findByPlatformIdAndIdIn(
            String platformId, Collection<UUID> ids);
}
