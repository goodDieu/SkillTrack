package com.skilltrack.controller;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.dao.*;
import com.skilltrack.service.CompetenceService;
import com.skilltrack.service.DefiService;
import com.skilltrack.service.DemarcheService;
import com.skilltrack.service.MethodeService;
import com.skilltrack.service.NotificationService;
import com.skilltrack.service.ObjectifService;
import com.skilltrack.service.ProgrammeService;
import com.skilltrack.service.TemplateStudioService;
import java.sql.Connection;

public final class AppController {
  private final DefiService defiService;
  private final DemarcheService demarcheService;
  private final ObjectifService objectifService;
  private final MethodeService methodeService;
  private final CompetenceService competenceService;
  private final NotificationService notificationService;
  private final TemplateStudioService templateStudioService;
  private final ProgrammeService programmeService;

  public AppController(Connection connection) {
    this(connection, null);
  }

  public AppController(ConnectionProvider connectionProvider) {
    this(null, connectionProvider);
  }

  public AppController(Connection connection, ConnectionProvider connectionProvider) {
    DefiDao dao =
        connectionProvider == null
            ? new DefiDaoJdbc(connection)
            : new DefiDaoJdbc(connectionProvider);
    this.defiService = new DefiService(dao);
    this.demarcheService =
        new DemarcheService(
            connectionProvider == null
                ? new DemarcheDaoJdbc(connection)
                : new DemarcheDaoJdbc(connectionProvider));
    this.objectifService =
        new ObjectifService(
            connectionProvider == null
                ? new ObjectifDaoJdbc(connection)
                : new ObjectifDaoJdbc(connectionProvider));
    this.methodeService =
        new MethodeService(
            connectionProvider == null
                ? new MethodeDaoJdbc(connection)
                : new MethodeDaoJdbc(connectionProvider));
    this.competenceService =
        new CompetenceService(
            connectionProvider == null
                ? new CompetenceDaoJdbc(connection)
                : new CompetenceDaoJdbc(connectionProvider));
    this.notificationService =
        new NotificationService(
            connectionProvider == null
                ? new NotificationDaoJdbc(connection)
                : new NotificationDaoJdbc(connectionProvider),
            objectifService,
            defiService);
    this.templateStudioService =
        new TemplateStudioService(
            connectionProvider == null
                ? new TemplateDaoJdbc(connection)
                : new TemplateDaoJdbc(connectionProvider),
            defiService,
            objectifService,
            competenceService,
            methodeService);
    this.programmeService =
        new ProgrammeService(
            connectionProvider == null
                ? new ProgrammeDaoJdbc(connection)
                : new ProgrammeDaoJdbc(connectionProvider),
            objectifService);
  }

  public ProgrammeService programmeService() {
    return programmeService;
  }

  public DefiService defiService() {
    return defiService;
  }

  public DemarcheService demarcheService() {
    return demarcheService;
  }

  public ObjectifService objectifService() {
    return objectifService;
  }

  public MethodeService methodeService() {
    return methodeService;
  }

  public CompetenceService competenceService() {
    return competenceService;
  }

  public NotificationService notificationService() {
    return notificationService;
  }

  public TemplateStudioService templateStudioService() {
    return templateStudioService;
  }
}
