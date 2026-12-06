package com.skilltrack.dao;

import com.skilltrack.model.Objectif;
import com.skilltrack.model.Programme;
import com.skilltrack.model.ProgrammeSession;
import java.util.List;
import java.util.Optional;

public interface ProgrammeDao {
  /**
   * Atomically creates the backing objective, one milestone per label (in order) and the programme.
   * If any step fails nothing is persisted.
   */
  Programme create(Programme programme, Objectif objectif, List<String> milestoneLabels);

  List<Programme> findAllForUser(long userId);

  Optional<Programme> find(long userId, long programmeId);

  Programme update(Programme programme, Objectif objectif, List<String> milestoneLabels);

  /** Deletes the programme, its sessions, and its backing objective with milestones. */
  boolean delete(long userId, long programmeId);

  ProgrammeSession addSession(long userId, long programmeId, ProgrammeSession session);

  List<ProgrammeSession> findSessions(long userId, long programmeId);
}
