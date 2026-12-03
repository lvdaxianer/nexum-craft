ALTER TABLE model_configurations
    ADD COLUMN access_url VARCHAR(512) NOT NULL DEFAULT '';

ALTER TABLE model_configurations
    ADD COLUMN api_key_ciphertext TEXT;

ALTER TABLE model_configurations
    ADD COLUMN probe_status VARCHAR(32);

ALTER TABLE model_configurations
    ADD COLUMN probe_latency_ms BIGINT;

ALTER TABLE model_configurations
    ADD COLUMN probe_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE model_configurations
    ADD COLUMN probe_message VARCHAR(500);

ALTER TABLE model_configurations
    ADD COLUMN probed_capabilities_json TEXT;
