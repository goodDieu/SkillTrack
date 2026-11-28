package com.skilltrack.model;

import java.time.LocalDateTime;

public record Utilisateur(
    long id,
    String nom,
    String email,
    String objectifCarriere,
    LocalDateTime dateCreation,
    String preferencesJson) {}
