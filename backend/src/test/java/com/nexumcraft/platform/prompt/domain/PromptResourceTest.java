package com.nexumcraft.platform.prompt.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.prompt.service.PromptDomainException;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import org.junit.jupiter.api.Test;

/**
 * 验证 Prompt 资源的审核与发布状态机。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
class PromptResourceTest {
    @Test
    void shouldStartPendingAndPublishOnlyAfterApproval() {
        PromptResource prompt = PromptResource.create(
                "platform-a", "架构设计", "架构方案产出", "[\"design\"]");

        assertThat(prompt.getReviewStatus()).isEqualTo(SkillReviewStatus.PENDING);
        assertThat(prompt.getPublicationStatus()).isEqualTo(SkillPublicationStatus.OFFLINE);
        assertThat(prompt.isEnabled()).isFalse();
        assertThatThrownBy(prompt::publish)
                .isInstanceOf(PromptDomainException.class);

        prompt.approve("admin");
        prompt.enable();
        prompt.publish();

        assertThat(prompt.isPublic()).isTrue();
        assertThat(prompt.isEnabled()).isTrue();
    }

    @Test
    void shouldResetReviewStateWhenDraftChanges() {
        PromptResource prompt = PromptResource.create(
                "platform-a", "架构设计", "旧描述", "[]");
        prompt.approve("admin");
        prompt.enable();
        prompt.publish();

        prompt.updateDraft("  交付设计  ", "新描述", "[\"delivery\"]");

        assertThat(prompt.getName()).isEqualTo("交付设计");
        assertThat(prompt.getNormalizedName()).isEqualTo("交付设计");
        assertThat(prompt.getCurrentVersion()).isEqualTo(2);
        assertThat(prompt.getReviewStatus()).isEqualTo(SkillReviewStatus.PENDING);
        assertThat(prompt.getPublicationStatus()).isEqualTo(SkillPublicationStatus.OFFLINE);
        assertThat(prompt.isEnabled()).isFalse();
    }

    @Test
    void shouldAllowRejectWithoutReviewComment() {
        PromptResource prompt = PromptResource.create(
                "platform-a", "架构设计", "架构方案产出", "[]");

        prompt.reject(null);

        assertThat(prompt.getReviewStatus()).isEqualTo(SkillReviewStatus.REJECTED);
        assertThat(prompt.getReviewComment()).isNull();
        assertThat(prompt.getPublicationStatus()).isEqualTo(SkillPublicationStatus.OFFLINE);
        assertThat(prompt.isEnabled()).isFalse();
    }

    @Test
    void shouldMarkDisabledOfflinePromptAsDeleted() {
        PromptResource prompt = PromptResource.create(
                "platform-a", "架构设计", "架构方案产出", "[]");

        prompt.delete();

        assertThat(prompt.isDeleted()).isTrue();
    }

    @Test
    void shouldRejectDeletingEnabledOrPublishedPrompt() {
        PromptResource prompt = PromptResource.create(
                "platform-a", "架构设计", "架构方案产出", "[]");
        prompt.approve("admin");
        prompt.enable();

        assertThatThrownBy(prompt::delete)
                .isInstanceOf(PromptDomainException.class)
                .hasMessageContaining("PROMPT_INVALID_STATE");

        prompt.publish();

        assertThatThrownBy(prompt::delete)
                .isInstanceOf(PromptDomainException.class)
                .hasMessageContaining("PROMPT_INVALID_STATE");
    }
}
