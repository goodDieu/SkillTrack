package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.skilltrack.dao.ObjectifDao;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ObjectifServiceTest {
  private final ObjectifService service = new ObjectifService(mock(ObjectifDao.class));

  @Test
  void rejectsOverlongTitleAndDescription() {
    assertThatThrownBy(() -> service.create(objectif("x".repeat(301), "", 3)))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("300 caractères");
    assertThatThrownBy(() -> service.create(objectif("Objectif", "x".repeat(10_001), 3)))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("10 000 caractères");
  }

  @Test
  void rejectsPriorityOutsideTheSupportedRange() {
    assertThatThrownBy(() -> service.create(objectif("Objectif", "", 0)))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("1 et 5");
  }

  private Objectif objectif(String title, String description, int priority) {
    LocalDate today = LocalDate.now();
    return new Objectif(
        0,
        1,
        title,
        description,
        ObjectifType.COURT_TERME,
        today,
        today.atStartOfDay().plusDays(1),
        ObjectifStatut.PLANIFIÉ,
        priority,
        null,
        LocalDateTime.now(),
        LocalDateTime.now());
  }
}
