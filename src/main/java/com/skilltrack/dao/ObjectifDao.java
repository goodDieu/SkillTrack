package com.skilltrack.dao;

import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ObjectifDao {
  Objectif create(Objectif objectif);

  List<Objectif> findAllForUser(long userId);

  Objectif update(Objectif objectif);

  boolean delete(long userId, long id);

  List<Jalon> findMilestones(long userId, long objectifId);

  Map<Long, List<Jalon>> findMilestonesForUser(long userId);

  Jalon addMilestone(long userId, long objectifId, String label);

  Jalon setMilestoneDone(long userId, long milestoneId, boolean done);

  boolean deleteMilestone(long userId, long milestoneId);

  Optional<Jalon> findMilestone(long userId, long milestoneId);

  /**
   * Renames a milestone and, when it is done, moves its completion date. {@code doneDate} is
   * ignored for a milestone that is not done.
   */
  Jalon updateMilestone(long userId, long milestoneId, String label, LocalDate doneDate);

  /** True when the objective backs a programme, whose days are its milestones. */
  boolean isProgrammeObjective(long userId, long objectifId);

  List<Long> findCompetenceIds(long userId, long objectifId);

  void replaceCompetences(long userId, long objectifId, List<Long> competenceIds);
}
