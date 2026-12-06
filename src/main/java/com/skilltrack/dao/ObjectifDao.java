package com.skilltrack.dao;

import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import java.util.List;
import java.util.Map;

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

  List<Long> findCompetenceIds(long userId, long objectifId);

  void replaceCompetences(long userId, long objectifId, List<Long> competenceIds);
}
