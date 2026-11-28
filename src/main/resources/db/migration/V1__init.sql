CREATE TABLE utilisateur (
 id INTEGER PRIMARY KEY,
 nom TEXT NOT NULL,
 email TEXT,
 objectif_carriere TEXT,
 date_creation TEXT NOT NULL,
 preferences_json TEXT
);

CREATE TABLE competence (
 id INTEGER PRIMARY KEY,
 nom TEXT NOT NULL UNIQUE,
 niveau_actuel INTEGER NOT NULL CHECK (niveau_actuel BETWEEN 1 AND 5),
 niveau_cible INTEGER NOT NULL CHECK (niveau_cible BETWEEN 1 AND 5),
 categorie TEXT
);

CREATE TABLE objectif (
 id INTEGER PRIMARY KEY,
 user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
 titre TEXT NOT NULL,
 description TEXT,
 type TEXT NOT NULL CHECK (type IN ('COURT_TERME','MOYEN_TERME','LONG_TERME')),
 date_debut TEXT NOT NULL,
 date_cible TEXT NOT NULL,
 statut TEXT NOT NULL CHECK (statut IN ('PLANIFIÉ','EN_COURS','ATTEINT','ABANDONNÉ')),
 priorite INTEGER NOT NULL CHECK (priorite BETWEEN 1 AND 5),
 motif_abandon TEXT,
 date_creation TEXT NOT NULL,
 date_maj TEXT NOT NULL
);

CREATE TABLE jalon (
 id INTEGER PRIMARY KEY,
 objectif_id INTEGER NOT NULL REFERENCES objectif(id) ON DELETE RESTRICT,
 libelle TEXT NOT NULL,
 fait INTEGER NOT NULL DEFAULT 0 CHECK (fait IN (0,1)),
 date_fait TEXT,
 ordre INTEGER NOT NULL
);

CREATE TABLE objectif_competence (
 objectif_id INTEGER NOT NULL REFERENCES objectif(id) ON DELETE RESTRICT,
 competence_id INTEGER NOT NULL REFERENCES competence(id) ON DELETE RESTRICT,
 PRIMARY KEY (objectif_id, competence_id)
);

CREATE TABLE defi (
 id INTEGER PRIMARY KEY,
 user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
 objectif_id INTEGER REFERENCES objectif(id) ON DELETE RESTRICT,
 titre TEXT NOT NULL,
 description TEXT,
 categorie TEXT,
 statut TEXT NOT NULL CHECK (statut IN ('OUVERT','EN_COURS','RÉSOLU','ABANDONNÉ')),
 difficulte INTEGER NOT NULL CHECK (difficulte BETWEEN 1 AND 5),
 date_creation TEXT NOT NULL,
 date_resolution TEXT,
 date_maj TEXT NOT NULL
);

CREATE TABLE demarche (
 id INTEGER PRIMARY KEY,
 defi_id INTEGER NOT NULL REFERENCES defi(id) ON DELETE RESTRICT,
 description TEXT NOT NULL,
 date TEXT NOT NULL,
 resultat TEXT NOT NULL CHECK (resultat IN ('ÉCHEC','PARTIEL','SUCCÈS')),
 notes TEXT,
 temps_passe_min INTEGER
);

CREATE TABLE methode (
 id INTEGER PRIMARY KEY,
 defi_id INTEGER NOT NULL REFERENCES defi(id) ON DELETE RESTRICT,
 demarche_id INTEGER REFERENCES demarche(id) ON DELETE RESTRICT,
 nom TEXT NOT NULL,
 description TEXT,
 snippet TEXT,
 sources TEXT,
 validee INTEGER NOT NULL DEFAULT 0 CHECK (validee IN (0,1)),
 date_creation TEXT NOT NULL,
 date_maj TEXT NOT NULL
);

CREATE TABLE tag (
 id INTEGER PRIMARY KEY,
 libelle TEXT NOT NULL UNIQUE
);

CREATE TABLE defi_tag (
 defi_id INTEGER NOT NULL REFERENCES defi(id) ON DELETE RESTRICT,
 tag_id INTEGER NOT NULL REFERENCES tag(id) ON DELETE RESTRICT,
 PRIMARY KEY (defi_id, tag_id)
);

CREATE TABLE methode_tag (
 methode_id INTEGER NOT NULL REFERENCES methode(id) ON DELETE RESTRICT,
 tag_id INTEGER NOT NULL REFERENCES tag(id) ON DELETE RESTRICT,
 PRIMARY KEY (methode_id, tag_id)
);

CREATE TABLE notification (
 id INTEGER PRIMARY KEY,
 user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
 type TEXT NOT NULL,
 message TEXT NOT NULL,
 date_creation TEXT NOT NULL,
 lu INTEGER NOT NULL DEFAULT 0 CHECK (lu IN (0,1)),
 ref_type TEXT,
 ref_id INTEGER,
 canal TEXT NOT NULL
);

CREATE TABLE parametre (
 cle TEXT PRIMARY KEY,
 valeur TEXT NOT NULL
);

CREATE TABLE activite (
 id INTEGER PRIMARY KEY,
 user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
 type_action TEXT NOT NULL,
 entite TEXT NOT NULL,
 entite_id INTEGER,
 date TEXT NOT NULL,
 details_json TEXT
);

CREATE TABLE corbeille (
 id INTEGER PRIMARY KEY,
 table_source TEXT NOT NULL,
 entite_id INTEGER NOT NULL,
 data_json TEXT NOT NULL,
 date_suppression TEXT NOT NULL
);

CREATE INDEX idx_defi_statut ON defi(statut);
CREATE INDEX idx_defi_objectif ON defi(objectif_id);
CREATE INDEX idx_demarche_defi ON demarche(defi_id);
CREATE INDEX idx_notification_lu ON notification(lu);
CREATE INDEX idx_objectif_statut ON objectif(statut);

INSERT INTO utilisateur(nom, email, objectif_carriere, date_creation, preferences_json)
VALUES ('Utilisateur local', '', 'Développer une trajectoire technique durable', CURRENT_TIMESTAMP, '{}');
