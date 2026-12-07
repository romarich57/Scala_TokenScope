-- V3 made the project slug unique per user but kept the local path unique for the whole table.
-- Two users importing the same working directory must each get their own project, as in memory
-- mode: without this, the second import could never insert its project nor find one of its own.
ALTER TABLE projects DROP CONSTRAINT projects_local_path_key;
ALTER TABLE projects ADD CONSTRAINT projects_user_id_local_path_key UNIQUE (user_id, local_path);

-- A consumption may only reference a project of its own user. The composite foreign key enforces
-- it atomically in the database, like the memory store does in the same transition as the insert.
ALTER TABLE projects ADD CONSTRAINT projects_id_user_id_key UNIQUE (id, user_id);
ALTER TABLE ai_requests
    ADD CONSTRAINT ai_requests_project_owner_fk FOREIGN KEY (project_id, user_id)
    REFERENCES projects (id, user_id) ON DELETE RESTRICT;
