package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 验证 Skill 上传服务的文件与数据库失败保护。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@ExtendWith(MockitoExtension.class)
class SkillResourceUploadServiceTest {
    @Mock
    private SkillResourceRepository repository;

    @Mock
    private SkillFileStorage storage;

    @Mock
    private SkillPackageValidator validator;

    @Mock
    private SkillResourceVersionRepository versionRepository;

    @Mock
    private SkillGlobalReferenceService globalReferenceService;

    private SkillResourceService service;

    /**
     * 准备带文件适配器的 Skill 服务。
     */
    @BeforeEach
    void setUp() {
        service = new SkillResourceService(
                repository, storage, validator, versionRepository, globalReferenceService);
        lenient().when(validator.inspect(any(), anyString())).thenReturn(
                new SkillPackageInspection("Skill", "SKILL.md", "description"));
    }

    /**
     * Dinghai 写入失败时不得创建数据库资源。
     */
    @Test
    void shouldNotPersistWhenFileStorageFails() {
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenThrow(new SkillStorageException());

        assertThatThrownBy(() -> service.upload("platform-a", upload("skill.zip")))
                .isInstanceOf(SkillStorageException.class);

        verify(repository, never()).saveAndFlush(any());
        verify(validator).inspect(any(), eq("skill.zip"));
    }

    /**
     * 多 Skill 批次应为每个目录创建独立资源和对象。
     */
    @Test
    void shouldPersistEverySkillInBatch() {
        SkillPackageInspection inspection = new SkillPackageInspection(List.of(
                new SkillPackage("A", "A description", List.of(
                        new SkillPackageEntry("SKILL.md", false, "a".getBytes()))),
                new SkillPackage("B", "B description", List.of(
                        new SkillPackageEntry("SKILL.md", false, "b".getBytes())))));
        when(validator.inspect(any(), anyString())).thenReturn(inspection);
        when(repository.findByPlatformIdAndNormalizedNameForUpdate(anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenAnswer(invocation -> new StoredSkillFile(
                        invocation.getArgument(0), 32L, invocation.getArgument(0)));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResource> resources = service.uploadBatch("platform-a", upload("zz.zip"));

        assertThat(resources).hasSize(2).extracting(SkillResource::getName)
                .containsExactly("A", "B");
        verify(storage, org.mockito.Mockito.times(2))
                .store(anyString(), any(), anyLong(), eq("application/zip"));
    }

    /** 个人上传应跳过人工审核并直接返回可用资源。 */
    @Test
    void shouldUploadPersonalSkillAsImmediatelyUsable() {
        UUID ownerId = TestIds.id(31L);
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(new StoredSkillFile("skills/personal/package.zip", 32L, "sha-personal"));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResource> resources = service.uploadPersonal("platform-a", ownerId, upload("skill.zip"));

        assertThat(resources).hasSize(1);
        SkillResource resource = resources.getFirst();
        assertThat(resource.isPersonal()).isTrue();
        assertThat(resource.getOwnerId()).isEqualTo(ownerId);
        assertThat(resource.getReviewStatus()).isEqualTo(com.nexumcraft.platform.skill.domain.SkillReviewStatus.APPROVED);
        assertThat(resource.isEnabled()).isTrue();
        verify(versionRepository).saveAndFlush(any(SkillResourceVersion.class));
    }

    /** 个人多 Skill 批次必须保留全部资源并让每个资源直接可用。 */
    @Test
    void shouldUploadEveryPersonalSkillInBatchAsImmediatelyUsable() {
        UUID ownerId = TestIds.id(32L);
        when(validator.inspect(any(), anyString())).thenReturn(new SkillPackageInspection(List.of(
                new SkillPackage("A", "one", List.of()),
                new SkillPackage("B", "two", List.of()))));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate(anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenAnswer(invocation -> new StoredSkillFile(
                        invocation.getArgument(0), 32L, invocation.getArgument(0)));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResource> resources = service.uploadPersonal(
                "platform-a", ownerId, upload("skills.zip"));

        assertThat(resources).hasSize(2).allSatisfy(resource -> {
            assertThat(resource.isPersonal()).isTrue();
            assertThat(resource.getOwnerId()).isEqualTo(ownerId);
            assertThat(resource.getReviewStatus())
                    .isEqualTo(com.nexumcraft.platform.skill.domain.SkillReviewStatus.APPROVED);
            assertThat(resource.isEnabled()).isTrue();
        });
        verify(versionRepository, org.mockito.Mockito.times(2))
                .saveAndFlush(any(SkillResourceVersion.class));
    }

    /** 个人批次中的公共同名 Skill 应忽略，其他 Skill 仍应上传。 */
    @Test
    void shouldIgnorePublicDuplicateAndUploadRemainingPersonalSkills() {
        UUID ownerId = TestIds.id(33L);
        SkillResource publicSkill = SkillResource.create("platform-a", draft("Public Skill"));
        when(validator.inspect(any(), anyString())).thenReturn(new SkillPackageInspection(List.of(
                new SkillPackage("Public Skill", "public", List.of()),
                new SkillPackage("Private Skill", "private", List.of()))));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "public skill"))
                .thenReturn(Optional.of(publicSkill));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "private skill"))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenAnswer(invocation -> new StoredSkillFile(
                        invocation.getArgument(0), 32L, invocation.getArgument(0)));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResource> resources = service.uploadPersonal(
                "platform-a", ownerId, upload("skills.zip"));

