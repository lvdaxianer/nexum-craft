package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationTag;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationTagRepository;
import com.nexumcraft.platform.session.web.ConversationTagRequest;
import com.nexumcraft.platform.session.web.ConversationTagResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提供用户标签及会话标签关联的生命周期管理。 */
@Service
public class ConversationTagService {
    private final ConversationTagRepository tagRepository;
    private final ConversationSessionTagRepository sessionTagRepository;
    private final ConversationSessionRepository sessionRepository;

    public ConversationTagService(
            ConversationTagRepository tagRepository,
            ConversationSessionTagRepository sessionTagRepository,
            ConversationSessionRepository sessionRepository) {
        this.tagRepository = tagRepository;
        this.sessionTagRepository = sessionTagRepository;
        this.sessionRepository = sessionRepository;
    }

    @Transactional(readOnly = true)
    public List<ConversationTagResponse> list(AuthenticatedUser actor) {
        var tags = actor.isPlatformAdmin()
                ? tagRepository.findByPlatformIdOrderByNameAsc(actor.platformId())
                : tagRepository.findByPlatformIdAndOwnerIdOrderByNameAsc(actor.platformId(), actor.id());
        return tags.stream().map(ConversationTagResponse::from).toList();
    }

    @Transactional
    public ConversationTagResponse create(AuthenticatedUser actor, ConversationTagRequest request) {
        String name = requireName(request.name());
        String normalized = name.toLowerCase(java.util.Locale.ROOT);
        if (tagRepository.findByPlatformIdAndOwnerIdAndNormalizedName(
                actor.platformId(), actor.id(), normalized).isPresent()) {
            throw new ConversationSessionException(ApiErrorCode.CONFLICT,
                    Map.of("field", "name"));
        }
        ConversationTag tag = tagRepository.saveAndFlush(
                new ConversationTag(actor.platformId(), actor.id(), name, requireColor(request.color())));
        return ConversationTagResponse.from(tag);
    }

    @Transactional
    public ConversationTagResponse rename(
            AuthenticatedUser actor, UUID id, ConversationTagRequest request) {
        ConversationTag tag = required(actor, id);
        String name = requireName(request.name());
        String normalized = name.toLowerCase(java.util.Locale.ROOT);
        tagRepository.findByPlatformIdAndOwnerIdAndNormalizedName(
                        actor.platformId(), actor.id(), normalized)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConversationSessionException(ApiErrorCode.CONFLICT,
                            Map.of("field", "name"));
                });
        tag.rename(name, requireColor(request.color()));
        return ConversationTagResponse.from(tagRepository.saveAndFlush(tag));
    }

    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        ConversationTag tag = required(actor, id);
        sessionTagRepository.deleteByTagId(tag.getId());
        tagRepository.delete(tag);
    }

    @Transactional
    public void addToSession(AuthenticatedUser actor, UUID sessionId, UUID tagId) {
        ConversationSession session = sessionRequired(actor, sessionId);
        required(actor, tagId);
        Set<UUID> existingTagIds = sessionTagRepository.findTagIdsBySessionId(session.getId());
        if (existingTagIds == null || !existingTagIds.contains(tagId)) {
            sessionTagRepository.add(session.getId(), tagId);
        }
    }

    @Transactional
    public void removeFromSession(AuthenticatedUser actor, UUID sessionId, UUID tagId) {
        ConversationSession session = sessionRequired(actor, sessionId);
        required(actor, tagId);
        sessionTagRepository.remove(session.getId(), tagId);
    }

    private ConversationTag required(AuthenticatedUser actor, UUID id) {
        var tag = actor.isPlatformAdmin()
                ? tagRepository.findByPlatformIdAndId(actor.platformId(), id)
                : tagRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id);
        return tag
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    private ConversationSession sessionRequired(AuthenticatedUser actor, UUID id) {
        var session = actor.isPlatformAdmin()
                ? sessionRepository.findByPlatformIdAndId(actor.platformId(), id)
                : sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id);
        return session
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    private String requireName(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 64) {
            throw new ConversationSessionException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "name", "reason", "标签名不能为空且长度不能超过 64 个字符"));
        }
        return value.trim();
    }

    private String requireColor(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 32) {
            throw new ConversationSessionException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "color", "reason", "标签颜色不能为空且长度不能超过 32 个字符"));
        }
        return value.trim();
    }
}
