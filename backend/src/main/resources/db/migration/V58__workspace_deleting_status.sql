ALTER TABLE workspaces DROP CONSTRAINT ck_workspaces_status;

ALTER TABLE workspaces ADD CONSTRAINT ck_workspaces_status
    CHECK (status IN ('READY', 'RUNNING', 'PAUSED', 'RECOVERING', 'DELETING'));
