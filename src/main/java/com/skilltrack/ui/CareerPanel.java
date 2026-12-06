package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Competence;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;

public final class CareerPanel extends JPanel {
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final Runnable editProfile;
  private final CompetenceTableModel tableModel = new CompetenceTableModel();
  private final JTable table = new JTable(tableModel);
  private final JTextArea careerGoal = new JTextArea(3, 60);
  private final JPanel goalCard = new JPanel(new BorderLayout(0, 8));
  private JScrollPane tableScroll;

  public CareerPanel(
      AppController controller, UtilisateurService utilisateurService, Runnable editProfile) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    this.editProfile = editProfile;
    setLayout(new BorderLayout(0, 18));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(12, 12));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("career.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
    JLabel subtitle = new JLabel(Messages.get("career.subtitle"));
    subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    headings.add(title);
    headings.add(Box.createVerticalStrut(4));
    headings.add(subtitle);
    JButton editProfileButton = new JButton(Messages.get("career.profile.edit"));
    UiComponents.withIcon(
        editProfileButton, AppIcon.Name.PROFILE, Messages.get("career.profile.edit"));
    editProfileButton.setMargin(new Insets(4, 8, 4, 8));
    editProfileButton.addActionListener(event -> {
      editProfile.run();
      loadCareerGoal();
    });
    header.add(headings, BorderLayout.WEST);
    JPanel profileAction = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    profileAction.setOpaque(false);
    profileAction.add(editProfileButton);
    header.add(profileAction, BorderLayout.EAST);
    add(header, BorderLayout.NORTH);

    goalCard.setBackground(AppThemePalette.currentPalette().surface());
    goalCard.setBorder(
        AppThemePalette.cardBorder(AppThemePalette.currentStyle(), false, 16, 18, 16, 18));
    JLabel goalHeading = new JLabel(Messages.get("career.goal"));
    goalHeading.setFont(goalHeading.getFont().deriveFont(Font.BOLD, 15f));
    careerGoal.setEditable(false);
    careerGoal.setLineWrap(true);
    careerGoal.setWrapStyleWord(true);
    careerGoal.setFocusable(false);
    careerGoal.setOpaque(false);
    careerGoal.setBorder(BorderFactory.createEmptyBorder());
    careerGoal.setForeground(UIManager.getColor("Label.disabledForeground"));
    goalCard.add(goalHeading, BorderLayout.NORTH);
    goalCard.add(careerGoal, BorderLayout.CENTER);

    JPanel skillsHeading = new JPanel(new BorderLayout());
    skillsHeading.setOpaque(false);
    JLabel skillsTitle = new JLabel(Messages.get("career.skills"));
    skillsTitle.setFont(skillsTitle.getFont().deriveFont(Font.BOLD, 19f));
    JButton create = new JButton(Messages.get("career.skill.add"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("career.skill.add"));
    create.addActionListener(event -> editCompetence(null));
    skillsHeading.add(skillsTitle, BorderLayout.WEST);
    skillsHeading.add(create, BorderLayout.EAST);

    table.setRowHeight(46);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getTableHeader().setReorderingAllowed(false);
    table.setAutoCreateRowSorter(true);
    tableScroll = new JScrollPane(table);
    tableScroll.setBorder(AppThemePalette.scrollPaneBorder(AppThemePalette.currentStyle()));

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    actions.setOpaque(false);
    JButton edit = new JButton(Messages.get("career.skill.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("career.skill.edit"));
    edit.addActionListener(event -> editSelected());
    JButton delete = new JButton(Messages.get("career.skill.delete"));
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("career.skill.delete"));
    delete.addActionListener(event -> deleteSelected());
    actions.add(edit);
    actions.add(delete);
    JPanel skills = new JPanel(new BorderLayout(0, 12));
    skills.setOpaque(false);
    skills.add(skillsHeading, BorderLayout.NORTH);
    skills.add(tableScroll, BorderLayout.CENTER);
    skills.add(actions, BorderLayout.SOUTH);

    JPanel body = new JPanel(new BorderLayout(0, 18));
    body.setOpaque(false);
    body.add(goalCard, BorderLayout.NORTH);
    body.add(skills, BorderLayout.CENTER);
    add(body, BorderLayout.CENTER);
    loadCareerGoal();
    refreshSkills();
  }

  void refreshThemeColors() {
    goalCard.setBackground(AppThemePalette.currentPalette().surface());
    goalCard.setBorder(
        AppThemePalette.cardBorder(AppThemePalette.currentStyle(), false, 16, 18, 16, 18));
    if (tableScroll != null) {
      tableScroll.setBorder(AppThemePalette.scrollPaneBorder(AppThemePalette.currentStyle()));
    }
    revalidate();
    repaint();
  }

  private void loadCareerGoal() {
    try {
      Utilisateur profile =
          utilisateurService
              .findActive()
              .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")));
      String text = profile.objectifCarriere();
      careerGoal.setText(text == null || text.isBlank() ? Messages.get("career.goal.empty") : text);
    } catch (RuntimeException exception) {
      showError(Messages.get("career.error.profile"), exception);
    }
  }

  private void refreshSkills() {
    SwingWorker<List<Competence>, Void> worker =
        new SwingWorker<>() {
          @Override
          protected List<Competence> doInBackground() {
            return controller.competenceService().findAll();
          }

          @Override
          protected void done() {
            try {
              tableModel.setValues(get());
            } catch (Exception exception) {
              showError(Messages.get("career.error.skills.load"), rootCause(exception));
            }
          }
        };
    worker.execute();
  }

  private void editSelected() {
    Competence selected = selectedCompetence();
    if (selected != null) editCompetence(selected);
  }

  private void editCompetence(Competence existing) {
    JTextField name = new JTextField(existing == null ? "" : existing.nom(), 26);
    JTextField category = new JTextField(existing == null ? "" : existing.categorie(), 26);
    JComboBox<Integer> current = new JComboBox<>(new Integer[] {1, 2, 3, 4, 5});
    JComboBox<Integer> target = new JComboBox<>(new Integer[] {1, 2, 3, 4, 5});
    current.setSelectedItem(existing == null ? 1 : existing.niveauActuel());
    target.setSelectedItem(existing == null ? 3 : existing.niveauCible());
    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("career.form.skill"), name);
    addFormRow(form, 1, Messages.get("career.form.category"), category);
    addFormRow(form, 2, Messages.get("career.form.current.level"), current);
    addFormRow(form, 3, Messages.get("career.form.target.level"), target);
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            form,
            Messages.get(existing == null ? "career.form.add.skill" : "career.form.edit.skill"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return;
    try {
      Competence value =
          new Competence(
              existing == null ? 0 : existing.id(),
              name.getText().trim(),
              (Integer) current.getSelectedItem(),
              (Integer) target.getSelectedItem(),
              category.getText().trim());
      if (existing == null) controller.competenceService().create(value);
      else controller.competenceService().update(value);
      refreshSkills();
    } catch (RuntimeException exception) {
      showError(Messages.get("career.error.skill.save"), exception);
    }
  }

  private void deleteSelected() {
    Competence selected = selectedCompetence();
    if (selected == null) return;
    if (JOptionPane.showConfirmDialog(
            this,
            Messages.format("career.skill.delete.confirm", selected.nom()),
            Messages.get("career.skill.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    try {
      if (!controller.competenceService().delete(selected.id()))
        throw new IllegalStateException(Messages.get("career.error.skill.missing"));
      refreshSkills();
    } catch (RuntimeException exception) {
      showError(Messages.get("career.error.skill.delete"), exception);
    }
  }

  private Competence selectedCompetence() {
    int row = table.getSelectedRow();
    if (row < 0) {
      JOptionPane.showMessageDialog(
          this,
          Messages.get("career.skill.select"),
          Messages.get("career.skill.none.selected"),
          JOptionPane.INFORMATION_MESSAGE);
      return null;
    }
    return tableModel.valueAt(table.convertRowIndexToModel(row));
  }

  private void addFormRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.WEST;
    labelConstraints.insets = new Insets(5, 0, 8, 12);
    form.add(new JLabel(label), labelConstraints);
    GridBagConstraints fieldConstraints = new GridBagConstraints();
    fieldConstraints.gridx = 1;
    fieldConstraints.gridy = row;
    fieldConstraints.weightx = 1;
    fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
    fieldConstraints.insets = new Insets(0, 0, 8, 0);
    form.add(field, fieldConstraints);
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    JOptionPane.showMessageDialog(
        this,
        Messages.format("common.error.details", title, exception.getMessage()),
        Messages.get("common.error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private static final class CompetenceTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("career.skill.name"),
      Messages.get("career.skill.category"),
      Messages.get("career.skill.level.current"),
      Messages.get("career.skill.level.target")
    };
    private List<Competence> values = List.of();

    void setValues(List<Competence> values) {
      this.values = List.copyOf(values);
      fireTableDataChanged();
    }

    Competence valueAt(int row) {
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
    public Object getValueAt(int row, int column) {
      Competence value = values.get(row);
      return switch (column) {
        case 0 -> value.nom();
        case 1 -> value.categorie();
        case 2 -> Messages.format("career.skill.level.value", value.niveauActuel());
        default -> Messages.format("career.skill.level.value", value.niveauCible());
      };
    }
  }
}
