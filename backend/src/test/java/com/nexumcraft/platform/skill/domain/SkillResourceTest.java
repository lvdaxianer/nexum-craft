package com.nexumcraft.platform.skill.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import java.util.UUID;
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
        assertThat(resource.isGlobalReferenced()).isFalse();
        assertThat(resource.getVersion()).isOne();
    }

    /** 个人上传资源应直接可用且绑定当前用户。 */
    @Test
    void shouldCreatePersonalResourceAsApprovedAndEnabled() {
        UUID ownerId = UUID.fromString("019b4f2c-0000-7000-8000-000000000001");

        SkillResource resource = SkillResource.createPersonal("platform-a", ownerId, draft("Personal"));

        assertThat(resource.isPersonal()).isTrue();
        assertThat(resource.getOwnerId()).isEqualTo(ownerId);
        assertThat(resource.getReviewStatus()).isEqualTo(SkillReviewStatus.APPROVED);
        assertThat(resource.isEnabled()).isTrue();
        assertThat(resource.isPublic()).isFalse();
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

    /** 只有审核通过且启用的当前 Skill 才能引用 Runtime Global。 */
    @Test
    void shouldGateGlobalReferenceBehindApprovalAndEnabledState() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));

        assertThatThrownBy(resource::referenceGlobal)
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.GLOBAL_REFERENCE_NOT_ALLOWED));

        resource.approve("reviewer");
        assertThatThrownBy(resource::referenceGlobal)
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.GLOBAL_REFERENCE_NOT_ALLOWED));

        resource.enable();
        resource.referenceGlobal();
        assertThat(resource.isGlobalReferenced()).isTrue();

        resource.clearGlobalReference();
        resource.clearGlobalReference();
        assertThat(resource.isGlobalReferenced()).isFalse();
    }

    /**
     * 当前资源只能切换到审核通过的不可变版本，并保留启用状态。
     */
    @Test
    void shouldSwitchToApprovedVersionWithoutChangingRuntimeState() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        resource.approve("reviewer");
        resource.enable();
        SkillResourceVersion version = SkillResourceVersion.create(
                resource, 2L, draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2"));
        version.approve("reviewer");

        resource.switchToVersion(version);

        assertThat(resource.getVersion()).isEqualTo(2L);
        assertThat(resource.getObjectKey()).isEqualTo("skills/skill/v2/package.zip");
        assertThat(resource.getReviewStatus()).isEqualTo(SkillReviewStatus.APPROVED);
        assertThat(resource.isEnabled()).isTrue();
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
        resource.delete();

        assertThat(resource.isDeleted()).isTrue();
    }

    private SkillResourceDraft draft(String name) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", "skills/package.zip",
                "application/zip", 32L, "sha256");
    }

    private SkillResourceDraft draftWithPackage(String name, String objectKey, String sha256) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", objectKey,
                "application/zip", 32L, sha256);
    }
}
