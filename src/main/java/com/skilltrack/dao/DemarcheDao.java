package com.skilltrack.dao;

import com.skilltrack.model.Demarche;
import java.util.List;

public interface DemarcheDao {
  Demarche create(long userId, Demarche demarche);

  List<Demarche> findByDefiId(long userId, long defiId);
}
