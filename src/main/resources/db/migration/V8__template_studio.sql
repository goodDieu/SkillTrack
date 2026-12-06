CREATE TABLE IF NOT EXISTS template_settings (
    user_id INTEGER PRIMARY KEY,
    template_id TEXT NOT NULL DEFAULT 'PAPER_CUTOUT',
    headline TEXT,
    tagline TEXT,
    motion_enabled INTEGER NOT NULL DEFAULT 1,
    show_kpis INTEGER NOT NULL DEFAULT 1,
    show_weekly_chart INTEGER NOT NULL DEFAULT 1,
    show_challenges INTEGER NOT NULL DEFAULT 1,
    show_objectives INTEGER NOT NULL DEFAULT 1,
    show_skills INTEGER NOT NULL DEFAULT 1,
    show_methods INTEGER NOT NULL DEFAULT 1,
    date_maj TEXT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES utilisateur(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS template_asset (
    user_id INTEGER NOT NULL,
    slot TEXT NOT NULL CHECK (slot IN ('HERO_BANNER', 'PROFILE_AVATAR', 'CARD_TEXTURE')),
    mime_type TEXT NOT NULL,
    image_data BLOB NOT NULL,
    date_maj TEXT NOT NULL,
    PRIMARY KEY (user_id, slot),
    FOREIGN KEY (user_id) REFERENCES utilisateur(id) ON DELETE CASCADE
);
