package com.skilltrack.dao;

import com.skilltrack.model.Competence;
import java.util.List;
import java.util.Optional;

public interface CompetenceDao {
  Competence create(Competence competence);

  List<Competence> findAll();

  Optional<Competence> findById(long id);

  Competence update(Competence competence);

  boolean delete(long id);
}
