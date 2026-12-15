ALTER TABLE departments ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE departments ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE departments ADD COLUMN deleted_by UUID;
ALTER TABLE departments DROP CONSTRAINT uk_departments_platform_name;
CREATE UNIQUE INDEX uk_departments_platform_name
    ON departments (platform_id, name) WHERE deleted = FALSE;

ALTER TABLE roles ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE roles ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE roles ADD COLUMN deleted_by UUID;
ALTER TABLE roles DROP CONSTRAINT uk_roles_platform_code;
CREATE UNIQUE INDEX uk_roles_platform_code
    ON roles (platform_id, code) WHERE deleted = FALSE;
