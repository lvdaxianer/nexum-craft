-- Keep repository configuration rows from blocking project cleanup in maintenance jobs and tests.
ALTER TABLE project_repositories DROP CONSTRAINT IF EXISTS CONSTRAINT_A5;
ALTER TABLE project_repositories DROP CONSTRAINT IF EXISTS project_repositories_project_id_fkey;
ALTER TABLE project_repositories DROP CONSTRAINT IF EXISTS fk_project_repositories_project;
ALTER TABLE project_repositories
    ADD CONSTRAINT fk_project_repositories_project
    FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE;
