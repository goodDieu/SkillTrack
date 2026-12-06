package com.skilltrack.ui;

import com.skilltrack.model.Defi;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/** Table view model of the challenges screen. */
final class ChallengeTableModel extends AbstractTableModel {
  private final String[] columns = {
    Messages.get("challenge.column.title"),
    Messages.get("challenge.column.status"),
    Messages.get("challenge.column.difficulty"),
    Messages.get("challenge.column.category"),
    Messages.get("challenge.column.updated")
  };
  private List<Defi> values = List.of();

  void setValues(List<Defi> newValues) {
    values = List.copyOf(newValues);
    fireTableDataChanged();
  }

  Defi valueAt(int row) {
    return values.get(row);
  }

  @Override
  public int getRowCount() {
    return values.size();
  }

  @Override
  public int getColumnCount() {
    return columns.length;
  }

  @Override
  public String getColumnName(int column) {
    return columns[column];
  }

  @Override
  public Class<?> getColumnClass(int columnIndex) {
    return switch (columnIndex) {
      case 2 -> Integer.class;
      case 4 -> LocalDateTime.class;
      default -> String.class;
    };
  }

  @Override
  public Object getValueAt(int rowIndex, int columnIndex) {
    Defi challenge = values.get(rowIndex);
    return switch (columnIndex) {
      case 0 -> challenge.titre();
      case 1 -> ChallengeTexts.status(challenge.statut());
      case 2 -> challenge.difficulte();
      case 3 -> challenge.categorie();
      default -> challenge.dateMaj();
    };
  }
}
