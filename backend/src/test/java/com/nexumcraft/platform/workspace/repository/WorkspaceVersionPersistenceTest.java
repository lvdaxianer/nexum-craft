package com.nexumcraft.platform.workspace.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证工作区版本实体、manifest 条目和平台范围查询。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@DataJpaTest
@ActiveProfiles("test")
class WorkspaceVersionPersistenceTest {
    private static final String PLATFORM_ID = "version-test-platform";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private WorkspaceVersionRepository versionRepository;

    @Autowired
    private WorkspaceVersionFileRepository fileRepository;

    @Autowired
    private WorkspaceBlobObjectRepository blobRepository;

    @Autowired
    private WorkspaceSyncEntryRepository syncEntryRepository;

    private UUID workspaceId;

    /**
     * 创建最小工作区外键链路，避免测试依赖 HTTP 或工作区服务。
     */
    @BeforeEach
    void prepareWorkspace() {
        UUID modelId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        workspaceId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description, enabled, is_default,
                     default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'test-model', 'LOCAL_MODEL_SERVICE', 'test-model', 'TEXT_GENERATION',
                        4096, 4096, '[]', 'test', TRUE, FALSE, NULL, 0, ?, ?)
                """, modelId, PLATFORM_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO projects
                    (id, platform_id, name, description, project_type, source,
                     scenario_key, text_model_id, multimodal_model_id, version, created_at, updated_at)
                VALUES (?, ?, 'version-project', 'test', 'FOLDER', 'test', 'DELIVERY', ?, ?, 0, ?, ?)
                """, projectId, PLATFORM_ID, modelId, modelId, now, now);
        jdbcTemplate.update("""
                INSERT INTO workspaces
                    (id, platform_id, project_id, name, workspace_type, branch, root_path,
                     tags, status, version, created_at, updated_at, archived)
                VALUES (?, ?, ?, 'version-workspace', 'FOLDER', 'main', '/tmp/version-workspace',
                        '[]', 'READY', 0, ?, ?, FALSE)
                """, workspaceId, PLATFORM_ID, projectId, now, now);
    }

    /**
     * baseline 和 manifest 条目必须能按平台、工作区和目录范围持久化读取。
     */
    @Test
    void shouldPersistPlatformScopedBaselineAndManifestFiles() {
        WorkspaceVersion version = versionRepository.saveAndFlush(WorkspaceVersion.create(
                PLATFORM_ID,
                new WorkspaceVersionDraft(workspaceId, "references", WorkspaceVersionKind.BASELINE,
                        1, "", "manifest-hash", 1, 12L, "system")));
        WorkspaceVersionFile file = fileRepository.saveAndFlush(
                WorkspaceVersionFile.create(version.getId(), "需求.md", "blob-hash", 12L));

        assertThat(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirOrderByVersionNoDesc(
                PLATFORM_ID, workspaceId, "references"))
                .extracting(WorkspaceVersion::getVersionNo)
                .containsExactly(1);
        assertThat(fileRepository.findByVersionIdOrderByPath(version.getId()))
                .extracting(WorkspaceVersionFile::getPath)
                .containsExactly("需求.md");
        assertThat(file.getBlobHash()).isEqualTo("blob-hash");

        WorkspaceBlobObject blob = blobRepository.saveAndFlush(
                WorkspaceBlobObject.create(PLATFORM_ID, "blob-hash", 12L));
        WorkspaceSyncEntry entry = syncEntryRepository.saveAndFlush(WorkspaceSyncEntry.create(
                PLATFORM_ID, workspaceId, "references", WorkspaceSyncOperation.UPSERT,
                "需求.md", "blob-hash"));
        assertThat(blobRepository.findByPlatformIdAndRefCountOrderByUpdatedAtAsc(PLATFORM_ID, 0))
                .extracting(WorkspaceBlobObject::getHash)
                .containsExactly("blob-hash");
        assertThat(syncEntryRepository
                .findTop100ByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                        PLATFORM_ID, workspaceId, WorkspaceSyncStatus.PENDING))
                .extracting(WorkspaceSyncEntry::getId)
                .containsExactly(entry.getId());
    }
}
