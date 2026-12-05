ALTER TABLE projects ADD COLUMN scenario_key VARCHAR(32);

UPDATE projects SET scenario_key = 'DELIVERY' WHERE scenario_key IS NULL;

ALTER TABLE projects ALTER COLUMN scenario_key SET NOT NULL;

ALTER TABLE projects ADD CONSTRAINT ck_projects_scenario
    CHECK (scenario_key IN ('QA', 'DELIVERY'));
