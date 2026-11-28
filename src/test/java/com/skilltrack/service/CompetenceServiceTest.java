package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.skilltrack.dao.CompetenceDao;
import com.skilltrack.model.Competence;
import com.skilltrack.util.ValidationException;
import org.junit.jupiter.api.Test;

class CompetenceServiceTest {
  @Test
  void rejectsLevelsOutsideTheSupportedRange() {
    CompetenceService service = new CompetenceService(mock(CompetenceDao.class));
    Competence invalid = new Competence(0, "Java", 0, 3, "Technique");

    assertThatThrownBy(() -> service.create(invalid))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("niveau actuel");
  }
}
