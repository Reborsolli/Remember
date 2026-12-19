ALTER TABLE emergency_contact_settings
    ADD COLUMN notify_whatsapp BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN notify_email BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN notify_medication_late BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN notify_urgent_events BOOLEAN NOT NULL DEFAULT TRUE;
