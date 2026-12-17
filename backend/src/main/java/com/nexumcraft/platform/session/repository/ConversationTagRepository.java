package com.nexumcraft.platform.session.repository;

import com.nexumcraft.platform.session.domain.ConversationTag;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 快速会话标签持久化接口。 */
public interface ConversationTagRepository extends JpaRepository<ConversationTag, UUID> {
    List<ConversationTag> findByPlatformIdOrderByNameAsc(String platformId);

    Optional<ConversationTag> findByPlatformIdAndId(String platformId, UUID id);

    List<ConversationTag> findByPlatformIdAndIdIn(String platformId, Collection<UUID> ids);

    List<ConversationTag> findByPlatformIdAndOwnerIdOrderByNameAsc(
            String platformId, UUID ownerId);

    Optional<ConversationTag> findByPlatformIdAndOwnerIdAndId(
            String platformId, UUID ownerId, UUID id);

    Optional<ConversationTag> findByPlatformIdAndOwnerIdAndNormalizedName(
            String platformId, UUID ownerId, String normalizedName);

    List<ConversationTag> findByPlatformIdAndOwnerIdAndIdIn(
            String platformId, UUID ownerId, Collection<UUID> ids);
}
