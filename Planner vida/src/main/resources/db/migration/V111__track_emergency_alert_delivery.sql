ALTER TABLE emergency_alert_log
    DROP CONSTRAINT uq_emergency_alert_log_user_key;

ALTER TABLE emergency_alert_log
    ADD COLUMN channel VARCHAR(16) NOT NULL DEFAULT 'whatsapp',
    ADD COLUMN alert_type VARCHAR(60) NOT NULL DEFAULT 'automatic',
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'sent',
    ADD COLUMN error_message VARCHAR(500);

ALTER TABLE emergency_alert_log
    ADD CONSTRAINT uq_emergency_alert_log_user_key_channel UNIQUE (user_id, alert_key, channel),
    ADD CONSTRAINT ck_emergency_alert_log_channel CHECK (channel IN ('whatsapp', 'email', 'none')),
    ADD CONSTRAINT ck_emergency_alert_log_status CHECK (status IN ('pending', 'sent', 'failed'));
