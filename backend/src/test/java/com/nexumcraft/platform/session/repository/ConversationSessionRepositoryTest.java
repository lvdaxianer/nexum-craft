package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConversationSessionRepositoryTest {
    private static final String PLATFORM_ID = "conversation-checkpoint-test";
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID SESSION_ID = UUID.randomUUID();
    private static final UUID BINDING_ID = UUID.randomUUID();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ConversationSessionRepository repository;

    @Autowired
    private SessionBindingRepository bindingRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void prepareSession() {
        jdbcTemplate.update("DELETE FROM conversation_sessions WHERE platform_id = ?", PLATFORM_ID);
        jdbcTemplate.update("DELETE FROM conversation_session_workspaces WHERE platform_id = ?", PLATFORM_ID);
        jdbcTemplate.update("DELETE FROM nexum_session_bindings WHERE platform_id = ?", PLATFORM_ID);
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO conversation_session_workspaces
                    (id, platform_id, owner_id, name, workspace_type, branch, root_path,
                     tags, status, archived, version, created_at, updated_at)
                VALUES (?, ?, ?, 'checkpoint-workspace', 'FOLDER', 'main', '/tmp/checkpoint-workspace',
                        '[]', 'READY', FALSE, 0, ?, ?)
                """, WORKSPACE_ID, PLATFORM_ID, OWNER_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO conversation_sessions
                    (id, platform_id, owner_id, workspace_id, runtime_session_id, title, title_source,
                     status, forked_from_id, last_message_at, version, created_at, updated_at,
                     idempotency_key, request_fingerprint, idempotency_scope, last_event_sequence,
                     personal_skill_fingerprint, personal_skill_names, personal_skill_version)
                VALUES (?, ?, ?, ?, 'runtime-checkpoint', 'Checkpoint', 'DEFAULT', 'ACTIVE',
                        NULL, NULL, 0, ?, ?, NULL, NULL, 'CREATE', 0, NULL, '[]', NULL)
                """, SESSION_ID, PLATFORM_ID, OWNER_ID, WORKSPACE_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO nexum_session_bindings
                    (id, platform_id, project_id, workspace_id, scenario_key, session_id,
                     text_model_id, multimodal_model_id, model_snapshot, last_event_sequence,
                     version, created_at, updated_at, status, personal_skill_fingerprint,
                     personal_skill_names, personal_skill_version)
                VALUES (?, ?, ?, ?, 'QA', 'runtime-binding', ?, ?, '{}', 0, 0, ?, ?,
                        'ACTIVE', NULL, '', NULL)
                """, BINDING_ID, PLATFORM_ID, UUID.randomUUID(), WORKSPACE_ID,
                UUID.randomUUID(), UUID.randomUUID(), now, now);
    }

    @Test
    void advancesOnlyToTheHighestSequenceAndPreservesVersionSemantics() {
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, SESSION_ID, 7L))).isEqualTo(1);
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, SESSION_ID, 3L))).isZero();
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, SESSION_ID, 7L))).isZero();
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, SESSION_ID, 11L))).isEqualTo(1);

        assertThat(jdbcTemplate.queryForMap(
                "SELECT last_event_sequence, version FROM conversation_sessions WHERE id = ?",
                SESSION_ID))
                .containsEntry("last_event_sequence", 11L)
                .containsEntry("version", 2L);
    }

    @Test
    void updatesSkillSnapshotWithoutOverwritingANewerVersion() {
        assertThat(inTransaction(() -> repository.updatePersonalSkillSnapshot(
                PLATFORM_ID, OWNER_ID, SESSION_ID, 3L,
                "fingerprint-v3", "skill-a\u001fskill-b"))).isEqualTo(1);
        assertThat(inTransaction(() -> repository.updatePersonalSkillSnapshot(
                PLATFORM_ID, OWNER_ID, SESSION_ID, 2L,
                "fingerprint-v2", "skill-a"))).isZero();

        assertThat(jdbcTemplate.queryForMap(
                "SELECT personal_skill_fingerprint, personal_skill_names, personal_skill_version "
                        + "FROM conversation_sessions WHERE id = ?", SESSION_ID))
                .containsEntry("personal_skill_fingerprint", "fingerprint-v3")
                .containsEntry("personal_skill_names", "skill-a\u001fskill-b")
                .containsEntry("personal_skill_version", 3L);
    }

    @Test
    void updatesWorkspaceSkillSnapshotWithoutOverwritingANewerVersion() {
        assertThat(inTransaction(() -> bindingRepository.updatePersonalSkillSnapshot(
                PLATFORM_ID, WORKSPACE_ID, 3L,
                "fingerprint-v3", "skill-a"))).isEqualTo(1);
        assertThat(inTransaction(() -> bindingRepository.updatePersonalSkillSnapshot(
                PLATFORM_ID, WORKSPACE_ID, 2L,
                "fingerprint-v2", "skill-old"))).isZero();

        assertThat(jdbcTemplate.queryForMap(
                "SELECT personal_skill_fingerprint, personal_skill_names, personal_skill_version "
                        + "FROM nexum_session_bindings WHERE id = ?", BINDING_ID))
                .containsEntry("personal_skill_fingerprint", "fingerprint-v3")
                .containsEntry("personal_skill_names", "skill-a")
                .containsEntry("personal_skill_version", 3L);
    }

    private <T> T inTransaction(Supplier<T> operation) {
        return new TransactionTemplate(transactionManager).execute(status -> operation.get());
    }
}
