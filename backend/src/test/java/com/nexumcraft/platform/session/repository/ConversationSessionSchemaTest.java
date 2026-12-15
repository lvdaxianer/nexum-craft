package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * 快速会话数据库迁移契约测试。
 */
class ConversationSessionSchemaTest {
    @Test
    void migrationDefinesIndependentSessionWorkspaceAndTagBoundaries() throws IOException {
        ClassPathResource resource = new ClassPathResource(
                "db/migration/V33__quick_session_mode.sql");
        String migration = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(migration)
                .contains("CREATE TABLE conversation_session_workspaces")
                .contains("CREATE TABLE conversation_sessions")
                .contains("CREATE TABLE conversation_tags")
                .contains("CREATE TABLE conversation_session_tags")
                .contains("fk_conversation_sessions_workspace")
                .contains("uk_conversation_tags_owner_name")
                .contains("ck_conversation_session_workspaces_status")
                .contains("ck_conversation_sessions_status");
    }
}
