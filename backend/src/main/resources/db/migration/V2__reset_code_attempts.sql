ALTER TABLE password_reset_codes ADD COLUMN attempts INT NOT NULL DEFAULT 0;
