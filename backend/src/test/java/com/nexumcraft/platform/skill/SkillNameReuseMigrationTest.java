package com.nexumcraft.platform.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/**
 * 验证逻辑删除后 Skill 名称可复用，同时保留活动名称唯一性。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
class SkillNameReuseMigrationTest {
    private static final String TEST_PLATFORM_ID = "platform-a";
    private static final String TEST_NORMALIZED_NAME = "system design";
    private static final String MIGRATION_LOCATION = "classpath:db/migration";
    private static final String H2_MIGRATION_LOCATION = "classpath:db/migration-h2";
    private static final String INSERT_SKILL_SQL = "insert into skill_resources ("
            + "id, platform_id, name, normalized_name, description, tags_json, "
            + "original_filename, object_key, content_type, file_size, sha256, "
            + "resource_version, lock_version, review_status, enabled, publication_status, "
            + "deleted, created_at, updated_at) values (?, ?, 'System Design', ?, 'description', '[]', "
            + "'system-design.zip', 'skills/system-design.zip', 'application/zip', 32, 'sha256', "
            + "1, 0, 'PENDING', false, 'OFFLINE', ?, current_timestamp, current_timestamp)";

    /** 验证已删除同名资源可复用、活动同名资源仍被数据库拒绝。 */
    @Test
    void shouldAllowSameNameAfterLogicalDeleteButRejectActiveDuplicate() throws Exception {
        String url = createDatabaseUrl();
        migrateToVersion(url, "29");
        insertSkill(url, "00000000-0000-0000-0000-000000000001", true);
        migrateToLatest(url);

        assertActiveNameRules(url);
    }

    /** 公共与个人 Skill 同名时允许共存，但个人同一用户内仍保持唯一。 */
    @Test
    void shouldAllowSameNameAcrossPublicAndPersonalScopes() throws Exception {
        String url = createDatabaseUrl();
        migrateToLatest(url);
        String ownerId = "00000000-0000-0000-0000-000000000010";
        insertUser(url, ownerId);

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            insertSkill(connection, "00000000-0000-0000-0000-000000000011", false);
            insertPersonalSkill(connection, "00000000-0000-0000-0000-000000000012", ownerId);

            assertThat(countSkills(connection)).isEqualTo(2);
            assertThatThrownBy(() -> insertPersonalSkill(
                    connection, "00000000-0000-0000-0000-000000000013", ownerId))
                    .as("same personal owner duplicate")
                    .isInstanceOf(SQLException.class);
        }
    }

    /** 创建隔离的 H2 数据库连接地址。 */
    private String createDatabaseUrl() {
        String databaseName = "skill_name_reuse_"
                + UUID.randomUUID().toString().replace("-", "");
        return "jdbc:h2:mem:" + databaseName + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    }

    /** 将测试数据库迁移到 V29，准备旧版唯一约束场景。 */
    private void migrateToVersion(String url, String version) {
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations(MIGRATION_LOCATION, H2_MIGRATION_LOCATION)
                .target(version)
                .load()
                .migrate();
    }

    /** 执行包含 V30 的最新数据库迁移。 */
    private void migrateToLatest(String url) {
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations(MIGRATION_LOCATION, H2_MIGRATION_LOCATION)
                .load()
                .migrate();
    }

    /** 向指定数据库写入逻辑删除的历史 Skill。 */
    private void insertSkill(String url, String id, boolean deleted)
            throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             PreparedStatement statement = connection.prepareStatement(INSERT_SKILL_SQL)) {
            statement.setObject(1, UUID.fromString(id));
            statement.setString(2, TEST_PLATFORM_ID);
            statement.setString(3, TEST_NORMALIZED_NAME);
            statement.setBoolean(4, deleted);
            statement.executeUpdate();
        }
    }

    /** 写入满足个人 Skill 外键约束的测试用户。 */
    private void insertUser(String url, String id) throws SQLException {
        String sql = "insert into platform_users (id, platform_id, username, password_hash, "
                + "display_name, status, version, deleted, created_at, updated_at) "
                + "values (?, ?, 'skill-owner', 'hash', 'Skill Owner', 'ENABLED', 0, false, "
                + "current_timestamp, current_timestamp)";
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(id));
            statement.setString(2, TEST_PLATFORM_ID);
            statement.executeUpdate();
        }
    }

    /** 向指定连接写入个人 Skill。 */
    private void insertPersonalSkill(Connection connection, String id, String ownerId)
            throws SQLException {
        String sql = "insert into skill_resources ("
                + "id, platform_id, owner_id, name, normalized_name, description, tags_json, "
                + "original_filename, object_key, content_type, file_size, sha256, "
                + "resource_version, lock_version, review_status, enabled, publication_status, "
                + "deleted, created_at, updated_at) values (?, ?, ?, 'System Design', ?, "
                + "'description', '[]', 'system-design.zip', 'skills/system-design-personal.zip', "
                + "'application/zip', 32, 'sha256-personal', 1, 0, 'APPROVED', true, 'OFFLINE', "
                + "false, current_timestamp, current_timestamp)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, UUID.fromString(id));
            statement.setString(2, TEST_PLATFORM_ID);
            statement.setObject(3, UUID.fromString(ownerId));
            statement.setString(4, TEST_NORMALIZED_NAME);
            statement.executeUpdate();
        }
    }

    /** 验证已删除同名可复用且活动同名仍然受唯一性保护。 */
    private void assertActiveNameRules(String url) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            insertSkill(connection, "00000000-0000-0000-0000-000000000002", false);
            assertThat(countSkills(connection)).isEqualTo(2);
            assertThatThrownBy(() -> insertSkill(
                    connection, "00000000-0000-0000-0000-000000000003", false))
                    .as("active duplicate")
                    .isInstanceOf(SQLException.class);
        }
    }

    /** 向已打开的连接写入测试 Skill。 */
    private void insertSkill(Connection connection, String id, boolean deleted)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_SKILL_SQL)) {
            statement.setObject(1, UUID.fromString(id));
            statement.setString(2, TEST_PLATFORM_ID);
            statement.setString(3, TEST_NORMALIZED_NAME);
            statement.setBoolean(4, deleted);
            statement.executeUpdate();
        }
    }

    /** 查询 Skill 资源总数。 */
    private int countSkills(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             var result = statement.executeQuery("select count(*) from skill_resources")) {
            result.next();
            return result.getInt(1);
        }
    }
}
