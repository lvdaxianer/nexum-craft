package com.nexumcraft.platform.audit.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * 验证审计操作者账号回填迁移具备幂等和平台隔离条件。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
class AuditActorAccountMigrationTest {
    private static final String MIGRATION_RESOURCE =
            "db/migration/V39__audit_actor_account_backfill.sql";

    /**
     * 验证迁移只回填同平台且账号为空的审计记录。
     *
     * @throws IOException 读取迁移资源失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldBackfillOnlyBlankAccountsWithinSamePlatform() throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(MIGRATION_RESOURCE)) {
            assertThat(input).as("migration resource").isNotNull();
            String migration = new String(input.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(migration).contains("UPDATE audit_logs");
            assertThat(migration).contains("SELECT platform_users.username");
            assertThat(migration).contains("platform_users.platform_id = audit_logs.platform_id");
            assertThat(migration).contains("platform_users.id = audit_logs.actor_user_id");
            assertThat(migration).contains("audit_logs.actor_account IS NULL");
        }
    }
}
