package db.migration;

import com.nexumcraft.platform.common.persistence.UuidV7Generator;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * 将历史 BIGINT identity 主键一次性迁移为 PostgreSQL 原生 UUIDv7。
 *
 * <p>迁移期间先在内存中建立每张表的旧主键映射，再替换主键和内部外键，
 * 因此不会因排序或插入顺序变化破坏历史关系。新数据由实体生命周期回调生成 UUIDv7。</p>
 */
public class V21__uuidv7_primary_keys extends BaseJavaMigration {
    private static final List<String> TABLES = List.of(
            "departments",
            "platform_users",
            "roles",
            "permissions",
            "user_roles",
            "role_permissions",
            "user_sessions",
            "user_session_refresh_tokens",
            "audit_logs",
            "login_captchas",
            "model_configurations",
            "delivery_materials",
            "delivery_rounds",
            "delivery_artifacts",
            "delivery_executions",
            "projects",
            "workspaces",
            "workspace_tasks",
            "workspace_snapshots",
            "skill_resources",
            "skill_resource_versions",
            "project_provisionings",
            "nexum_session_bindings",
            "platform_settings",
            "delivery_idempotency_records");

    private static final Map<String, List<String>> UUID_REFERENCES = Map.ofEntries(
            Map.entry("departments", List.of("parent_id")),
            Map.entry("platform_users", List.of("department_id")),
            Map.entry("user_roles", List.of("user_id", "role_id")),
            Map.entry("role_permissions", List.of("role_id", "permission_id")),
            Map.entry("user_sessions", List.of("user_id")),
            Map.entry("user_session_refresh_tokens", List.of("session_id")),
            Map.entry("audit_logs", List.of("actor_user_id")),
            Map.entry("projects", List.of("text_model_id", "multimodal_model_id")),
            Map.entry("workspaces", List.of("project_id")),
            Map.entry("workspace_tasks", List.of("workspace_id")),
            Map.entry("workspace_snapshots", List.of("workspace_id")),
            Map.entry("skill_resource_versions", List.of("skill_resource_id")),
            Map.entry("delivery_rounds", List.of("material_id")),
            Map.entry("delivery_artifacts", List.of("round_id", "previous_artifact_id", "reviewed_by")),
            Map.entry("delivery_executions", List.of("round_id")),
            Map.entry("project_provisionings", List.of("project_id", "workspace_id")),
            Map.entry("nexum_session_bindings", List.of(
                    "project_id", "workspace_id", "text_model_id", "multimodal_model_id")),
            Map.entry("delivery_idempotency_records", List.of("round_id")));

    private static final List<String> INDEXES = List.of(
            "idx_departments_platform_parent",
            "idx_platform_users_platform_status",
            "idx_user_roles_platform_user",
            "idx_role_permissions_platform_role",
            "idx_user_sessions_platform_user",
            "idx_user_sessions_platform_refresh",
            "idx_session_refresh_tokens_session",
            "idx_login_captchas_platform_expiry",
            "idx_audit_logs_platform_created",
            "idx_model_configurations_platform_filter",
            "idx_delivery_rounds_platform_workspace",
            "idx_delivery_artifacts_round_stage",
            "idx_delivery_executions_round_created",
            "idx_projects_platform_id",
            "idx_projects_platform_text_model",
            "idx_projects_platform_multimodal_model",
            "idx_workspaces_platform_project",
            "idx_workspace_snapshots_workspace",
            "idx_skill_resources_platform_id",
            "idx_skill_resources_platform_review",
            "idx_skill_resources_platform_publication",
            "idx_skill_resource_versions_platform_review",
            "idx_skill_resource_versions_resource_version",
            "idx_project_provisionings_project",
            "idx_nexum_session_bindings_project",
            "idx_delivery_idempotency_round");

