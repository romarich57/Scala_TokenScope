CREATE TABLE telemetry_settings (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    enabled BOOLEAN NOT NULL DEFAULT FALSE
);
INSERT INTO telemetry_settings (id, enabled) VALUES (1, FALSE);
