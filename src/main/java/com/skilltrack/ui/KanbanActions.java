package com.skilltrack.ui;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import java.awt.Component;

/** Callbacks from the Kanban board to the challenges screen. */
interface KanbanActions {
  void quickCreate(DefiStatut status, String title);

  void move(Defi defi, DefiStatut target);

  void moveById(long defiId, DefiStatut target);

  void toggleFocus(Defi defi);

  void showDetails(Defi defi);

  void showMenu(Defi defi, Component invoker);
}
