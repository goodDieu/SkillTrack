ALTER TABLE utilisateur ADD COLUMN mot_de_passe_hash TEXT;
ALTER TABLE utilisateur ADD COLUMN mot_de_passe_sel TEXT;
ALTER TABLE utilisateur ADD COLUMN mot_de_passe_iterations INTEGER;
ALTER TABLE utilisateur ADD COLUMN compte_verrouille_jusqua TEXT;
ALTER TABLE utilisateur ADD COLUMN derniere_connexion TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS idx_utilisateur_email ON utilisateur(email)
WHERE email IS NOT NULL AND email <> '';
