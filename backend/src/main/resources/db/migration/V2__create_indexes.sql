-- Date ranges, project and model filters compose with the common chronological order.
CREATE INDEX ai_requests_occurred_at_idx ON ai_requests (occurred_at);
CREATE INDEX ai_requests_project_occurred_at_idx ON ai_requests (project_id, occurred_at);
CREATE INDEX ai_requests_model_occurred_at_idx ON ai_requests (model_id, occurred_at);
CREATE INDEX models_provider_idx ON models (provider_id);
