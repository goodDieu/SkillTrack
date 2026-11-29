package com.skilltrack.dao;

import com.skilltrack.model.Demarche;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface DemarcheDao {
  Demarche create(long userId, Demarche demarche);

  List<Demarche> findByDefiId(long userId, long defiId);

  List<Demarche> findByUserInRange(long userId, LocalDate fromInclusive, LocalDate toInclusive);

  Map<Long, Integer> sumMinutesByDefi(long userId);
}
