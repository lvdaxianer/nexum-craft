ALTER TABLE article_shares
    ADD COLUMN file_name VARCHAR(255);
ALTER TABLE article_shares
    ADD COLUMN content_type VARCHAR(255);
ALTER TABLE article_shares
    ADD COLUMN preview_kind VARCHAR(32);
ALTER TABLE article_shares
    ADD COLUMN content_encoding VARCHAR(16);
ALTER TABLE article_shares
    ADD COLUMN file_size BIGINT;

UPDATE article_shares
SET file_name = regexp_replace(source_path, '^.*/', ''),
    content_type = 'text/markdown',
    preview_kind = 'MARKDOWN',
    content_encoding = 'UTF8',
    file_size = octet_length(content_snapshot)
WHERE file_name IS NULL;

ALTER TABLE article_shares
    ALTER COLUMN file_name SET NOT NULL;
ALTER TABLE article_shares
    ALTER COLUMN content_type SET NOT NULL;
ALTER TABLE article_shares
    ALTER COLUMN preview_kind SET NOT NULL;
ALTER TABLE article_shares
    ALTER COLUMN content_encoding SET NOT NULL;
ALTER TABLE article_shares
    ALTER COLUMN file_size SET NOT NULL;
