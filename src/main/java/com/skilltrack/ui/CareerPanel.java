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
  private final InlineMessage statusMessage = new InlineMessage();
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final Runnable editProfile;
  private final CompetenceTableModel tableModel = new CompetenceTableModel();
  private final JTable table = new JTable(tableModel);
  private final JTextArea careerGoal = new JTextArea(3, 60);
  private final JPanel goalCard = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
  private JScrollPane tableScroll;

  public CareerPanel(
      AppController controller, UtilisateurService utilisateurService, Runnable editProfile) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    this.editProfile = editProfile;
    // The reserved message line under the header already separates it from the content.
    setLayout(new BorderLayout(0, DesignTokens.SPACE_S));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("career.title"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("career.subtitle"));
    subtitle.setForeground(DesignTokens.muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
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
    JPanel profileAction = UiComponents.flowRight(0);
    profileAction.add(editProfileButton);
    header.add(profileAction, BorderLayout.EAST);
    JPanel pageTop = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    pageTop.setOpaque(false);
    pageTop.add(header, BorderLayout.NORTH);
    pageTop.add(InlineMessage.reservedLine(statusMessage), BorderLayout.SOUTH);
    add(pageTop, BorderLayout.NORTH);

    goalCard.setBackground(DesignTokens.surface());
    goalCard.setBorder(DesignTokens.card(DesignTokens.SPACE_L));
    JLabel goalHeading = new JLabel(Messages.get("career.goal"));
    goalHeading.setFont(DesignTokens.sectionTitleFont());
    careerGoal.setEditable(false);
    careerGoal.setLineWrap(true);
    careerGoal.setWrapStyleWord(true);
    careerGoal.setFocusable(false);
    careerGoal.setOpaque(false);
    careerGoal.setBorder(BorderFactory.createEmptyBorder());
    careerGoal.setForeground(DesignTokens.muted());
    goalCard.add(goalHeading, BorderLayout.NORTH);
    goalCard.add(careerGoal, BorderLayout.CENTER);

    JPanel skillsHeading = new JPanel(new BorderLayout());
    skillsHeading.setOpaque(false);
    JLabel skillsTitle = new JLabel(Messages.get("career.skills"));
    skillsTitle.setFont(DesignTokens.sectionTitleFont());
    JButton create = new JButton(Messages.get("career.skill.add"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("career.skill.add"));
    create.addActionListener(event -> editCompetence(null));
    skillsHeading.add(skillsTitle, BorderLayout.WEST);
    skillsHeading.add(create, BorderLayout.EAST);

    table.setRowHeight(40);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getTableHeader().setReorderingAllowed(false);
    UiComponents.leftAlignedHeader(table);
    table.setAutoCreateRowSorter(true);
    tableScroll = new JScrollPane(table);
    tableScroll.setBorder(DesignTokens.outline());

    JPanel actions = UiComponents.flowLeft(8);
    JButton edit = new JButton(Messages.get("career.skill.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("career.skill.edit"));
    edit.addActionListener(event -> editSelected());
    JButton delete = new JButton(Messages.get("career.skill.delete"));
    UiComponents.danger(delete);
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("career.skill.delete"));
    delete.addActionListener(event -> deleteSelected());
    actions.add(edit);
    actions.add(delete);
    JPanel skills = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    skills.setOpaque(false);
    skills.add(skillsHeading, BorderLayout.NORTH);
    skills.add(tableScroll, BorderLayout.CENTER);
    skills.add(actions, BorderLayout.SOUTH);

    JPanel body = new JPanel(new BorderLayout(0, DesignTokens.SPACE_L));
    body.setOpaque(false);
    body.add(goalCard, BorderLayout.NORTH);
    body.add(skills, BorderLayout.CENTER);
    add(body, BorderLayout.CENTER);
    statusMessage.dismissOn(table);
    loadCareerGoal();
    refreshSkills();
  }

  void refreshThemeColors() {
    goalCard.setBackground(DesignTokens.surface());
    goalCard.setBorder(DesignTokens.card(DesignTokens.SPACE_L));
    if (tableScroll != null) {
      tableScroll.setBorder(DesignTokens.outline());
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
              statusMessage.clearError();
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
    try {
      boolean saved =
          InlineMessage.showForm(
              this,
              form,
              Messages.get(existing == null ? "career.form.add.skill" : "career.form.edit.skill"),
              InlineMessage.byKeyword(
                  "name", name, "skill.required", name, "current", current, "target", target),
              () -> {
                Competence value =
                    new Competence(
                        existing == null ? 0 : existing.id(),
                        name.getText().trim(),
                        (Integer) current.getSelectedItem(),
                        (Integer) target.getSelectedItem(),
                        category.getText().trim());
                if (existing == null) controller.competenceService().create(value);
                else controller.competenceService().update(value);
              });
      if (!saved) return;
      statusMessage.success(Messages.get("career.skill.saved"));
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
      statusMessage.success(Messages.get("career.skill.deleted"));
      refreshSkills();
    } catch (RuntimeException exception) {
      showError(Messages.get("career.error.skill.delete"), exception);
    }
  }

  private Competence selectedCompetence() {
    int row = table.getSelectedRow();
    if (row < 0) {
      statusMessage.info(Messages.get("career.skill.select"));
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
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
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
