ALTER TABLE nexum_session_bindings
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE';

ALTER TABLE nexum_session_bindings
    ADD CONSTRAINT ck_nexum_session_bindings_status
    CHECK (status IN ('ACTIVE', 'BROKEN', 'ARCHIVED'));
