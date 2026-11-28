package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.skilltrack.dao.UtilisateurDao;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UtilisateurServiceTest {
  @Test
  void requiresOnboardingForDefaultProfile() {
    UtilisateurDao dao = mock(UtilisateurDao.class);
    Utilisateur defaultProfile =
        new Utilisateur(1, "Utilisateur local", "", "", LocalDateTime.now(), "{}");
    when(dao.findActive()).thenReturn(Optional.of(defaultProfile));

    assertThat(new UtilisateurService(dao).requiresOnboarding()).isTrue();
  }

  @Test
  void savesTrimmedValidProfile() {
    UtilisateurDao dao = mock(UtilisateurDao.class);
    Utilisateur saved =
        new Utilisateur(1, "Ada", "ada@example.com", "Architecte", LocalDateTime.now(), "{}");
    when(dao.findActive()).thenReturn(Optional.empty());
    when(dao.save(org.mockito.ArgumentMatchers.any(Utilisateur.class))).thenReturn(saved);

    Utilisateur result =
        new UtilisateurService(dao).save(" Ada ", " ada@example.com ", " Architecte ");

    assertThat(result.nom()).isEqualTo("Ada");
    verify(dao).save(org.mockito.ArgumentMatchers.any(Utilisateur.class));
  }

  @Test
  void rejectsInvalidEmail() {
    UtilisateurDao dao = mock(UtilisateurDao.class);
    UtilisateurService service = new UtilisateurService(dao);

    assertThatThrownBy(() -> service.save("Ada", "not-an-email", ""))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("invalide");
  }
}
