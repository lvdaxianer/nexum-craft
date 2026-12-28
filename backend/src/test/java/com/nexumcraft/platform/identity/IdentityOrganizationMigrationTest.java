package com.nexumcraft.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证身份与组织 schema 会在独立测试数据库中由 Flyway 创建。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@ActiveProfiles("test")
class IdentityOrganizationMigrationTest {
    private static final Set<String> REQUIRED_TABLES = Set.of(
            "DEPARTMENTS", "PLATFORM_USERS", "ROLES", "PERMISSIONS",
            "USER_ROLES", "ROLE_PERMISSIONS", "USER_SESSIONS", "LOGIN_CAPTCHAS",
            "USER_SESSION_REFRESH_TOKENS", "AUDIT_LOGS", "PASSWORD_ENCRYPTION_NONCES");
    private static final Set<String> UUID_PRIMARY_KEY_TABLES = Set.of(
            "DEPARTMENTS", "PLATFORM_USERS", "ROLES", "PERMISSIONS", "USER_ROLES",
            "ROLE_PERMISSIONS", "USER_SESSIONS", "USER_SESSION_REFRESH_TOKENS", "AUDIT_LOGS",
            "LOGIN_CAPTCHAS", "MODEL_CONFIGURATIONS", "DELIVERY_MATERIALS", "DELIVERY_ROUNDS",
            "DELIVERY_ARTIFACTS", "DELIVERY_EXECUTIONS", "PROJECTS", "WORKSPACES",
            "WORKSPACE_TASKS", "WORKSPACE_SNAPSHOTS", "SKILL_RESOURCES", "SKILL_RESOURCE_VERSIONS",
            "PROJECT_PROVISIONINGS", "NEXUM_SESSION_BINDINGS", "PLATFORM_SETTINGS",
            "DELIVERY_IDEMPOTENCY_RECORDS", "PROMPT_RESOURCES", "PROMPT_VERSIONS",
            "SCENARIO_TEMPLATES", "SCENARIO_TEMPLATE_SKILLS", "PROJECT_TEMPLATE_SNAPSHOTS",
            "PROJECT_TEMPLATE_SNAPSHOT_SKILLS", "PROJECT_REPOSITORIES", "GIT_CREDENTIALS",
            "ARTICLE_SHARES");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 验证首个迁移创建所有身份与组织核心表。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldCreateIdentityAndOrganizationTables() {
        Set<String> tables = jdbcTemplate.queryForList(
                        "select table_name from information_schema.tables "
                                + "where upper(table_schema) = 'PUBLIC'", String.class)
                .stream()
                .map(String::toUpperCase)
                .collect(Collectors.toSet());

        assertThat(tables).containsAll(REQUIRED_TABLES);
    }

    /**
     * 验证 Flyway 历史记录包含当前身份、审计与 Skill 版本迁移。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRecordSchemaVersion() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history "
                        + "where success = true and version is not null", Integer.class);

        assertThat(appliedMigrations).isEqualTo(59);
    }

    /** 验证所有平台实体表都使用 UUID 主键，避免新表回退到自增 BIGINT。 */
    @Test
    void shouldUseUuidPrimaryKeysAcrossPlatformTables() {
        for (String table : UUID_PRIMARY_KEY_TABLES) {
            String dataType = jdbcTemplate.queryForObject(
                    "select data_type from information_schema.columns "
                            + "where upper(table_schema) = 'PUBLIC' "
                            + "and upper(table_name) = ? and upper(column_name) = 'ID'",
                    String.class, table);

            assertThat(dataType).as("%s.id", table).isEqualToIgnoringCase("UUID");
        }
    }

    /**
     * 验证会话表同时保存访问令牌和刷新令牌的摘要及独立生命周期。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldCreateDualTokenSessionColumns() {
        Set<String> columns = jdbcTemplate.queryForList(
                        "select column_name from information_schema.columns "
                                + "where upper(table_schema) = 'PUBLIC' "
                                + "and upper(table_name) = 'USER_SESSIONS'", String.class)
                .stream()
                .map(String::toUpperCase)
                .collect(Collectors.toSet());

        assertThat(columns).contains(
                "TOKEN_HASH", "EXPIRES_AT", "REFRESH_TOKEN_HASH", "REFRESH_EXPIRES_AT",
                "REFRESH_TOKEN_VERSION", "REVOKE_REASON", "REMEMBER_ME");
    }
}
