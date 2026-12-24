package com.nexumcraft.platform.project.material.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialVersion;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证项目资料表、版本表和项目范围唯一约束。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@DataJpaTest
@ActiveProfiles("test")
class ProjectMaterialPersistenceTest {
    private static final String PLATFORM_ID = "material-persistence-platform";
    private UUID projectId;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ProjectMaterialRepository repository;

    @Autowired
    private ProjectMaterialVersionRepository versionRepository;

    /** 创建满足项目外键的最小模型和项目记录。 */
    @BeforeEach
    void prepareProject() {
        UUID modelId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description,
                     enabled, is_default, default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'material-model', 'LOCAL_MODEL_SERVICE', 'material-model',
                        'TEXT_GENERATION', 4096, 4096, '[]', 'test', TRUE, FALSE,
                        NULL, 0, ?, ?)
                """, modelId, PLATFORM_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO projects
                    (id, platform_id, name, description, project_type, source, scenario_key,
                     text_model_id, multimodal_model_id, version, created_at, updated_at,
                     archived, deleted)
                VALUES (?, ?, 'material-project', 'test', 'FOLDER', 'test', 'DELIVERY',
                        ?, ?, 0, ?, ?, FALSE, FALSE)
                """, projectId, PLATFORM_ID, modelId, modelId, now, now);
    }

    /** 同项目同分组标题必须由数据库约束拒绝，跨项目和跨分组可以复用。 */
    @Test
    void shouldEnforceProjectGroupTitleUniqueness() {
        ProjectMaterial first = ProjectMaterial.create(PLATFORM_ID, projectId, "架构", "正文");
        first.moveTo("设计");
        repository.saveAndFlush(first);

        ProjectMaterial otherGroup = ProjectMaterial.create(PLATFORM_ID, projectId, "架构", "正文");
        otherGroup.moveTo("实现");
        repository.saveAndFlush(otherGroup);

        ProjectMaterial duplicate = ProjectMaterial.create(PLATFORM_ID, projectId, "架构", "正文");
        duplicate.moveTo("设计");
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /** 类型与分组筛选必须在数据库分页阶段生效。 */
    @Test
    void shouldFilterByKindAndGroupWithDatabasePagination() {
        ProjectMaterial markdown = repository.saveAndFlush(
                ProjectMaterial.create(PLATFORM_ID, projectId, "说明", "# 内容"));
        markdown.moveTo("项目说明");

        ProjectMaterial pdf = ProjectMaterial.create(PLATFORM_ID, projectId, "报销", "");
        pdf.moveTo("财务");
        pdf.attachFile("报销.pdf", "application/pdf", new byte[]{1, 2});
        repository.saveAndFlush(pdf);

        ProjectMaterial docx = ProjectMaterial.create(PLATFORM_ID, projectId, "需求", "");
        docx.moveTo("财务");
        docx.attachFile("需求.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[]{3, 4});
        repository.saveAndFlush(docx);

        ProjectMaterial xlsx = ProjectMaterial.create(PLATFORM_ID, projectId, "预算", "");
        xlsx.moveTo("财务");
        xlsx.attachFile("预算.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{5, 6});
        repository.saveAndFlush(xlsx);

        ProjectMaterial csv = ProjectMaterial.create(PLATFORM_ID, projectId, "明细", "a,b");
        csv.moveTo("报表");
        csv.attachFile("明细.csv", "text/csv", "a,b".getBytes());
        repository.saveAndFlush(csv);

        ProjectMaterial zip = ProjectMaterial.create(PLATFORM_ID, projectId, "归档", "");
        zip.moveTo("财务");
        zip.attachFile("归档.zip", "application/zip", new byte[]{7, 8});
        repository.saveAndFlush(zip);

        var pdfPage = repository.searchFiltered(PLATFORM_ID, projectId, null, "", null, "pdf",
                org.springframework.data.domain.PageRequest.of(0, 10));
        var markdownPage = repository.searchFiltered(PLATFORM_ID, projectId, null, "", null, "markdown",
                org.springframework.data.domain.PageRequest.of(0, 10));
        var wordPage = repository.searchFiltered(PLATFORM_ID, projectId, null, "", null, "word",
                org.springframework.data.domain.PageRequest.of(0, 10));
        var excelPage = repository.searchFiltered(PLATFORM_ID, projectId, null, "", null, "excel",
                org.springframework.data.domain.PageRequest.of(0, 10));
        var financeFirstPage = repository.searchFiltered(PLATFORM_ID, projectId, null, "", "财务", "",
                org.springframework.data.domain.PageRequest.of(0, 2));

        assertThat(pdfPage.getContent()).extracting(ProjectMaterial::getTitle).containsExactly("报销");
        assertThat(pdfPage.getTotalElements()).isEqualTo(1);
        assertThat(markdownPage.getContent()).extracting(ProjectMaterial::getTitle).containsExactly("说明");
        assertThat(wordPage.getContent()).extracting(ProjectMaterial::getTitle).containsExactly("需求");
        assertThat(excelPage.getContent()).extracting(ProjectMaterial::getTitle).containsExactlyInAnyOrder("预算", "明细");
        assertThat(financeFirstPage.getContent()).hasSize(2);
        assertThat(financeFirstPage.getTotalElements()).isEqualTo(4);
        assertThat(financeFirstPage.getTotalPages()).isEqualTo(2);
    }

    /** 资料和正文版本必须保留初始版本及乐观锁字段。 */
    @Test
    void shouldPersistMaterialAndImmutableVersion() {
        ProjectMaterial material = repository.saveAndFlush(
                ProjectMaterial.create(PLATFORM_ID, projectId, "说明", "# 内容"));
        ProjectMaterialVersion version = versionRepository.saveAndFlush(
                ProjectMaterialVersion.create(PLATFORM_ID, material.getId(), 1,
                        material.getTitle(), material.getContent()));
        entityManager.clear();

        assertThat(repository.findByPlatformIdAndProjectIdAndId(
                PLATFORM_ID, projectId, material.getId()))
                .get()
                .extracting(ProjectMaterial::getStatus, ProjectMaterial::getCurrentVersion,
                        ProjectMaterial::getLockVersion)
                .containsExactly(com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.ACTIVE,
                        1, 0L);
        assertThat(versionRepository.findByMaterialIdAndVersion(material.getId(), 1))
                .get()
                .extracting(ProjectMaterialVersion::getContent, ProjectMaterialVersion::getVersion)
                .containsExactly("# 内容", 1);
    }
}
