package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.ConversationTag;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 快速会话及其临时工作区、标签实体的真实持久化测试。
 */
@DataJpaTest
@ActiveProfiles("test")
class ConversationSessionPersistenceTest {
    @Autowired
    private EntityManager entityManager;

    @Test
    void persistsIndependentSessionWorkspaceSessionAndTag() {
        String platformId = "conversation-persistence-test";
        UUID ownerId = UUID.randomUUID();
        ConversationSessionWorkspace workspace = new ConversationSessionWorkspace(
                platformId, ownerId, "快速会话工作区", ProjectType.FOLDER, "main",
                "/tmp/conversation-session-workspace", List.of("临时"));
        entityManager.persist(workspace);
        entityManager.flush();

        ConversationSession session = new ConversationSession(
                platformId, ownerId, workspace.getId(), "runtime-conversation-session");
        session.recordPersonalSkillFingerprint("fingerprint-v1");
        ConversationTag tag = new ConversationTag(platformId, ownerId, "代码开发", "#13a866");
        entityManager.persist(session);
        entityManager.persist(tag);
        entityManager.flush();
        entityManager.clear();

        ConversationSession reloaded = entityManager.find(ConversationSession.class, session.getId());
        ConversationSessionWorkspace reloadedWorkspace = entityManager.find(
                ConversationSessionWorkspace.class, workspace.getId());
        ConversationTag reloadedTag = entityManager.find(ConversationTag.class, tag.getId());

        assertThat(reloaded).isNotNull();
        assertThat(reloaded.getStatus()).isEqualTo(ConversationSessionStatus.ACTIVE);
        assertThat(reloaded.getWorkspaceId()).isEqualTo(workspace.getId());
        assertThat(reloaded.getPersonalSkillFingerprint()).isEqualTo("fingerprint-v1");
        assertThat(reloadedWorkspace.getOwnerId()).isEqualTo(ownerId);
        assertThat(reloadedWorkspace.getTags()).containsExactly("临时");
        assertThat(reloadedTag.getNormalizedName()).isEqualTo("代码开发");
    }
}
