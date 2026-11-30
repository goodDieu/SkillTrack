package com.skilltrack.dao;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** DAO contract for learning challenges. */
public interface DefiDao {
  Defi create(Defi entity);

  Optional<Defi> findById(long userId, long id);

  List<Defi> findAllForUser(long userId);

  Defi update(Defi entity);

  boolean delete(long userId, long id);

  List<Defi> search(
      long userId,
      DefiStatut statut,
      String tag,
      Long objectifId,
      java.time.LocalDate from,
      java.time.LocalDate to,
      Integer difficulty);

  boolean hasSuccessfulDemarche(long userId, long defiId);

  Set<Long> findFocusedIds(long userId);

  int countActiveFocused(long userId);

  void setFocused(long userId, long defiId, boolean focused);
}
