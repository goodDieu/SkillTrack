package com.skilltrack.service;

import com.skilltrack.dao.UtilisateurDao;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.util.ValidationException;
import java.util.Optional;
import java.util.regex.Pattern;

/** Business rules for the single local profile. */
public final class UtilisateurService {
  private static final Pattern EMAIL =
      Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
  private final UtilisateurDao dao;

  public UtilisateurService(UtilisateurDao dao) {
    this.dao = dao;
  }

  public Optional<Utilisateur> findActive() {
    return dao.findActive();
  }

  public boolean requiresOnboarding() {
    Optional<Utilisateur> active = findActive();
    return active.isEmpty()
        || active.get().nom().isBlank()
        || "Utilisateur local".equalsIgnoreCase(active.get().nom().trim());
  }

  public Utilisateur save(String nom, String email, String objectifCarriere) {
    if (nom == null || nom.isBlank()) {
      throw new ValidationException("Le nom est obligatoire");
    }
    if (nom.trim().length() > 100) {
      throw new ValidationException("Le nom ne doit pas dépasser 100 caractères");
    }
    if (email != null && !email.isBlank() && !EMAIL.matcher(email.trim()).matches()) {
      throw new ValidationException("Adresse électronique invalide");
    }
    if (objectifCarriere != null && objectifCarriere.length() > 10_000) {
      throw new ValidationException("Objectif professionnel trop long");
    }

    Optional<Utilisateur> active = findActive();
    Utilisateur utilisateur =
        new Utilisateur(
            active.map(Utilisateur::id).orElse(0L),
            nom.trim(),
            email == null ? "" : email.trim(),
            objectifCarriere == null ? "" : objectifCarriere.trim(),
            active.map(Utilisateur::dateCreation).orElse(java.time.LocalDateTime.now()),
            active.map(Utilisateur::preferencesJson).orElse("{}"));
    return dao.save(utilisateur);
  }
}
