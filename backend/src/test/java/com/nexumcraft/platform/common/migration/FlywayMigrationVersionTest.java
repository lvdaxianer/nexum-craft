package com.nexumcraft.platform.common.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * 校验 Flyway 迁移版本与已应用数据库历史保持一致。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
class FlywayMigrationVersionTest {
    private static final Pattern MIGRATION_PATTERN = Pattern.compile("^V([^_]+)__.*\\.sql$");
    private static final String WORKSPACE_MIGRATION_VERSION = "13";
    private static final String SKILL_MIGRATION_VERSION = "14";
    private static final String PROJECT_DELETE_MIGRATION_VERSION = "27";
    private static final String SCENARIO_TEMPLATE_MIGRATION_VERSION = "28";
    private static final String SCENARIO_TEMPLATE_VERSION_MIGRATION_VERSION = "29";
    private static final String SKILL_GLOBAL_REFERENCE_MIGRATION_VERSION = "32";
    private static final String QUICK_SESSION_MIGRATION_VERSION = "33";
    private static final String QUICK_SESSION_IDEMPOTENCY_MIGRATION_VERSION = "34";
    private static final String QUICK_SESSION_FORK_IDEMPOTENCY_MIGRATION_VERSION = "35";
    private static final String QUICK_SESSION_EVENT_CHECKPOINT_MIGRATION_VERSION = "36";
    private static final String WORKSPACE_MIGRATION_FILENAME = "V13__workspace_persistence.sql";
    private static final String SKILL_MIGRATION_FILENAME = "V14__skill_marketplace_resources.sql";
    private static final String PROJECT_DELETE_MIGRATION_FILENAME = "V27__project_logical_delete.sql";
    private static final String SCENARIO_TEMPLATE_MIGRATION_FILENAME = "V28__prompt_and_scenario_templates.sql";
    private static final String SCENARIO_TEMPLATE_VERSION_MIGRATION_FILENAME =
            "V29__scenario_template_versions.sql";
    private static final String SKILL_GLOBAL_REFERENCE_MIGRATION_FILENAME =
            "V32__skill_global_reference.sql";
    private static final String QUICK_SESSION_MIGRATION_FILENAME =
            "V33__quick_session_mode.sql";
    private static final String QUICK_SESSION_IDEMPOTENCY_MIGRATION_FILENAME =
            "V34__conversation_session_idempotency.sql";
    private static final String QUICK_SESSION_FORK_IDEMPOTENCY_MIGRATION_FILENAME =
            "V35__conversation_session_fork_idempotency.sql";
    private static final String QUICK_SESSION_EVENT_CHECKPOINT_MIGRATION_FILENAME =
            "V36__conversation_session_event_checkpoint.sql";

    /**
     * 确保迁移版本唯一，并保留工作区与 Skill 的既有版本号。
     *
     * @throws IOException 读取迁移资源失败
     */
    @Test
    void shouldKeepMigrationVersionsUniqueAndCompatibleWithAppliedHistory() throws IOException {
        Resource[] resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:/db/migration/V*.sql");
        Map<String, List<String>> migrationsByVersion = Arrays.stream(resources)
                .map(Resource::getFilename)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(this::extractVersion));

        assertThat(migrationsByVersion.get(WORKSPACE_MIGRATION_VERSION))
                .containsExactly(WORKSPACE_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(SKILL_MIGRATION_VERSION))
                .containsExactly(SKILL_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(PROJECT_DELETE_MIGRATION_VERSION))
                .containsExactly(PROJECT_DELETE_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(SCENARIO_TEMPLATE_MIGRATION_VERSION))
                .containsExactly(SCENARIO_TEMPLATE_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(SCENARIO_TEMPLATE_VERSION_MIGRATION_VERSION))
                .containsExactly(SCENARIO_TEMPLATE_VERSION_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(SKILL_GLOBAL_REFERENCE_MIGRATION_VERSION))
                .containsExactly(SKILL_GLOBAL_REFERENCE_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(QUICK_SESSION_MIGRATION_VERSION))
                .containsExactly(QUICK_SESSION_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(QUICK_SESSION_IDEMPOTENCY_MIGRATION_VERSION))
                .containsExactly(QUICK_SESSION_IDEMPOTENCY_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(QUICK_SESSION_FORK_IDEMPOTENCY_MIGRATION_VERSION))
                .containsExactly(QUICK_SESSION_FORK_IDEMPOTENCY_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.get(QUICK_SESSION_EVENT_CHECKPOINT_MIGRATION_VERSION))
                .containsExactly(QUICK_SESSION_EVENT_CHECKPOINT_MIGRATION_FILENAME);
        assertThat(migrationsByVersion.values())
                .allSatisfy(migrations -> assertThat(migrations).hasSize(1));
    }

    /**
     * 从迁移文件名中提取 Flyway 版本号。
     *
     * @param filename 迁移资源文件名
     * @return Flyway 版本号
     */
    private String extractVersion(String filename) {
        Matcher matcher = MIGRATION_PATTERN.matcher(filename);
        assertThat(matcher.matches()).as("迁移文件名格式: %s", filename).isTrue();
        return matcher.group(1);
    }
}
