package com.nexumcraft.platform.skill.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * 验证 Skill 资源状态机和名称值对象边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
class SkillResourceTest {
    /**
     * 新建资源必须从待审核、停用、下架开始。
     */
    @Test
    void shouldStartPendingDisabledAndOffline() {
        SkillResource resource = SkillResource.create("platform-a", draft(" Code Review "));

        assertThat(resource.getName()).isEqualTo("Code Review");
        assertThat(resource.getNormalizedName()).isEqualTo("code review");
        assertThat(resource.getReviewStatus()).isEqualTo(SkillReviewStatus.PENDING);
        assertThat(resource.isEnabled()).isFalse();
        assertThat(resource.isPublic()).isFalse();
        assertThat(resource.getVersion()).isOne();
    }

    /**
     * 未审核资源不能直接启用或发布，审核通过后才允许变更状态。
     */
    @Test
    void shouldGateEnableAndPublishBehindApproval() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));

        assertThatThrownBy(resource::enable)
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.REVIEW_REQUIRED));
        assertThatThrownBy(resource::publish)
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.REVIEW_REQUIRED));

        resource.approve("reviewer");
        resource.enable();
        resource.publish();

        assertThat(resource.getReviewStatus()).isEqualTo(SkillReviewStatus.APPROVED);
        assertThat(resource.isEnabled()).isTrue();
        assertThat(resource.isPublic()).isTrue();
    }

    /**
     * 驳回和停用都必须保证资源不再作为公共 Skill 暴露。
     */
    @Test
    void shouldRejectAndDisableAsOffline() {
        SkillResource rejected = SkillResource.create("platform-a", draft("Rejected"));
        rejected.reject("内容不符合规范");

        assertThat(rejected.getReviewStatus()).isEqualTo(SkillReviewStatus.REJECTED);
        assertThat(rejected.isEnabled()).isFalse();
        assertThat(rejected.isPublic()).isFalse();

        SkillResource disabled = SkillResource.create("platform-a", draft("Enabled"));
        disabled.approve("reviewer");
        disabled.enable();
        disabled.publish();
        disabled.disable();

        assertThat(disabled.isEnabled()).isFalse();
        assertThat(disabled.isPublic()).isFalse();
    }

    /**
     * 未启用资源允许覆盖并重新进入待审核，已启用资源拒绝覆盖。
     */
    @Test
    void shouldReplaceDisabledResourceAndRejectEnabledResource() {
        SkillResource replaceable = SkillResource.create("platform-a", draft("Skill"));
        replaceable.replace(draft("Skill v2"));

        assertThat(replaceable.getName()).isEqualTo("Skill v2");
        assertThat(replaceable.getVersion()).isEqualTo(2L);
        assertThat(replaceable.getReviewStatus()).isEqualTo(SkillReviewStatus.PENDING);
        assertThat(replaceable.isEnabled()).isFalse();
        assertThat(replaceable.isPublic()).isFalse();

        SkillResource enabled = SkillResource.create("platform-a", draft("Skill"));
        enabled.approve("reviewer");
        enabled.enable();
        assertThatThrownBy(() -> enabled.replace(draft("Skill v2")))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.ENABLED_NAME_CONFLICT));
    }

    /**
     * 删除前必须停用且下架。
     */
    @Test
    void shouldRequireDisabledAndOfflineBeforeDelete() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        resource.approve("reviewer");
        resource.enable();
        resource.publish();

        assertThatThrownBy(resource::ensureDeletable)
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.DELETE_NOT_ALLOWED));

        resource.disable();
        resource.ensureDeletable();
    }

    private SkillResourceDraft draft(String name) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", "skills/package.zip",
                "application/zip", 32L, "sha256");
    }
}
