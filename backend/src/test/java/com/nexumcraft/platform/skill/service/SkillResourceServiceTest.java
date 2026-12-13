package com.nexumcraft.platform.skill.service;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import java.util.Optional;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 验证 Skill 资源服务的版本隔离和乐观版本门禁。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@ExtendWith(MockitoExtension.class)
class SkillResourceServiceTest {
    @Mock
    private SkillResourceRepository repository;

    @Mock
    private SkillResourceVersionRepository versionRepository;

    @Mock
    private SkillFileStorage storage;

    @Mock
    private SkillGlobalReferenceService globalReferenceService;

    private SkillResourceService service;

    /**
     * 准备 Skill 资源服务。
     */
    @BeforeEach
    void setUp() {
        service = new SkillResourceService(
                repository, storage, null, versionRepository, globalReferenceService);
    }

    /**
     * 过期版本不能审核当前资源。
     */
    @Test
    void shouldRejectStaleVersionBeforeApproval() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.approve("platform-a", TestIds.id(7L), 99L, "reviewer"))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.VERSION_CONFLICT));
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 待审核版本不能切换为当前版本。
     */
    @Test
    void shouldRejectPendingVersionAsCurrent() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(resource, "id", TestIds.id(7L));
        SkillResourceVersion pending = SkillResourceVersion.create(
                resource, 2L, draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(TestIds.id(7L), 2L))
                .thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.setCurrentVersion("platform-a", TestIds.id(7L), 2L, 0L))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.REVIEW_REQUIRED));
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 审核后显式切换版本，且保留逻辑 Skill 原有启用状态。
     */
    @Test
    void shouldApproveAndSwitchVersionWithoutMutatingVersionMetadata() {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(resource, "id", TestIds.id(7L));
        resource.approve("reviewer");
        resource.enable();
        SkillResourceVersion second = SkillResourceVersion.create(
                resource, 2L, draftWithPackage("Skill", "skills/skill/v2/package.zip", "sha-v2"));
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(TestIds.id(7L), 2L))
                .thenReturn(Optional.of(second));
        when(versionRepository.saveAndFlush(second)).thenReturn(second);
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.approveVersion("platform-a", TestIds.id(7L), 2L, 0L, "reviewer");
        service.setCurrentVersion("platform-a", TestIds.id(7L), 2L, 0L);

        assertThat(second.getVersion()).isEqualTo(2L);
        assertThat(second.getObjectKey()).isEqualTo("skills/skill/v2/package.zip");
        assertThat(second.getReviewStatus()).isEqualTo(SkillReviewStatus.APPROVED);
        assertThat(resource.getVersion()).isEqualTo(2L);
        assertThat(resource.getObjectKey()).isEqualTo("skills/skill/v2/package.zip");
        assertThat(resource.isEnabled()).isTrue();
    }

    /**
     * 已审核列表每个逻辑 Skill 只能返回当前版本一条记录。
     */
    @Test
    void shouldListOneReviewedRecordPerLogicalSkill() {
        SkillResource resource = reviewedResource(TestIds.id(7L), 2L);
        SkillResourceVersion first = version(resource, 1L, SkillReviewStatus.APPROVED);
        SkillResourceVersion current = version(resource, 2L, SkillReviewStatus.APPROVED);
        when(versionRepository.searchCurrent("platform-a", List.of(SkillReviewStatus.APPROVED, SkillReviewStatus.REJECTED), "", PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(current), PageRequest.of(0, 20), 1));

        var result = service.list("platform-a", new com.nexumcraft.platform.skill.web.SkillQuery(
                com.nexumcraft.platform.skill.web.SkillReviewTab.REVIEWED, null, 1, 20));

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).version()).isEqualTo(2L);
        assertThat(result.total()).isEqualTo(1L);
    }

    /**
     * 待审核列表每个逻辑 Skill 只能返回版本号最大的待审核记录。
     */
    @Test
    void shouldListLatestPendingRecordPerLogicalSkill() {
        SkillResource resource = reviewedResource(TestIds.id(7L), 1L);
        SkillResourceVersion pendingV2 = version(resource, 2L, SkillReviewStatus.PENDING);
        SkillResourceVersion pendingV3 = version(resource, 3L, SkillReviewStatus.PENDING);
        when(versionRepository.searchLatestPending("platform-a", SkillReviewStatus.PENDING, "", PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(pendingV3), PageRequest.of(0, 20), 1));

        var result = service.list("platform-a", new com.nexumcraft.platform.skill.web.SkillQuery(
                com.nexumcraft.platform.skill.web.SkillReviewTab.PENDING, null, 1, 20));

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).version()).isEqualTo(3L);
        assertThat(result.total()).isEqualTo(1L);
    }

    /**
     * 项目和场景模板选项只返回当前已审核、已启用、已发布的 Skill。
     */
    @Test
    void shouldListOnlyAvailableSkillOptions() {
        SkillResource resource = reviewedResource(TestIds.id(9L), 1L);
        resource.enable();
        resource.publish();
        SkillResourceVersion current = version(resource, 1L, SkillReviewStatus.APPROVED);
        when(versionRepository.findAvailableCurrent(
                "platform-a", SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC))
                .thenReturn(List.of(current));
        when(storage.exists(current.getObjectKey())).thenReturn(true);

        var result = service.listOptions("platform-a");

        assertThat(result).singleElement().satisfies(option -> {
            assertThat(option.id()).isEqualTo(TestIds.id(9L));
            assertThat(option.version()).isEqualTo(1L);
            assertThat(option.enabled()).isTrue();
            assertThat(option.publicationStatus()).isEqualTo(SkillPublicationStatus.PUBLIC);
        });
        verify(versionRepository).findAvailableCurrent(
                "platform-a", SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC);
    }

    /** 已发布资源的对象文件缺失时，不允许继续发布。 */
    @Test
    void shouldRejectPublishingSkillWhenPackageObjectIsMissing() {
        SkillResource resource = reviewedResource(TestIds.id(10L), 1L);
        resource.enable();
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(10L)))
                .thenReturn(Optional.of(resource));
        when(storage.exists(resource.getObjectKey())).thenReturn(false);

        assertThatThrownBy(() -> service.publish("platform-a", TestIds.id(10L), 0L))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_RESOURCE));
        assertThat(resource.getPublicationStatus()).isEqualTo(SkillPublicationStatus.OFFLINE);
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 删除 Skill 只应标记逻辑删除，并保留版本与对象文件。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    @Test
    void shouldLogicallyDeleteSkillWithoutDeletingVersionsOrFiles() {
        SkillResource resource = reviewedResource(TestIds.id(11L), 1L);
        ReflectionTestUtils.setField(resource, "globalReferenced", true);
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(11L)))
                .thenReturn(Optional.of(resource));
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.delete("platform-a", TestIds.id(11L), 0L);

        assertThat(resource.isDeleted()).isTrue();
        verify(repository).saveAndFlush(resource);
        verify(globalReferenceService).cancelIfReferenced(resource);
        verify(repository, never()).delete(any());
        verify(storage, never()).delete(any());
        verify(versionRepository, never()).deleteAll(any());
    }

    /** 停用全局 Skill 前必须先注销 Runtime 引用。 */
    @Test
    void shouldCancelGlobalReferenceBeforeDisablingSkill() {
        SkillResource resource = reviewedResource(TestIds.id(12L), 1L);
        resource.enable();
        resource.referenceGlobal();
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(12L)))
                .thenReturn(Optional.of(resource));
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.disable("platform-a", TestIds.id(12L), 0L);

        verify(globalReferenceService).cancelIfReferenced(resource);
        assertThat(resource.isEnabled()).isFalse();
    }

    /** 驳回新版本前必须先注销当前逻辑 Skill 的全局引用。 */
    @Test
    void shouldCancelGlobalReferenceBeforeRejectingVersion() {
        SkillResource resource = reviewedResource(TestIds.id(13L), 1L);
        resource.enable();
        resource.referenceGlobal();
        SkillResourceVersion pending = version(resource, 2L, SkillReviewStatus.PENDING);
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(13L)))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(TestIds.id(13L), 2L))
                .thenReturn(Optional.of(pending));
        when(versionRepository.saveAndFlush(pending)).thenReturn(pending);

        service.rejectVersion("platform-a", TestIds.id(13L), 2L, 0L, "不符合规范");

        verify(globalReferenceService).cancelIfReferenced(resource);
        assertThat(pending.getReviewStatus()).isEqualTo(SkillReviewStatus.REJECTED);
    }

    /** 切换当前版本前必须先注销旧版本的全局引用。 */
    @Test
    void shouldCancelGlobalReferenceBeforeSwitchingCurrentVersion() {
        SkillResource resource = reviewedResource(TestIds.id(14L), 1L);
        resource.enable();
        resource.referenceGlobal();
        SkillResourceVersion target = version(resource, 2L, SkillReviewStatus.APPROVED);
        when(repository.findByPlatformIdAndIdForUpdate("platform-a", TestIds.id(14L)))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findBySkillResourceIdAndVersionForUpdate(TestIds.id(14L), 2L))
                .thenReturn(Optional.of(target));
        when(repository.saveAndFlush(resource)).thenReturn(resource);

        service.setCurrentVersion("platform-a", TestIds.id(14L), 2L, 0L);

        verify(globalReferenceService).cancelIfReferenced(resource);
        assertThat(resource.getVersion()).isEqualTo(2L);
    }

    private SkillResource reviewedResource(UUID id, long version) {
        SkillResource resource = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(resource, "id", id);
        resource.approve("reviewer");
        ReflectionTestUtils.setField(resource, "version", version);
        return resource;
    }

    private SkillResourceVersion version(SkillResource resource, long version,
                                         SkillReviewStatus status) {
        SkillResourceVersion record = SkillResourceVersion.create(
                resource, version, draftWithPackage("Skill", "skills/skill/v" + version + "/package.zip",
                        "sha-v" + version));
        if (status == SkillReviewStatus.APPROVED) record.approve("reviewer");
        if (status == SkillReviewStatus.REJECTED) record.reject("rejected");
        return record;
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
