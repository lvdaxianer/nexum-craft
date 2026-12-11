package com.nexumcraft.platform.common.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/**
 * 验证逻辑删除资源释放名称，同时保留活动资源名称唯一性。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
class LogicalDeleteNameReuseMigrationTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final String MIGRATION_LOCATION = "classpath:db/migration";
    private static final String H2_MIGRATION_LOCATION = "classpath:db/migration-h2";

    /** 验证 Prompt 逻辑删除后可重新使用同名资源。 */
    @Test
    void shouldReuseDeletedPromptNameAndRejectActiveDuplicate() throws Exception {
        String url = createDatabaseUrl();
        migrateToVersion(url, "30");

        try (Connection connection = open(url)) {
            insertPrompt(connection, "00000000-0000-0000-0000-000000000101", true);
        }
        migrateToLatest(url);
        try (Connection connection = open(url)) {
            insertPrompt(connection, "00000000-0000-0000-0000-000000000102", false);

            assertThatThrownBy(() -> insertPrompt(
                    connection, "00000000-0000-0000-0000-000000000103", false))
                    .as("active Prompt duplicate")
                    .isInstanceOfSatisfying(SQLException.class,
                            exception -> assertThat(exception.getSQLState()).isEqualTo("23505"));
        }
    }

    /** 验证场景模板逻辑删除后可重新使用同名资源。 */
    @Test
    void shouldReuseDeletedTemplateNameAndRejectActiveDuplicate() throws Exception {
        String url = createDatabaseUrl();
        migrateToVersion(url, "30");

        try (Connection connection = open(url)) {
            insertPromptWithVersion(connection);
            insertTemplate(connection, "00000000-0000-0000-0000-000000000201", true);
        }
        migrateToLatest(url);
        try (Connection connection = open(url)) {
            insertTemplate(connection, "00000000-0000-0000-0000-000000000202", false);

            assertThatThrownBy(() -> insertTemplate(
                    connection, "00000000-0000-0000-0000-000000000203", false))
                    .as("active template duplicate")
                    .isInstanceOfSatisfying(SQLException.class,
                            exception -> assertThat(exception.getSQLState()).isEqualTo("23505"));
        }
    }

    /** 验证项目逻辑删除后可重建同名项目且活动项目仍保持大小写不敏感唯一。 */
    @Test
    void shouldReuseDeletedProjectNameAndRejectCaseInsensitiveActiveDuplicate() throws Exception {
        String url = createDatabaseUrl();
        migrateToVersion(url, "30");

        try (Connection connection = open(url)) {
            insertModels(connection);
            insertProject(connection, "00000000-0000-0000-0000-000000000401", "Architecture Plan", true);
        }
        migrateToLatest(url);
        try (Connection connection = open(url)) {
            insertProject(connection, "00000000-0000-0000-0000-000000000402", "architecture plan", false);

            assertThatThrownBy(() -> insertProject(
                    connection, "00000000-0000-0000-0000-000000000403", "ARCHITECTURE PLAN", false))
                    .as("case-insensitive active project duplicate")
                    .isInstanceOfSatisfying(SQLException.class,
                            exception -> assertThat(exception.getSQLState()).isEqualTo("23505"));
        }
    }

    /** 创建隔离的 H2 数据库地址。 */
    private String createDatabaseUrl() {
        return "jdbc:h2:mem:logical_delete_name_"
                + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    }

    /** 执行全部通用和 H2 专用迁移。 */
    private void migrateToLatest(String url) {
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations(MIGRATION_LOCATION, H2_MIGRATION_LOCATION)
                .load()
                .migrate();
    }

    /** 将测试数据库迁移到指定历史版本。 */
    private void migrateToVersion(String url, String version) {
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations(MIGRATION_LOCATION, H2_MIGRATION_LOCATION)
                .target(version)
                .load()
                .migrate();
    }

    /** 打开独立测试连接。 */
    private Connection open(String url) throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    /** 写入 Prompt 资源。 */
    private void insertPrompt(Connection connection, String id, boolean deleted)
            throws SQLException {
        String sql = ("insert into prompt_resources (id, platform_id, name, normalized_name, "
                + "description, tags_json, review_status, enabled, publication_status, "
                + "current_version, lock_version, deleted, created_at, updated_at) values "
                + "('%s', '%s', 'Architecture Prompt', 'architecture prompt', '', '[]', "
                + "'PENDING', false, 'OFFLINE', 1, 0, %s, current_timestamp, current_timestamp)")
                .formatted(id, PLATFORM_ID, deleted);
        execute(connection, sql);
    }

    /** 写入场景模板依赖的 Prompt 及版本。 */
    private void insertPromptWithVersion(Connection connection) throws SQLException {
        execute(connection, "insert into prompt_resources (id, platform_id, name, "
                + "normalized_name, description, tags_json, review_status, enabled, "
                + "publication_status, current_version, lock_version, deleted, created_at, "
                + "updated_at) values ('00000000-0000-0000-0000-000000000301', 'platform-a', "
                + "'Scenario Prompt', 'scenario prompt', '', '[]', 'PENDING', false, "
                + "'OFFLINE', 1, 0, false, current_timestamp, current_timestamp)");
        execute(connection, "insert into prompt_versions (id, platform_id, prompt_id, version, "
                + "content, created_at, updated_at) values "
                + "('00000000-0000-0000-0000-000000000302', 'platform-a', "
                + "'00000000-0000-0000-0000-000000000301', 1, 'prompt', current_timestamp, "
                + "current_timestamp)");
    }

    /** 写入场景模板名称记录。 */
    private void insertTemplate(Connection connection, String id, boolean deleted)
            throws SQLException {
        String sql = ("insert into scenario_templates (id, platform_id, name, normalized_name, "
                + "icon, description, prompt_id, prompt_version_id, prompt_snapshot, "
                + "review_status, enabled, publication_status, lock_version, deleted, "
                + "created_at, updated_at, published_version) values ('%s', 'platform-a', "
                + "'Architecture Template', 'architecture template', '🧩', '', "
                + "'00000000-0000-0000-0000-000000000301', "
                + "'00000000-0000-0000-0000-000000000302', 'prompt', 'PENDING', false, "
                + "'OFFLINE', 0, %s, current_timestamp, current_timestamp, 0)")
                .formatted(id, deleted);
        execute(connection, sql);
    }

    /** 写入项目所需的模型引用。 */
    private void insertModels(Connection connection) throws SQLException {
        execute(connection, "insert into model_configurations (id, platform_id, name, provider, "
                + "model_identifier, model_type, context_window, capabilities_json, "
                + "description, enabled, is_default, version, created_at, updated_at) values "
                + "('00000000-0000-0000-0000-000000000501', 'platform-a', 'Text', "
                + "'LOCAL_MODEL_SERVICE', 'text-model', 'TEXT_GENERATION', "
                + "4096, '{}', '', true, false, 0, current_timestamp, current_timestamp)");
        execute(connection, "insert into model_configurations (id, platform_id, name, provider, "
                + "model_identifier, model_type, context_window, capabilities_json, "
                + "description, enabled, is_default, version, created_at, updated_at) values "
                + "('00000000-0000-0000-0000-000000000502', 'platform-a', 'Vision', "
                + "'LOCAL_MODEL_SERVICE', 'vision-model', 'MULTIMODAL', "
                + "4096, '{}', '', true, false, 0, current_timestamp, current_timestamp)");
    }

    /** 写入项目名称记录。 */
    private void insertProject(Connection connection, String id, String name, boolean deleted)
            throws SQLException {
        String sql = ("insert into projects (id, platform_id, name, description, scenario_key, "
                + "project_type, source, text_model_id, multimodal_model_id, version, "
                + "created_at, updated_at, archived, deleted) values ('%s', 'platform-a', "
                + "'%s', '', 'CUSTOM', 'BLANK', '', "
                + "'00000000-0000-0000-0000-000000000501', "
                + "'00000000-0000-0000-0000-000000000502', 0, current_timestamp, "
                + "current_timestamp, false, %s)").formatted(id, name, deleted);
        execute(connection, sql);
    }

    /** 执行单条测试 SQL。 */
    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
