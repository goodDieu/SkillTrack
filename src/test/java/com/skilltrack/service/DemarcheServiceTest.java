package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.skilltrack.dao.DemarcheDao;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class DemarcheServiceTest {
  private final DemarcheService service = new DemarcheService(mock(DemarcheDao.class));

  @Test
  void requiresDescriptionAndValidTime() {
    Demarche negativeTime =
        new Demarche(0, 1, "Essai", LocalDateTime.now(), DemarcheResultat.PARTIEL, "", -1);

    assertThatThrownBy(
            () -> new Demarche(0, 1, " ", LocalDateTime.now(), DemarcheResultat.PARTIEL, "", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("description");
    assertThatThrownBy(() -> service.create(1, negativeTime))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("négatif");
  }
}
