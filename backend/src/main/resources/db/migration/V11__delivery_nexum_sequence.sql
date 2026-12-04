ALTER TABLE delivery_rounds
    ADD COLUMN nexum_last_sequence BIGINT NOT NULL DEFAULT 0;
