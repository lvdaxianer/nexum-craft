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
            "USER_SESSION_REFRESH_TOKENS", "AUDIT_LOGS");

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

        assertThat(appliedMigrations).isEqualTo(19);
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
