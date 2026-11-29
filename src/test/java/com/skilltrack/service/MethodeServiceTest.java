package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.skilltrack.dao.MethodeDao;
import com.skilltrack.model.Methode;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MethodeServiceTest {
  @Test
  void rejectsInvalidUserIdOnFindAll() {
    MethodeService service = new MethodeService(mock(MethodeDao.class));

    assertThatThrownBy(() -> service.findAll(0)).isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.findAll(-5)).isInstanceOf(ValidationException.class);
  }

  @Test
  void trimsFieldsBeforeEnforcingLengthLimits() {
    MethodeDao dao = mock(MethodeDao.class);
    when(dao.create(eq(1L), any())).thenAnswer(invocation -> invocation.getArgument(1));
    MethodeService service = new MethodeService(dao);
    LocalDateTime now = LocalDateTime.now();
    Methode padded =
        new Methode(
            0,
            3,
            Optional.empty(),
            "  " + "a".repeat(200) + "  ",
            "  " + "b".repeat(10_000) + "  ",
            "  code  ",
            "  source  ",
            true,
            now,
            now);

    Methode saved = service.create(1L, padded);

    assertThat(saved.nom()).hasSize(200);
    assertThat(saved.description()).hasSize(10_000);
    assertThat(saved.snippet()).isEqualTo("code");
    assertThat(saved.sources()).isEqualTo("source");
  }

  @Test
  void rejectsOverlongTrimmedDescription() {
    MethodeService service = new MethodeService(mock(MethodeDao.class));
    LocalDateTime now = LocalDateTime.now();
    Methode invalid =
        new Methode(
            0,
            3,
            Optional.empty(),
            "Méthode",
            "x".repeat(10_001),
            "",
            "",
            false,
            now,
            now);

    assertThatThrownBy(() -> service.create(1L, invalid))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("10 000");
  }
}
