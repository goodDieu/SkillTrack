package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.skilltrack.dao.DefiDao;
import com.skilltrack.model.Defi;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DefiServiceTest {
  @Test
  void cannotResolveChallengeWithoutSuccessfulDemarche() {
    DefiDao dao = mock(DefiDao.class);
    Defi defi = Defi.builder().id(1).userId(1).titre("Test").description("").difficulte(1).build();
    when(dao.findById(1L, 1L)).thenReturn(Optional.of(defi));
    when(dao.hasSuccessfulDemarche(1L, 1L)).thenReturn(false);
    DefiService service = new DefiService(dao);
    assertThatThrownBy(() -> service.resolve(1, 1))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("démarche réussie");
  }

  @Test
  void requiresAbandonMotif() {
    DefiDao dao = mock(DefiDao.class);
    DefiService service = new DefiService(dao);
    assertThatThrownBy(() -> service.abandon(1, 1, "")).isInstanceOf(ValidationException.class);
  }

  @Test
  void rejectsTitlesLongerThanTheServiceLimit() {
    DefiDao dao = mock(DefiDao.class);
    DefiService service = new DefiService(dao);
    Defi defi =
        Defi.builder()
            .userId(1)
            .titre("x".repeat(DefiService.MAX_TITLE_LENGTH + 1))
            .difficulte(1)
            .build();

    assertThatThrownBy(() -> service.create(defi))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("300 caractères");
  }

  @Test
  void rejectsDifficultyOutsideTheSupportedRange() {
    DefiDao dao = mock(DefiDao.class);
    DefiService service = new DefiService(dao);
    Defi defi =
        new Defi(
            0,
            1,
            Optional.empty(),
            "Test",
            "",
            "",
            "",
            com.skilltrack.model.DefiStatut.OUVERT,
            6,
            LocalDateTime.now(),
            Optional.empty(),
            LocalDateTime.now());

    assertThatThrownBy(() -> service.create(defi))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("1 et 5");
  }

  @Test
  void rejectsOverlongAbandonReason() {
    DefiDao dao = mock(DefiDao.class);
    DefiService service = new DefiService(dao);

    assertThatThrownBy(
            () -> service.abandon(1, 1, "x".repeat(DefiService.MAX_ABANDON_REASON_LENGTH + 1)))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("500 caractères");
  }
}
