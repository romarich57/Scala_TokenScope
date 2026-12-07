-- Each user switches telemetry reception on for their own account. No row means "off": a new
-- account receives nothing until its owner enables it in Settings.
CREATE TABLE telemetry_settings (
    user_id UUID CONSTRAINT telemetry_settings_pkey PRIMARY KEY
        CONSTRAINT telemetry_settings_user_fk REFERENCES users (id) ON DELETE CASCADE,
    enabled BOOLEAN NOT NULL
);
