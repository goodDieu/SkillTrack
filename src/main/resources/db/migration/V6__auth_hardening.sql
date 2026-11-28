-- Compteur d'échecs de connexion (verrouillage progressif) et code de récupération à usage unique.
ALTER TABLE utilisateur ADD COLUMN tentatives_echouees INTEGER NOT NULL DEFAULT 0;
ALTER TABLE utilisateur ADD COLUMN code_recuperation_hash TEXT;
ALTER TABLE utilisateur ADD COLUMN code_recuperation_sel TEXT;
