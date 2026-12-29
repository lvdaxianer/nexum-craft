package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.ConversationTag;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

/** 验证会话分页、状态和标签过滤在真实数据库查询中的组合行为。 */
@DataJpaTest
@ActiveProfiles("test")
class ConversationSessionQueryPersistenceTest {
    @Autowired
    private ConversationSessionRepository sessionRepository;
    @Autowired
    private ConversationSessionWorkspaceRepository workspaceRepository;
    @Autowired
    private ConversationTagRepository tagRepository;
    @Autowired
    private ConversationSessionTagRepository sessionTagRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void filtersActiveSessionsByOwnerAndTagWithStablePagination() {
        String platformId = "conversation-query-test";
        UUID ownerId = UUID.randomUUID();
        ConversationSessionWorkspace firstWorkspace = workspaceRepository.saveAndFlush(workspace(
                platformId, ownerId, "first"));
        ConversationSessionWorkspace secondWorkspace = workspaceRepository.saveAndFlush(workspace(
                platformId, ownerId, "second"));
        ConversationSession first = sessionRepository.saveAndFlush(new ConversationSession(
                platformId, ownerId, firstWorkspace.getId(), "runtime-first", "key-first", "fingerprint-first"));
        ConversationSession second = sessionRepository.saveAndFlush(new ConversationSession(
                platformId, ownerId, secondWorkspace.getId(), "runtime-second", "key-second", "fingerprint-second"));
        second.archive();
        sessionRepository.saveAndFlush(second);
        ConversationTag tag = tagRepository.saveAndFlush(
                new ConversationTag(platformId, ownerId, "重点", "#13a866"));
        sessionTagRepository.add(first.getId(), tag.getId());

        Page<ConversationSession> page = sessionRepository.findPageByUpdatedAt(
                platformId, ownerId, ConversationSessionStatus.ACTIVE.name(), "", tag.getId(),
                PageRequest.of(0, 1));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(ConversationSession::getId)
                .containsExactly(first.getId());
    }

    @Test
    void copiesAllSourceTagsToTargetWithSetBasedInsert() {
        String platformId = "conversation-copy-tags-test";
        UUID ownerId = UUID.randomUUID();
        ConversationSessionWorkspace sourceWorkspace = workspaceRepository.saveAndFlush(
                workspace(platformId, ownerId, "source"));
        ConversationSessionWorkspace targetWorkspace = workspaceRepository.saveAndFlush(
                workspace(platformId, ownerId, "target"));
        ConversationSession source = sessionRepository.saveAndFlush(new ConversationSession(
                platformId, ownerId, sourceWorkspace.getId(), "runtime-source", "key-source",
                "fingerprint-source"));
        ConversationSession target = sessionRepository.saveAndFlush(new ConversationSession(
                platformId, ownerId, targetWorkspace.getId(), "runtime-target", "key-target",
                "fingerprint-target"));
        ConversationTag firstTag = tagRepository.saveAndFlush(
                new ConversationTag(platformId, ownerId, "第一个", "#13a866"));
        ConversationTag secondTag = tagRepository.saveAndFlush(
                new ConversationTag(platformId, ownerId, "第二个", "#7c3aed"));
        sessionTagRepository.add(source.getId(), firstTag.getId());
        sessionTagRepository.add(source.getId(), secondTag.getId());

        int copied = sessionTagRepository.copyBySessionId(source.getId(), target.getId());

        assertThat(copied).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM conversation_session_tags WHERE session_id = ?",
                Integer.class, target.getId())).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM conversation_session_tags "
                        + "WHERE session_id = ? AND tag_id IN (?, ?)",
                Integer.class, target.getId(), firstTag.getId(), secondTag.getId()))
                .isEqualTo(2);
    }

    private ConversationSessionWorkspace workspace(String platformId, UUID ownerId, String name) {
        return new ConversationSessionWorkspace(
                platformId, ownerId, name, ProjectType.BLANK, "main", "_pending/" + name, List.of());
    }
}
