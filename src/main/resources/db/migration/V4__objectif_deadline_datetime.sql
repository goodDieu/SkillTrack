UPDATE objectif
SET date_cible = date_cible || 'T09:00:00'
WHERE date_cible IS NOT NULL
  AND instr(date_cible, 'T') = 0;
