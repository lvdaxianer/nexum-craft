ALTER TABLE project_materials ADD COLUMN original_filename VARCHAR(255);
ALTER TABLE project_materials ADD COLUMN content_type VARCHAR(128);
ALTER TABLE project_materials ADD COLUMN file_size BIGINT;
ALTER TABLE project_materials ADD COLUMN binary_content VARBINARY;
