-- Telemetry rows get their own sources, so they stay distinguishable from rows imported from the
-- local session files (CLAUDE_CODE, CODEX): both channels report the same calls.
ALTER TABLE ai_requests DROP CONSTRAINT ai_requests_source_valid;
ALTER TABLE ai_requests ADD CONSTRAINT ai_requests_source_valid CHECK (
    source IN ('MANUAL', 'EXTERNAL', 'DEMO', 'PLAYGROUND', 'CLAUDE_CODE', 'CODEX',
               'CLAUDE_TELEMETRY', 'CODEX_TELEMETRY')
);

-- Rows received before this migration were stored with the import sources. Only those in the
-- default "Telemetry" project are certainly telemetry; rows sent to a chosen project cannot be
-- told apart from imported ones and keep their source.
UPDATE ai_requests
SET source = CASE source WHEN 'CLAUDE_CODE' THEN 'CLAUDE_TELEMETRY' ELSE 'CODEX_TELEMETRY' END
WHERE source IN ('CLAUDE_CODE', 'CODEX')
  AND project_id IN (SELECT id FROM projects WHERE local_path = 'telemetry:default');
