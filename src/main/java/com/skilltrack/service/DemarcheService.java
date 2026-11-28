package com.skilltrack.service;

import com.skilltrack.dao.DemarcheDao;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.util.ValidationException;
import java.util.List;

public final class DemarcheService {
  public static final int MAX_DESCRIPTION_LENGTH = 10_000;
  private final DemarcheDao dao;

  public DemarcheService(DemarcheDao dao) {
    this.dao = dao;
  }

  public Demarche create(long userId, Demarche demarche) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
    if (demarche.defiId() <= 0) throw new ValidationException("Le défi est invalide");
    if (demarche.description() == null || demarche.description().isBlank())
      throw new ValidationException("La description de la démarche est obligatoire");
    if (demarche.description().length() > MAX_DESCRIPTION_LENGTH)
      throw new ValidationException("La description ne doit pas dépasser 10 000 caractères");
    if (demarche.resultat() == null) throw new ValidationException("Le résultat est obligatoire");
    if (demarche.date() == null) throw new ValidationException("La date est obligatoire");
    if (demarche.tempsPasseMin() != null && demarche.tempsPasseMin() < 0)
      throw new ValidationException("Le temps passé ne peut pas être négatif");
    return dao.create(userId, demarche);
  }

  public List<Demarche> findByDefiId(long userId, long defiId) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
    return dao.findByDefiId(userId, defiId);
  }

  public boolean hasSuccessfulStep(long userId, long defiId) {
    return findByDefiId(userId, defiId).stream()
        .anyMatch(step -> step.resultat() == DemarcheResultat.SUCCÈS);
  }
}
