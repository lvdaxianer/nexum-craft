ALTER TABLE nexum_session_bindings
    ADD COLUMN personal_skill_fingerprint VARCHAR(128);

ALTER TABLE nexum_session_bindings
    ADD COLUMN personal_skill_names TEXT NOT NULL DEFAULT '';
