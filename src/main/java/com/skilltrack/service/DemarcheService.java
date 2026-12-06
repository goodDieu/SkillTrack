package com.skilltrack.service;

import com.skilltrack.dao.DemarcheDao;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class DemarcheService {
  public static final int MAX_DESCRIPTION_LENGTH = 10_000;
  private final DemarcheDao dao;

  public DemarcheService(DemarcheDao dao) {
    this.dao = dao;
  }

  public Demarche create(long userId, Demarche demarche) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
    if (demarche.defiId() <= 0) throw new ValidationException("validation.challenge.invalid");
    if (demarche.description() == null || demarche.description().isBlank())
      throw new ValidationException("validation.step.description.required");
    if (demarche.description().length() > MAX_DESCRIPTION_LENGTH)
      throw new ValidationException("validation.description.max10000");
    if (demarche.resultat() == null)
      throw new ValidationException("validation.step.result.required");
    if (demarche.date() == null) throw new ValidationException("validation.date.required");
    if (demarche.tempsPasseMin() != null && demarche.tempsPasseMin() < 0)
      throw new ValidationException("validation.step.time.negative");
    return dao.create(userId, demarche);
  }

  public List<Demarche> findByDefiId(long userId, long defiId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
    return dao.findByDefiId(userId, defiId);
  }

  public List<Demarche> findByUserInRange(
      long userId, LocalDate fromInclusive, LocalDate toInclusive) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
    if (fromInclusive == null || toInclusive == null || toInclusive.isBefore(fromInclusive)) {
      throw new ValidationException("validation.dateRange.invalid");
    }
    return dao.findByUserInRange(userId, fromInclusive, toInclusive);
  }

  public Map<Long, Integer> sumMinutesByDefi(long userId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
    return dao.sumMinutesByDefi(userId);
  }

  public boolean hasSuccessfulStep(long userId, long defiId) {
    return findByDefiId(userId, defiId).stream()
        .anyMatch(step -> step.resultat() == DemarcheResultat.SUCCÈS);
  }
}