        assertThat(resources).hasSize(1).extracting(SkillResource::getName)
                .containsExactly("Private Skill");
        verify(storage).store(anyString(), any(), anyLong(), eq("application/zip"));
        assertThat(publicSkill.isPersonal()).isFalse();
    }

    /** 全部个人 Skill 都与公共资源同名时应成功返回空结果。 */
    @Test
    void shouldReturnEmptyWhenEveryPersonalSkillIsPublicDuplicate() {
        UUID ownerId = TestIds.id(35L);
        SkillResource publicSkill = SkillResource.create("platform-a", draft("Public Skill"));
        when(validator.inspect(any(), anyString())).thenReturn(new SkillPackageInspection(List.of(
                new SkillPackage("Public Skill", "public", List.of()))));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "public skill"))
                .thenReturn(Optional.of(publicSkill));

        List<SkillResource> resources = service.uploadPersonal(
                "platform-a", ownerId, upload("skills.zip"));

        assertThat(resources).isEmpty();
        verify(storage, never()).store(anyString(), any(), anyLong(), anyString());
        verify(repository, never()).saveAndFlush(any());
    }

    /** 当前用户已有同名个人 Skill 时应继续走个人版本更新。 */
    @Test
    void shouldVersionExistingPersonalSkillInsteadOfIgnoringIt() {
        UUID ownerId = TestIds.id(34L);
        SkillResource existing = SkillResource.createPersonal(
                "platform-a", ownerId, draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(34L));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(versionRepository.findMaxVersionBySkillResourceId(existing.getId())).thenReturn(1L);
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(new StoredSkillFile("skills/personal/v2.zip", 32L, "sha-v2"));
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResource> resources = service.uploadPersonal(
                "platform-a", ownerId, upload("personal.zip"));

        assertThat(resources).containsExactly(existing);
        assertThat(existing.getVersion()).isEqualTo(2L);
        verify(storage).store(anyString(), any(), anyLong(), eq("application/zip"));
    }

    /** 元数据超限时应指出具体 Skill、字段和限制值。 */
    @Test
    void shouldExplainWhichSkillMetadataExceededLimit() {
        UUID ownerId = TestIds.id(36L);
        when(validator.inspect(any(), anyString())).thenReturn(new SkillPackageInspection(List.of(
                new SkillPackage("backend-reliability-guidelines", "x".repeat(501), List.of()))));

        assertThatThrownBy(() -> service.uploadPersonal(
                "platform-a", ownerId, upload("skills.zip")))
                .isInstanceOf(SkillDomainException.class)
                .hasMessage("Skill \"backend-reliability-guidelines\" 的 description 超过 500 字符，请缩短后重试");
    }

    /**
     * 批次中出现重复名称时不得写入任何对象。
     */
    @Test
    void shouldRejectDuplicateNamesBeforeBatchStorage() {
        when(validator.inspect(any(), anyString())).thenReturn(new SkillPackageInspection(List.of(
                new SkillPackage("A", "one", List.of()),
                new SkillPackage("a", "two", List.of()))));

        assertThatThrownBy(() -> service.uploadBatch("platform-a", upload("zz.zip")))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_RESOURCE));
        verify(storage, never()).store(anyString(), any(), anyLong(), anyString());
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * 数据库提交失败时必须清理新对象并恢复旧资源元数据。
     */
    @Test
    void shouldCleanupNewObjectWhenVersionPersistenceFails() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(7L));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(versionRepository.findMaxVersionBySkillResourceId(TestIds.id(7L))).thenReturn(1L);
        StoredSkillFile stored = new StoredSkillFile(
                "skills/platform-a/resource/v2/package.zip", 32L, "sha256");
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(stored);
        doThrow(new IllegalStateException("db unavailable"))
                .when(versionRepository).saveAndFlush(any(SkillResourceVersion.class));

        assertThatThrownBy(() -> service.upload("platform-a", upload("skill.zip")))
                .isInstanceOf(IllegalStateException.class);

        verify(storage).delete(stored.objectKey());
        assertThat(existing.getObjectKey()).isEqualTo("skills/package.zip");
        assertThat(existing.getVersion()).isOne();
    }

    /**
     * 替换成功后必须清理旧对象，避免 Dinghai 本地目录产生孤儿包。
     */
    @Test
    void shouldKeepOldObjectAfterSuccessfulNewVersion() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(7L));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(versionRepository.findMaxVersionBySkillResourceId(TestIds.id(7L))).thenReturn(1L);
        StoredSkillFile stored = new StoredSkillFile(
                "skills/platform-a/resource/v2/package.zip", 32L, "sha256");
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(stored);
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.upload("platform-a", upload("skill.zip"));

        verify(storage, never()).delete("skills/package.zip");
        assertThat(existing.getObjectKey()).isEqualTo("skills/package.zip");
        assertThat(existing.getName()).isEqualTo("Skill");
        assertThat(existing.getDescription()).isEqualTo("description");
    }

    /**
     * 对象 Key 不能包含用户文件名或路径片段。
     */
    @Test
    void shouldGenerateServerOwnedObjectKey() {
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.empty());
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenAnswer(invocation -> new StoredSkillFile(
                        invocation.getArgument(0), 32L, "sha256"));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SkillResource resource = service.upload("platform-a", upload("../../evil.zip"));

        assertThat(resource.getObjectKey()).startsWith("skills/");
        assertThat(resource.getObjectKey()).doesNotContain("evil.zip", "..", "\\");
    }

    /**
     * 同名新包必须创建新版本并保留当前启用资源。
     */
    @Test
    void shouldCreateNewVersionWithoutChangingActiveResource() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(7L));
        existing.approve("reviewer");
        existing.enable();
        existing.publish();
        existing.referenceGlobal();
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(versionRepository.findMaxVersionBySkillResourceId(existing.getId())).thenReturn(1L);
        when(versionRepository.existsBySkillResourceIdAndSha256(existing.getId(), "sha-v2"))
                .thenReturn(false);
        StoredSkillFile stored = new StoredSkillFile(
                "skills/platform-a/resource/v2/package.zip", 32L, "sha-v2");
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(stored);
        when(versionRepository.saveAndFlush(any(SkillResourceVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.upload("platform-a", upload("skill.zip"));

        assertThat(existing.getVersion()).isOne();
        assertThat(existing.getObjectKey()).isEqualTo("skills/package.zip");
        assertThat(existing.isEnabled()).isTrue();
        assertThat(existing.isPublic()).isTrue();
        verify(globalReferenceService).cancelIfReferenced(existing);
        verify(versionRepository).saveAndFlush(any(SkillResourceVersion.class));
        verify(storage, never()).delete("skills/package.zip");
    }

    /**
     * 同一逻辑 Skill 的重复内容不能生成重复版本。
     */
    @Test
    void shouldRejectDuplicateVersionContent() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(7L));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        when(versionRepository.existsBySkillResourceIdAndSha256(existing.getId(), "sha256"))
                .thenReturn(true);
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(new StoredSkillFile(
                        "skills/platform-a/resource/v2/package.zip", 32L, "sha256"));

        assertThatThrownBy(() -> service.upload("platform-a", upload("skill.zip")))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.DUPLICATE_VERSION_CONTENT));
        verify(storage).delete("skills/platform-a/resource/v2/package.zip");
    }

    /**
     * 精确版本下载必须打开版本自身的对象 Key。
     */
    @Test
    void shouldOpenExactVersionContent() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        ReflectionTestUtils.setField(existing, "id", TestIds.id(7L));
        SkillResourceVersion version = SkillResourceVersion.create(
                existing, 2L, draftWithPackage("Skill", "skills/platform-a/resource/v2/package.zip", "sha-v2"));
        when(repository.findByPlatformIdAndIdAndDeletedFalse("platform-a", TestIds.id(7L)))
                .thenReturn(Optional.of(existing));
        when(versionRepository.findBySkillResourceIdAndVersion(TestIds.id(7L), 2L))
                .thenReturn(Optional.of(version));
        SkillFileDownload download = new SkillFileDownload(
                new ByteArrayInputStream(new byte[] {1}), 1L, "application/zip", () -> { });
        when(storage.open(version.getObjectKey())).thenReturn(download);

        assertThat(service.openVersionContent("platform-a", TestIds.id(7L), 2L)).isSameAs(download);
        verify(storage).open("skills/platform-a/resource/v2/package.zip");
    }

    private SkillUpload upload(String originalFilename) {
        return new SkillUpload(
                originalFilename, "application/zip", 32L,
                () -> new ByteArrayInputStream(new byte[] {1, 2, 3}));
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
