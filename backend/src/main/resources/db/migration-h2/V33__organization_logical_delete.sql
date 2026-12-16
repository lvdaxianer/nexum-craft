ALTER TABLE departments ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE departments ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE departments ADD COLUMN deleted_by UUID;
ALTER TABLE departments DROP CONSTRAINT uk_departments_platform_name;
ALTER TABLE departments ADD COLUMN active_name VARCHAR(128)
    AS (CASE WHEN deleted = FALSE THEN name ELSE NULL END);
CREATE UNIQUE INDEX uk_departments_platform_name
    ON departments (platform_id, active_name);

ALTER TABLE roles ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE roles ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE roles ADD COLUMN deleted_by UUID;
ALTER TABLE roles DROP CONSTRAINT uk_roles_platform_code;
ALTER TABLE roles ADD COLUMN active_code VARCHAR(128)
    AS (CASE WHEN deleted = FALSE THEN code ELSE NULL END);
CREATE UNIQUE INDEX uk_roles_platform_code
    ON roles (platform_id, active_code);
