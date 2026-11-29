ALTER TABLE app_auth.users ADD COLUMN IF NOT EXISTS savings_target_percentage NUMERIC(5,2);
