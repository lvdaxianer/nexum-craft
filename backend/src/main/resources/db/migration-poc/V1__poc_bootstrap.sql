CREATE TABLE IF NOT EXISTS nexum_poc_bootstrap (
    id INTEGER PRIMARY KEY,
    initialized_at TEXT NOT NULL
);

INSERT OR IGNORE INTO nexum_poc_bootstrap (id, initialized_at)
VALUES (1, CURRENT_TIMESTAMP);
