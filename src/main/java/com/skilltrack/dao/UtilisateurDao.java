package com.skilltrack.dao;

import com.skilltrack.model.Utilisateur;
import java.util.Optional;

/** Persistence contract for the single local profile. */
public interface UtilisateurDao {
  Optional<Utilisateur> findActive();

  Utilisateur save(Utilisateur utilisateur);
}
