-- Registre des notifications automatiques deja emises (rappels d'echeance, recap hebdomadaire).
-- Une notification generee n'est creee, et envoyee sur les canaux externes, qu'une seule fois
-- par profil et par reference, meme si l'utilisateur la supprime ensuite.
CREATE TABLE notification_emise (
 user_id INTEGER NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
 type TEXT NOT NULL,
 ref_type TEXT NOT NULL,
 ref_id INTEGER NOT NULL,
 date_emission TEXT NOT NULL,
 PRIMARY KEY (user_id, type, ref_type, ref_id)
);

-- Rappels d'echeance en double : la ligne la plus ancienne est conservee ; elle reste non lue
-- si l'un des doublons ne l'etait pas encore.
UPDATE notification
SET lu = 0
WHERE lu = 1
  AND id IN (
    SELECT MIN(id) FROM notification
    WHERE type = 'ECHEANCE_OBJECTIF' AND ref_type = 'OBJECTIF' AND ref_id IS NOT NULL
    GROUP BY user_id, ref_id
    HAVING MIN(lu) = 0
  );

DELETE FROM notification
WHERE type = 'ECHEANCE_OBJECTIF' AND ref_type = 'OBJECTIF' AND ref_id IS NOT NULL
  AND id NOT IN (
    SELECT MIN(id) FROM notification
    WHERE type = 'ECHEANCE_OBJECTIF' AND ref_type = 'OBJECTIF' AND ref_id IS NOT NULL
    GROUP BY user_id, ref_id
  );

CREATE UNIQUE INDEX idx_notification_deadline_reminder
    ON notification(user_id, ref_id)
    WHERE type = 'ECHEANCE_OBJECTIF' AND ref_type = 'OBJECTIF';

-- Les notifications deja presentes comptent comme emises.
INSERT OR IGNORE INTO notification_emise(user_id, type, ref_type, ref_id, date_emission)
SELECT user_id, type, ref_type, ref_id, MIN(date_creation)
FROM notification
WHERE ((type = 'ECHEANCE_OBJECTIF' AND ref_type = 'OBJECTIF')
    OR (type = 'RECAP_HEBDO' AND ref_type = 'SEMAINE'))
  AND ref_id IS NOT NULL
GROUP BY user_id, type, ref_type, ref_id;
