CREATE TABLE password_encryption_nonces (
    nonce_hash VARCHAR(64) PRIMARY KEY,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_password_encryption_nonces_expires_at
    ON password_encryption_nonces (expires_at);
