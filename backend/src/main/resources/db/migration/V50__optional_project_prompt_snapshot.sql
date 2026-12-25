ALTER TABLE project_template_snapshots
    ALTER COLUMN prompt_id DROP NOT NULL;

ALTER TABLE project_template_snapshots
    ALTER COLUMN prompt_version_id DROP NOT NULL;

ALTER TABLE project_template_snapshots
    ALTER COLUMN prompt_content DROP NOT NULL;
