CREATE TABLE users (
    id UUID PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    telemetry_token VARCHAR(128) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Utilisateur système par défaut pour rattacher d'éventuelles données existantes (ex. DEMO)
INSERT INTO users (id, username, password, telemetry_token)
VALUES ('00000000-0000-0000-0000-000000000001', 'system', 'system', 'tok_system_default')
ON CONFLICT DO NOTHING;

ALTER TABLE projects
    ADD COLUMN user_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'
    REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE ai_requests
    ADD COLUMN user_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'
    REFERENCES users(id) ON DELETE CASCADE;

-- Retrait des valeurs par défaut après migration des lignes existantes
ALTER TABLE projects ALTER COLUMN user_id DROP DEFAULT;
ALTER TABLE ai_requests ALTER COLUMN user_id DROP DEFAULT;

-- Si l'unicité du slug projet était globale en V1, la rendre par utilisateur :
ALTER TABLE projects DROP CONSTRAINT IF EXISTS projects_slug_key;
ALTER TABLE projects ADD CONSTRAINT projects_user_id_slug_key UNIQUE (user_id, slug);

CREATE INDEX idx_projects_user_id ON projects(user_id);
CREATE INDEX idx_ai_requests_user_id ON ai_requests(user_id);