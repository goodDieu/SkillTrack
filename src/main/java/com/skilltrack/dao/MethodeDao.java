package com.skilltrack.dao;

import com.skilltrack.model.Methode;
import java.util.List;
import java.util.Optional;

public interface MethodeDao {
  Methode create(long userId, Methode methode);

  List<Methode> findAllForUser(long userId);

  Optional<Methode> findById(long userId, long id);

  Methode update(long userId, Methode methode);

  boolean delete(long userId, long id);
}
