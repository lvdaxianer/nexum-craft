package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import java.io.ByteArrayInputStream;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    private SkillResourceService service;

    /**
     * 准备带文件适配器的 Skill 服务。
     */
    @BeforeEach
    void setUp() {
        service = new SkillResourceService(repository, storage, validator);
        when(validator.inspect(any(), anyString())).thenReturn(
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
     * 数据库提交失败时必须清理新对象并恢复旧资源元数据。
     */
    @Test
    void shouldCleanupNewObjectAndRestoreOldResourceWhenDatabaseFails() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        StoredSkillFile stored = new StoredSkillFile(
                "skills/platform-a/resource/v2/package.zip", 32L, "sha256");
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(stored);
        doThrow(new IllegalStateException("db unavailable"))
                .when(repository).saveAndFlush(existing);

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
    void shouldDeleteOldObjectAfterSuccessfulReplacement() {
        SkillResource existing = SkillResource.create("platform-a", draft("Skill"));
        when(repository.findByPlatformIdAndNormalizedNameForUpdate("platform-a", "skill"))
                .thenReturn(Optional.of(existing));
        StoredSkillFile stored = new StoredSkillFile(
                "skills/platform-a/resource/v2/package.zip", 32L, "sha256");
        when(storage.store(anyString(), any(), anyLong(), eq("application/zip")))
                .thenReturn(stored);
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        service.upload("platform-a", upload("skill.zip"));

        verify(storage).delete("skills/package.zip");
        assertThat(existing.getObjectKey()).isEqualTo(stored.objectKey());
        assertThat(existing.getName()).isEqualTo("Skill");
        assertThat(existing.getDescription()).isEqualTo("description");
        assertThat(existing.getTagsJson()).isEqualTo("[]");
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
}
