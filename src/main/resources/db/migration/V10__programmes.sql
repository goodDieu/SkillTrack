-- Sprint 3a: guided programmes (reading plans first; language and finance follow).
-- A programme is backed by an objectif whose daily milestones (jalon rows) carry the
-- "day done" state, so no second progress system exists. Accumulated time lives here.
CREATE TABLE programme (
    id INTEGER PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
    objectif_id INTEGER NOT NULL UNIQUE REFERENCES objectif(id) ON DELETE RESTRICT,
    type TEXT NOT NULL CHECK (type IN ('LECTURE','LANGUE','FINANCE')),
    pack_id TEXT NOT NULL,
    date_debut TEXT NOT NULL,
    duree_jours INTEGER NOT NULL CHECK (duree_jours BETWEEN 1 AND 366),
    date_maj TEXT NOT NULL
);

CREATE TABLE programme_session (
    id INTEGER PRIMARY KEY,
    programme_id INTEGER NOT NULL REFERENCES programme(id) ON DELETE RESTRICT,
    jour INTEGER NOT NULL CHECK (jour >= 1),
    date TEXT NOT NULL,
    minutes INTEGER NOT NULL CHECK (minutes BETWEEN 1 AND 1440),
    note TEXT
);

CREATE INDEX idx_programme_user ON programme(user_id);
CREATE INDEX idx_programme_session_programme_jour ON programme_session(programme_id, jour);
