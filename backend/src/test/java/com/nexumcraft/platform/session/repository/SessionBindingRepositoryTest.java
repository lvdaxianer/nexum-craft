package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
class SessionBindingRepositoryTest {
    private static final String PLATFORM_ID = "session-checkpoint-test";
    private static final UUID TEXT_MODEL_ID = UUID.randomUUID();
    private static final UUID MULTIMODAL_MODEL_ID = UUID.randomUUID();
    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID BINDING_ID = UUID.randomUUID();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SessionBindingRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void prepareBinding() {
        jdbcTemplate.update("DELETE FROM nexum_session_bindings WHERE platform_id = ?", PLATFORM_ID);
        jdbcTemplate.update("DELETE FROM workspaces WHERE platform_id = ?", PLATFORM_ID);
        jdbcTemplate.update("DELETE FROM projects WHERE platform_id = ?", PLATFORM_ID);
        jdbcTemplate.update("DELETE FROM model_configurations WHERE platform_id = ?", PLATFORM_ID);
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description, enabled, is_default,
                     default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'checkpoint-text', 'LOCAL_MODEL_SERVICE', 'checkpoint-text', 'TEXT_GENERATION',
                        4096, 4096, '[]', 'test', TRUE, FALSE, NULL, 0, ?, ?)
                """, TEXT_MODEL_ID, PLATFORM_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description, enabled, is_default,
                     default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'checkpoint-multimodal', 'LOCAL_MODEL_SERVICE', 'checkpoint-multimodal', 'MULTIMODAL',
                        4096, 4096, '[]', 'test', TRUE, FALSE, NULL, 0, ?, ?)
                """, MULTIMODAL_MODEL_ID, PLATFORM_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO projects
                    (id, platform_id, name, description, project_type, source,
                     scenario_key, text_model_id, multimodal_model_id, version, created_at, updated_at)
                VALUES (?, ?, 'checkpoint-project', 'test', 'FOLDER', 'test', 'QA', ?, ?, 0, ?, ?)
                """, PROJECT_ID, PLATFORM_ID, TEXT_MODEL_ID, MULTIMODAL_MODEL_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO workspaces
                    (id, platform_id, project_id, name, workspace_type, branch, root_path,
                     tags, status, version, created_at, updated_at, archived)
                VALUES (?, ?, ?, 'checkpoint-workspace', 'FOLDER', 'main', '/tmp/checkpoint-workspace',
                        '[]', 'READY', 0, ?, ?, FALSE)
                """, WORKSPACE_ID, PLATFORM_ID, PROJECT_ID, now, now);
        jdbcTemplate.update("""
                INSERT INTO nexum_session_bindings
                    (id, platform_id, project_id, workspace_id, scenario_key, session_id,
                     text_model_id, multimodal_model_id, model_snapshot, last_event_sequence,
                     version, created_at, updated_at, status)
                VALUES (?, ?, ?, ?, 'QA', 'checkpoint-session', ?, ?, '{}', 0, 0, ?, ?, 'ACTIVE')
                """, BINDING_ID, PLATFORM_ID, PROJECT_ID, WORKSPACE_ID,
                TEXT_MODEL_ID, MULTIMODAL_MODEL_ID, now, now);
    }

    @Test
    void advancesOnlyToTheHighestSequenceAndPreservesVersionSemantics() {
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, WORKSPACE_ID, 7L))).isEqualTo(1);
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, WORKSPACE_ID, 3L))).isZero();
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, WORKSPACE_ID, 7L))).isZero();
        assertThat(inTransaction(() -> repository.advanceEventSequence(
                PLATFORM_ID, WORKSPACE_ID, 11L))).isEqualTo(1);

        assertThat(jdbcTemplate.queryForMap(
                "SELECT last_event_sequence, version FROM nexum_session_bindings WHERE id = ?",
                BINDING_ID))
                .containsEntry("last_event_sequence", 11L)
                .containsEntry("version", 2L);
    }

    @Test
    void replacesRuntimeSessionOnlyWhenExpectedSessionIsStillBound() {
        assertThat(inTransaction(() -> repository.replaceRuntimeSessionIfCurrent(
                PLATFORM_ID, WORKSPACE_ID, "checkpoint-session", "replacement-session")))
                .isEqualTo(1);
        assertThat(inTransaction(() -> repository.replaceRuntimeSessionIfCurrent(
                PLATFORM_ID, WORKSPACE_ID, "checkpoint-session", "stale-replacement")))
                .isZero();

        assertThat(jdbcTemplate.queryForMap(
                "SELECT session_id, last_event_sequence, version FROM nexum_session_bindings WHERE id = ?",
                BINDING_ID))
                .containsEntry("session_id", "replacement-session")
                .containsEntry("last_event_sequence", 0L)
                .containsEntry("version", 1L);
    }

    @Test
    void concurrentAdvancesDoNotThrowOptimisticLockingAndKeepTheMaximum() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> first = submitAdvance(executor, start, 17L);
            Future<Integer> second = submitAdvance(executor, start, 19L);
            start.countDown();

            assertThat(first.get()).isIn(0, 1);
            assertThat(second.get()).isIn(0, 1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT last_event_sequence FROM nexum_session_bindings WHERE id = ?",
                    Long.class, BINDING_ID)).isEqualTo(19L);
        } finally {
            executor.shutdownNow();
        }
    }

    private Future<Integer> submitAdvance(
            ExecutorService executor, CountDownLatch start, long sequence) {
        return executor.submit(() -> {
            start.await();
            return inTransaction(() -> repository.advanceEventSequence(
                    PLATFORM_ID, WORKSPACE_ID, sequence));
        });
    }

    private <T> T inTransaction(Supplier<T> operation) {
        return new TransactionTemplate(transactionManager).execute(status -> operation.get());
    }
}
