ALTER TABLE model_configurations
    ADD COLUMN max_output_tokens INTEGER;

UPDATE model_configurations
SET max_output_tokens = CASE
    WHEN context_window < 65536 THEN context_window
    ELSE 65536
END
WHERE max_output_tokens IS NULL;

ALTER TABLE model_configurations
    ALTER COLUMN max_output_tokens SET NOT NULL;

ALTER TABLE model_configurations
    ADD CONSTRAINT ck_model_configurations_max_output
    CHECK (max_output_tokens > 0 AND max_output_tokens <= context_window);
