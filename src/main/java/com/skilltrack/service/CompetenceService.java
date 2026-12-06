package com.skilltrack.service;

import com.skilltrack.dao.CompetenceDao;
import com.skilltrack.model.Competence;
import com.skilltrack.util.ValidationException;
import java.util.List;
import java.util.Optional;

public final class CompetenceService {
  private final CompetenceDao dao;

  public CompetenceService(CompetenceDao dao) {
    this.dao = dao;
  }

  public Competence create(Competence competence) {
    validate(competence);
    return dao.create(normalize(competence));
  }

  public List<Competence> findAll() {
    return dao.findAll();
  }

  public Optional<Competence> findById(long id) {
    return dao.findById(id);
  }

  public Competence update(Competence competence) {
    validate(competence);
    return dao.update(normalize(competence));
  }

  public boolean delete(long id) {
    return dao.delete(id);
  }

  private void validate(Competence competence) {
    if (competence == null) throw new ValidationException("validation.skill.required");
    if (competence.nom() == null || competence.nom().isBlank())
      throw new ValidationException("validation.name.required");
    if (competence.nom().trim().length() > 150)
      throw new ValidationException("validation.name.max150");
    if (competence.niveauActuel() < 1 || competence.niveauActuel() > 5)
      throw new ValidationException("validation.skill.current.range");
    if (competence.niveauCible() < 1 || competence.niveauCible() > 5)
      throw new ValidationException("validation.skill.target.range");
  }

  private Competence normalize(Competence competence) {
    return new Competence(
        competence.id(),
        competence.nom().trim(),
        competence.niveauActuel(),
        competence.niveauCible(),
        competence.categorie() == null ? "" : competence.categorie().trim());
  }
}
