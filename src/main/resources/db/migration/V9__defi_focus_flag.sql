ALTER TABLE defi ADD COLUMN prioritaire INTEGER NOT NULL DEFAULT 0 CHECK (prioritaire IN (0, 1));
CREATE INDEX IF NOT EXISTS idx_defi_user_prioritaire ON defi(user_id, prioritaire);
