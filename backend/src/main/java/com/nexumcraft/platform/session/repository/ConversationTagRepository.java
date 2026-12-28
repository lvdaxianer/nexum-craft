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

    /** 按当前平台批量读取标签实体，供平台管理员的会话卡片组装使用。 */
    List<ConversationTag> findByPlatformIdAndIdIn(String platformId, Collection<UUID> ids);

    List<ConversationTag> findByPlatformIdAndOwnerIdOrderByNameAsc(
            String platformId, UUID ownerId);

    Optional<ConversationTag> findByPlatformIdAndOwnerIdAndId(
            String platformId, UUID ownerId, UUID id);

    Optional<ConversationTag> findByPlatformIdAndOwnerIdAndNormalizedName(
            String platformId, UUID ownerId, String normalizedName);

    /** 按当前平台和所有者批量读取标签实体，供普通用户的会话卡片组装使用。 */
    List<ConversationTag> findByPlatformIdAndOwnerIdAndIdIn(
            String platformId, UUID ownerId, Collection<UUID> ids);
}
