package com.nexumcraft.platform.session.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * 快速会话聚合的标题和生命周期行为测试。
 */
class ConversationSessionTest {
    @Test
    void startsWithDefaultTitleAndCanBeArchivedAndRestored() {
        ConversationSession session = new ConversationSession(
                "platform-test", UUID.randomUUID(), UUID.randomUUID(), "runtime-session");

        assertThat(session.getTitle()).isEqualTo("新会话");
        assertThat(session.getTitleSource()).isEqualTo(ConversationSessionTitleSource.DEFAULT);
        assertThat(session.getStatus()).isEqualTo(ConversationSessionStatus.ACTIVE);

        session.archive();
        assertThat(session.getStatus()).isEqualTo(ConversationSessionStatus.ARCHIVED);
        session.restore();
        assertThat(session.getStatus()).isEqualTo(ConversationSessionStatus.ACTIVE);
    }

    @Test
    void manualTitleIsNotOverwrittenByGeneratedTitle() {
        ConversationSession session = new ConversationSession(
                "platform-test", UUID.randomUUID(), UUID.randomUUID(), "runtime-session");

        session.rename("我的快速会话");
        session.applyGeneratedTitle("模型生成标题");

        assertThat(session.getTitle()).isEqualTo("我的快速会话");
        assertThat(session.getTitleSource()).isEqualTo(ConversationSessionTitleSource.MANUAL);
    }

    @Test
    void storesTheLastSuccessfulPersonalSkillFingerprint() {
        ConversationSession session = new ConversationSession(
                "platform-test", UUID.randomUUID(), UUID.randomUUID(), "runtime-session");

        assertThat(session.getPersonalSkillFingerprint()).isNull();
        session.recordPersonalSkillFingerprint("fingerprint-v1");

        assertThat(session.getPersonalSkillFingerprint()).isEqualTo("fingerprint-v1");
    }
}
