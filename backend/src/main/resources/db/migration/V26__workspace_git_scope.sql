ALTER TABLE workspace_versions DROP CONSTRAINT ck_workspace_versions_scope;

ALTER TABLE workspace_versions ADD CONSTRAINT ck_workspace_versions_scope
    CHECK (scope_dir IN ('references', 'artifacts', 'git'));

ALTER TABLE workspace_sync_entries DROP CONSTRAINT ck_workspace_sync_entries_scope;

ALTER TABLE workspace_sync_entries ADD CONSTRAINT ck_workspace_sync_entries_scope
    CHECK (scope_dir IN ('references', 'artifacts', 'git'));