    private static final List<String> CONSTRAINTS = List.of(
            "fk_departments_parent",
            "uk_departments_platform_name",
            "fk_platform_users_department",
            "ck_platform_users_status",
            "uk_platform_users_platform_username",
            "uk_roles_platform_code",
            "uk_permissions_platform_code",
            "fk_user_roles_user",
            "fk_user_roles_role",
            "uk_user_roles_platform_user_role",
            "fk_role_permissions_role",
            "fk_role_permissions_permission",
            "uk_role_permissions_platform_role_permission",
            "uk_user_sessions_platform_token",
            "uk_user_sessions_platform_refresh_token",
            "fk_user_sessions_user",
            "uk_session_refresh_tokens_platform_hash",
            "fk_audit_logs_actor",
            "uk_login_captchas_platform_id",
            "uk_model_configurations_platform_model",
            "uk_model_configurations_platform_default_slot",
            "ck_model_configurations_type",
            "ck_model_configurations_context",
            "ck_model_configurations_provider",
            "fk_delivery_rounds_material",
            "ck_delivery_rounds_stage",
            "uk_delivery_materials_platform_workspace",
            "fk_delivery_artifacts_round",
            "fk_delivery_artifacts_previous",
            "fk_delivery_artifacts_reviewer",
            "uk_delivery_artifacts_round_stage_version",
            "ck_delivery_artifacts_stage",
            "ck_delivery_artifacts_status",
            "fk_delivery_executions_round",
            "ck_delivery_executions_kind",
            "ck_delivery_executions_status",
            "fk_projects_text_model",
            "fk_projects_multimodal_model",
            "ck_projects_type",
            "uk_projects_platform_name",
            "fk_workspaces_project",
            "ck_workspaces_type",
            "ck_workspaces_status",
            "uk_workspaces_platform_project_name",
            "fk_workspace_tasks_workspace",
            "ck_workspace_tasks_status",
            "uk_workspace_tasks_key",
            "fk_workspace_snapshots_workspace",
            "uk_workspace_snapshots_name",
            "uk_skill_resources_platform_normalized_name",
            "ck_skill_resources_review_status",
            "ck_skill_resources_publication_status",
            "ck_skill_resources_file_size",
            "ck_skill_resources_version",
            "fk_skill_resource_versions_resource",
            "uk_skill_resource_versions_resource_version",
            "ck_skill_resource_versions_review_status",
            "ck_skill_resource_versions_file_size",
            "ck_skill_resource_versions_version",
            "uk_project_provisionings_idempotency",
            "ck_project_provisionings_status",
            "uk_nexum_session_bindings_workspace",
            "uk_nexum_session_bindings_session",
            "ck_nexum_session_bindings_status",
            "uk_platform_settings_platform",
            "ck_platform_settings_runtime",
            "ck_platform_settings_cpu",
            "ck_platform_settings_memory",
            "ck_platform_settings_storage",
            "fk_delivery_idempotency_round",
            "uk_delivery_idempotency_request");

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        Map<String, Map<Long, UUID>> idMaps = addAndPopulatePrimaryKeys(connection);
        addAndPopulateForeignKeys(connection, idMaps);
        dropLegacyConstraints(connection);
        replaceColumns(connection);
        recreateConstraintsAndIndexes(connection);
    }

    private Map<String, Map<Long, UUID>> addAndPopulatePrimaryKeys(Connection connection)
            throws SQLException {
        Map<String, Map<Long, UUID>> idMaps = new HashMap<>();
        UuidV7Generator generator = new UuidV7Generator(java.time.Clock.systemUTC());
        for (String table : TABLES) {
            execute(connection, "ALTER TABLE " + table + " ADD COLUMN id_v7 UUID");
            Map<Long, UUID> tableIds = new HashMap<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT id FROM " + table + " ORDER BY id");
                 ResultSet rows = query.executeQuery();
                 PreparedStatement update = connection.prepareStatement(
                         "UPDATE " + table + " SET id_v7 = ? WHERE id = ?")) {
                while (rows.next()) {
                    long legacyId = rows.getLong(1);
                    UUID uuid = generator.next();
                    tableIds.put(legacyId, uuid);
                    update.setObject(1, uuid);
                    update.setLong(2, legacyId);
                    update.addBatch();
                }
                update.executeBatch();
            }
            execute(connection, "ALTER TABLE " + table + " ALTER COLUMN id_v7 SET NOT NULL");
            idMaps.put(table, tableIds);
        }
        return idMaps;
    }

    private void addAndPopulateForeignKeys(Connection connection, Map<String, Map<Long, UUID>> idMaps)
            throws SQLException {
        for (Map.Entry<String, List<String>> entry : UUID_REFERENCES.entrySet()) {
            String table = entry.getKey();
            for (String column : entry.getValue()) {
                execute(connection, "ALTER TABLE " + table + " ADD COLUMN " + column + "_v7 UUID");
                String targetTable = targetTable(table, column);
                Map<Long, UUID> targetIds = idMaps.get(targetTable);
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT id, " + column + " FROM " + table + " WHERE " + column + " IS NOT NULL");
                     ResultSet rows = query.executeQuery();
                     PreparedStatement update = connection.prepareStatement(
                             "UPDATE " + table + " SET " + column + "_v7 = ? WHERE id = ?")) {
                    while (rows.next()) {
                        long sourceId = rows.getLong(1);
                        long targetId = rows.getLong(2);
                        UUID targetUuid = targetIds.get(targetId);
                        if (targetUuid == null) {
                            throw new SQLException("Missing UUID mapping for " + table + "." + column
                                    + " legacy id " + targetId);
                        }
                        update.setObject(1, targetUuid);
                        update.setLong(2, sourceId);
                        update.addBatch();
                    }
                    update.executeBatch();
                }
            }
        }
    }

    private String targetTable(String table, String column) {
        return switch (table + "." + column) {
            case "departments.parent_id" -> "departments";
            case "platform_users.department_id" -> "departments";
            case "user_roles.user_id" -> "platform_users";
            case "user_roles.role_id", "role_permissions.role_id" -> "roles";
            case "role_permissions.permission_id" -> "permissions";
            case "user_sessions.user_id", "audit_logs.actor_user_id",
                    "delivery_artifacts.reviewed_by" -> "platform_users";
            case "user_session_refresh_tokens.session_id" -> "user_sessions";
            case "projects.text_model_id", "projects.multimodal_model_id",
                    "nexum_session_bindings.text_model_id", "nexum_session_bindings.multimodal_model_id" ->
                    "model_configurations";
            case "workspaces.project_id", "project_provisionings.project_id",
                    "nexum_session_bindings.project_id" -> "projects";
            case "workspace_tasks.workspace_id", "workspace_snapshots.workspace_id",
                    "project_provisionings.workspace_id", "nexum_session_bindings.workspace_id" -> "workspaces";
            case "skill_resource_versions.skill_resource_id" -> "skill_resources";
            case "delivery_rounds.material_id" -> "delivery_materials";
            case "delivery_artifacts.round_id", "delivery_executions.round_id",
                    "delivery_idempotency_records.round_id" -> "delivery_rounds";
            case "delivery_artifacts.previous_artifact_id" -> "delivery_artifacts";
            default -> throw new IllegalArgumentException("Unsupported UUID reference: " + table + "." + column);
        };
    }

    private void dropLegacyConstraints(Connection connection) throws SQLException {
        for (String index : INDEXES) {
            execute(connection, "DROP INDEX IF EXISTS " + index);
        }
        for (String table : TABLES) {
            execute(connection, "ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + table + "_pkey CASCADE");
        }
        for (String constraint : CONSTRAINTS) {
            for (String table : TABLES) {
                execute(connection, "ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + constraint);
            }
        }
    }

    private void replaceColumns(Connection connection) throws SQLException {
        for (Map.Entry<String, List<String>> entry : UUID_REFERENCES.entrySet()) {
            for (String column : entry.getValue()) {
                String table = entry.getKey();
                execute(connection, "ALTER TABLE " + table + " DROP COLUMN " + column);
                execute(connection, "ALTER TABLE " + table + " RENAME COLUMN " + column + "_v7 TO " + column);
            }
        }
        for (String table : TABLES) {
            execute(connection, "ALTER TABLE " + table + " DROP COLUMN id");
            execute(connection, "ALTER TABLE " + table + " RENAME COLUMN id_v7 TO id");
        }
    }

    private void recreateConstraintsAndIndexes(Connection connection) throws SQLException {
        List<String> sql = List.of(
                "ALTER TABLE departments ADD CONSTRAINT departments_pkey PRIMARY KEY (id)",
                "ALTER TABLE platform_users ADD CONSTRAINT platform_users_pkey PRIMARY KEY (id)",
                "ALTER TABLE roles ADD CONSTRAINT roles_pkey PRIMARY KEY (id)",
                "ALTER TABLE permissions ADD CONSTRAINT permissions_pkey PRIMARY KEY (id)",
                "ALTER TABLE user_roles ADD CONSTRAINT user_roles_pkey PRIMARY KEY (id)",
                "ALTER TABLE role_permissions ADD CONSTRAINT role_permissions_pkey PRIMARY KEY (id)",
                "ALTER TABLE user_sessions ADD CONSTRAINT user_sessions_pkey PRIMARY KEY (id)",
                "ALTER TABLE user_session_refresh_tokens ADD CONSTRAINT user_session_refresh_tokens_pkey PRIMARY KEY (id)",
                "ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (id)",
                "ALTER TABLE login_captchas ADD CONSTRAINT login_captchas_pkey PRIMARY KEY (id)",
                "ALTER TABLE model_configurations ADD CONSTRAINT model_configurations_pkey PRIMARY KEY (id)",
                "ALTER TABLE delivery_materials ADD CONSTRAINT delivery_materials_pkey PRIMARY KEY (id)",
                "ALTER TABLE delivery_rounds ADD CONSTRAINT delivery_rounds_pkey PRIMARY KEY (id)",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT delivery_artifacts_pkey PRIMARY KEY (id)",
                "ALTER TABLE delivery_executions ADD CONSTRAINT delivery_executions_pkey PRIMARY KEY (id)",
                "ALTER TABLE projects ADD CONSTRAINT projects_pkey PRIMARY KEY (id)",
                "ALTER TABLE workspaces ADD CONSTRAINT workspaces_pkey PRIMARY KEY (id)",
                "ALTER TABLE workspace_tasks ADD CONSTRAINT workspace_tasks_pkey PRIMARY KEY (id)",
                "ALTER TABLE workspace_snapshots ADD CONSTRAINT workspace_snapshots_pkey PRIMARY KEY (id)",
                "ALTER TABLE skill_resources ADD CONSTRAINT skill_resources_pkey PRIMARY KEY (id)",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT skill_resource_versions_pkey PRIMARY KEY (id)",
                "ALTER TABLE project_provisionings ADD CONSTRAINT project_provisionings_pkey PRIMARY KEY (id)",
                "ALTER TABLE nexum_session_bindings ADD CONSTRAINT nexum_session_bindings_pkey PRIMARY KEY (id)",
                "ALTER TABLE platform_settings ADD CONSTRAINT platform_settings_pkey PRIMARY KEY (id)",
                "ALTER TABLE delivery_idempotency_records ADD CONSTRAINT delivery_idempotency_records_pkey PRIMARY KEY (id)",
                "ALTER TABLE departments ADD CONSTRAINT fk_departments_parent FOREIGN KEY (parent_id) REFERENCES departments(id)",
                "ALTER TABLE platform_users ADD CONSTRAINT fk_platform_users_department FOREIGN KEY (department_id) REFERENCES departments(id)",
                "ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES platform_users(id)",
                "ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id)",
                "ALTER TABLE role_permissions ADD CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles(id)",
                "ALTER TABLE role_permissions ADD CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions(id)",
                "ALTER TABLE user_sessions ADD CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES platform_users(id)",
                "ALTER TABLE audit_logs ADD CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES platform_users(id) ON DELETE SET NULL",
                "ALTER TABLE delivery_rounds ADD CONSTRAINT fk_delivery_rounds_material FOREIGN KEY (material_id) REFERENCES delivery_materials(id)",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT fk_delivery_artifacts_round FOREIGN KEY (round_id) REFERENCES delivery_rounds(id)",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT fk_delivery_artifacts_previous FOREIGN KEY (previous_artifact_id) REFERENCES delivery_artifacts(id)",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT fk_delivery_artifacts_reviewer FOREIGN KEY (reviewed_by) REFERENCES platform_users(id)",
                "ALTER TABLE delivery_executions ADD CONSTRAINT fk_delivery_executions_round FOREIGN KEY (round_id) REFERENCES delivery_rounds(id)",
                "ALTER TABLE projects ADD CONSTRAINT fk_projects_text_model FOREIGN KEY (text_model_id) REFERENCES model_configurations(id)",
                "ALTER TABLE projects ADD CONSTRAINT fk_projects_multimodal_model FOREIGN KEY (multimodal_model_id) REFERENCES model_configurations(id)",
                "ALTER TABLE workspaces ADD CONSTRAINT fk_workspaces_project FOREIGN KEY (project_id) REFERENCES projects(id)",
                "ALTER TABLE workspace_tasks ADD CONSTRAINT fk_workspace_tasks_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id)",
                "ALTER TABLE workspace_snapshots ADD CONSTRAINT fk_workspace_snapshots_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id)",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT fk_skill_resource_versions_resource FOREIGN KEY (skill_resource_id) REFERENCES skill_resources(id)",
                "ALTER TABLE delivery_idempotency_records ADD CONSTRAINT fk_delivery_idempotency_round FOREIGN KEY (round_id) REFERENCES delivery_rounds(id)",
                "ALTER TABLE platform_users ADD CONSTRAINT ck_platform_users_status CHECK (status IN ('ENABLED', 'DISABLED'))",
                "ALTER TABLE model_configurations ADD CONSTRAINT ck_model_configurations_type CHECK (model_type IN ('TEXT_GENERATION', 'MULTIMODAL'))",
                "ALTER TABLE model_configurations ADD CONSTRAINT ck_model_configurations_context CHECK (context_window > 0)",
                "ALTER TABLE model_configurations ADD CONSTRAINT ck_model_configurations_provider CHECK (provider IN ('COMPANY_GATEWAY', 'PRIVATE_INFERENCE_NODE', 'LOCAL_MODEL_SERVICE', 'OPENAI_COMPATIBLE_GATEWAY'))",
                "ALTER TABLE delivery_rounds ADD CONSTRAINT ck_delivery_rounds_stage CHECK (current_stage IN ('REQUIREMENT', 'PRD', 'OPENSPEC', 'DEVELOPMENT', 'TESTING', 'DEPLOYMENT'))",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT ck_delivery_artifacts_stage CHECK (stage IN ('REQUIREMENT', 'PRD', 'OPENSPEC', 'DEVELOPMENT', 'TESTING', 'DEPLOYMENT'))",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT ck_delivery_artifacts_status CHECK (status IN ('NOT_GENERATED', 'GENERATING', 'PENDING_REVIEW', 'APPROVED', 'REJECTED'))",
                "ALTER TABLE delivery_executions ADD CONSTRAINT ck_delivery_executions_kind CHECK (kind IN ('TEST', 'DEPLOYMENT'))",
                "ALTER TABLE delivery_executions ADD CONSTRAINT ck_delivery_executions_status CHECK (status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED'))",
                "ALTER TABLE projects ADD CONSTRAINT ck_projects_type CHECK (project_type IN ('GIT', 'FOLDER', 'BLANK'))",
                "ALTER TABLE workspaces ADD CONSTRAINT ck_workspaces_type CHECK (workspace_type IN ('GIT', 'FOLDER', 'BLANK'))",
                "ALTER TABLE workspaces ADD CONSTRAINT ck_workspaces_status CHECK (status IN ('READY', 'RUNNING', 'PAUSED'))",
                "ALTER TABLE workspace_tasks ADD CONSTRAINT ck_workspace_tasks_status CHECK (status IN ('QUEUED', 'PROCESSING', 'COMPLETED', 'FAILED', 'CANCELLED'))",
                "ALTER TABLE skill_resources ADD CONSTRAINT ck_skill_resources_review_status CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED'))",
                "ALTER TABLE skill_resources ADD CONSTRAINT ck_skill_resources_publication_status CHECK (publication_status IN ('OFFLINE', 'PUBLIC'))",
                "ALTER TABLE skill_resources ADD CONSTRAINT ck_skill_resources_file_size CHECK (file_size >= 0)",
                "ALTER TABLE skill_resources ADD CONSTRAINT ck_skill_resources_version CHECK (resource_version > 0 AND lock_version >= 0)",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT ck_skill_resource_versions_review_status CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED'))",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT ck_skill_resource_versions_file_size CHECK (file_size >= 0)",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT ck_skill_resource_versions_version CHECK (version > 0 AND lock_version >= 0)",
                "ALTER TABLE project_provisionings ADD CONSTRAINT ck_project_provisionings_status CHECK (status IN ('SUBMITTED', 'VALIDATING', 'PROJECT_CREATED', 'WORKSPACE_CREATED', 'REFERENCES_READY', 'SOURCE_READY', 'SESSION_BOUND', 'READY', 'FAILED'))",
                "ALTER TABLE nexum_session_bindings ADD CONSTRAINT ck_nexum_session_bindings_status CHECK (status IN ('ACTIVE', 'BROKEN', 'ARCHIVED'))",
                "ALTER TABLE platform_settings ADD CONSTRAINT ck_platform_settings_runtime CHECK (runtime IN ('docker', 'podman', 'host'))",
                "ALTER TABLE platform_settings ADD CONSTRAINT ck_platform_settings_cpu CHECK (cpu_quota BETWEEN 1 AND 256)",
                "ALTER TABLE platform_settings ADD CONSTRAINT ck_platform_settings_memory CHECK (memory_quota BETWEEN 1 AND 1024)",
                "ALTER TABLE platform_settings ADD CONSTRAINT ck_platform_settings_storage CHECK (storage_quota BETWEEN 1 AND 10000)",
                "ALTER TABLE departments ADD CONSTRAINT uk_departments_platform_name UNIQUE(platform_id, name)",
                "ALTER TABLE platform_users ADD CONSTRAINT uk_platform_users_platform_username UNIQUE(platform_id, username)",
                "ALTER TABLE roles ADD CONSTRAINT uk_roles_platform_code UNIQUE(platform_id, code)",
                "ALTER TABLE permissions ADD CONSTRAINT uk_permissions_platform_code UNIQUE(platform_id, code)",
                "ALTER TABLE user_roles ADD CONSTRAINT uk_user_roles_platform_user_role UNIQUE(platform_id, user_id, role_id)",
                "ALTER TABLE role_permissions ADD CONSTRAINT uk_role_permissions_platform_role_permission UNIQUE(platform_id, role_id, permission_id)",
                "ALTER TABLE user_sessions ADD CONSTRAINT uk_user_sessions_platform_token UNIQUE(platform_id, token_hash)",
                "ALTER TABLE user_sessions ADD CONSTRAINT uk_user_sessions_platform_refresh_token UNIQUE(platform_id, refresh_token_hash)",
                "ALTER TABLE login_captchas ADD CONSTRAINT uk_login_captchas_platform_id UNIQUE(platform_id, captcha_id)",
                "ALTER TABLE model_configurations ADD CONSTRAINT uk_model_configurations_platform_model UNIQUE(platform_id, model_identifier)",
                "ALTER TABLE model_configurations ADD CONSTRAINT uk_model_configurations_platform_default_slot UNIQUE(platform_id, default_slot)",
                "ALTER TABLE delivery_materials ADD CONSTRAINT uk_delivery_materials_platform_workspace UNIQUE(platform_id, workspace_id)",
                "ALTER TABLE delivery_artifacts ADD CONSTRAINT uk_delivery_artifacts_round_stage_version UNIQUE(round_id, stage, version)",
                "ALTER TABLE projects ADD CONSTRAINT uk_projects_platform_name UNIQUE(platform_id, name)",
                "ALTER TABLE workspaces ADD CONSTRAINT uk_workspaces_platform_project_name UNIQUE(platform_id, project_id, name)",
                "ALTER TABLE workspace_tasks ADD CONSTRAINT uk_workspace_tasks_key UNIQUE(platform_id, workspace_id, task_key)",
                "ALTER TABLE workspace_snapshots ADD CONSTRAINT uk_workspace_snapshots_name UNIQUE(platform_id, workspace_id, name)",
                "ALTER TABLE skill_resources ADD CONSTRAINT uk_skill_resources_platform_normalized_name UNIQUE(platform_id, normalized_name)",
                "ALTER TABLE skill_resource_versions ADD CONSTRAINT uk_skill_resource_versions_resource_version UNIQUE(skill_resource_id, version)",
                "ALTER TABLE project_provisionings ADD CONSTRAINT uk_project_provisionings_idempotency UNIQUE(platform_id, idempotency_key)",
                "ALTER TABLE nexum_session_bindings ADD CONSTRAINT uk_nexum_session_bindings_workspace UNIQUE(platform_id, workspace_id)",
                "ALTER TABLE nexum_session_bindings ADD CONSTRAINT uk_nexum_session_bindings_session UNIQUE(platform_id, session_id)",
                "ALTER TABLE platform_settings ADD CONSTRAINT uk_platform_settings_platform UNIQUE(platform_id)",
                "ALTER TABLE delivery_idempotency_records ADD CONSTRAINT uk_delivery_idempotency_request UNIQUE(platform_id, operation, idempotency_key)");
        for (String statement : sql) {
            execute(connection, statement);
        }
        for (String index : INDEXES) {
            String definition = indexDefinition(index);
            if (definition != null) {
                execute(connection, definition);
            }
        }
    }

    private String indexDefinition(String index) {
        return switch (index) {
            case "idx_departments_platform_parent" -> "CREATE INDEX " + index + " ON departments(platform_id, parent_id, sort_order, id)";
            case "idx_platform_users_platform_status" -> "CREATE INDEX " + index + " ON platform_users(platform_id, status, id)";
            case "idx_user_roles_platform_user" -> "CREATE INDEX " + index + " ON user_roles(platform_id, user_id)";
            case "idx_role_permissions_platform_role" -> "CREATE INDEX " + index + " ON role_permissions(platform_id, role_id)";
            case "idx_user_sessions_platform_user" -> "CREATE INDEX " + index + " ON user_sessions(platform_id, user_id, expires_at)";
            case "idx_user_sessions_platform_refresh" -> "CREATE INDEX " + index + " ON user_sessions(platform_id, user_id, refresh_expires_at)";
            case "idx_session_refresh_tokens_session" -> "CREATE INDEX " + index + " ON user_session_refresh_tokens(platform_id, session_id, token_version)";
            case "idx_login_captchas_platform_expiry" -> "CREATE INDEX " + index + " ON login_captchas(platform_id, expires_at)";
            case "idx_audit_logs_platform_created" -> "CREATE INDEX " + index + " ON audit_logs(platform_id, created_at, id)";
            case "idx_model_configurations_platform_filter" -> "CREATE INDEX " + index + " ON model_configurations(platform_id, model_type, enabled, id)";
            case "idx_delivery_rounds_platform_workspace" -> "CREATE INDEX " + index + " ON delivery_rounds(platform_id, workspace_id, id)";
            case "idx_delivery_artifacts_round_stage" -> "CREATE INDEX " + index + " ON delivery_artifacts(round_id, stage, version DESC)";
            case "idx_delivery_executions_round_created" -> "CREATE INDEX " + index + " ON delivery_executions(round_id, created_at, id)";
            case "idx_projects_platform_id" -> "CREATE INDEX " + index + " ON projects(platform_id, id)";
            case "idx_projects_platform_text_model" -> "CREATE INDEX " + index + " ON projects(platform_id, text_model_id)";
            case "idx_projects_platform_multimodal_model" -> "CREATE INDEX " + index + " ON projects(platform_id, multimodal_model_id)";
            case "idx_workspaces_platform_project" -> "CREATE INDEX " + index + " ON workspaces(platform_id, project_id, id)";
            case "idx_workspace_snapshots_workspace" -> "CREATE INDEX " + index + " ON workspace_snapshots(platform_id, workspace_id, id)";
            case "idx_skill_resources_platform_id" -> "CREATE INDEX " + index + " ON skill_resources(platform_id, id)";
            case "idx_skill_resources_platform_review" -> "CREATE INDEX " + index + " ON skill_resources(platform_id, review_status, id)";
            case "idx_skill_resources_platform_publication" -> "CREATE INDEX " + index + " ON skill_resources(platform_id, enabled, publication_status, id)";
            case "idx_skill_resource_versions_platform_review" -> "CREATE INDEX " + index + " ON skill_resource_versions(platform_id, review_status, id)";
            case "idx_skill_resource_versions_resource_version" -> "CREATE INDEX " + index + " ON skill_resource_versions(skill_resource_id, version)";
            case "idx_project_provisionings_project" -> "CREATE INDEX " + index + " ON project_provisionings(platform_id, project_id)";
            case "idx_nexum_session_bindings_project" -> "CREATE INDEX " + index + " ON nexum_session_bindings(platform_id, project_id)";
            case "idx_delivery_idempotency_round" -> "CREATE INDEX " + index + " ON delivery_idempotency_records(platform_id, round_id)";
            default -> null;
        };
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
