package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.util.HtmlSanitizer;
import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** Dialogs of the challenges screen: editor, details, steps, abandon, quick resolve, archives. */
final class ChallengeDialogs {
  private static final DateTimeFormatter DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  private final Component parent;
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final BiConsumer<String, Throwable> errorSink;

  ChallengeDialogs(
      Component parent,
      AppController controller,
      UtilisateurService utilisateurService,
      BiConsumer<String, Throwable> errorSink) {
    this.parent = parent;
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    this.errorSink = errorSink;
  }

  record QuickResolution(String note, Integer minutes) {}

  /** Creates or edits a challenge; returns true when it was saved. */
  boolean showEditor(Defi existing, DefiStatut defaultStatus) {
    JTextField title = new JTextField(existing == null ? "" : existing.titre(), 28);
    JTextField category =
        new JTextField(
            existing == null ? Messages.get("challenge.category.default") : existing.categorie(),
            28);
    JTextArea description = new JTextArea(existing == null ? "" : existing.description(), 5, 28);
    JTextField abandonReason = new JTextField(existing == null ? "" : existing.motifAbandon(), 28);
    description.setLineWrap(true);
    description.setWrapStyleWord(true);
    JComboBox<Integer> difficulty = new JComboBox<>(new Integer[] {1, 2, 3, 4, 5});
    difficulty.setSelectedItem(existing == null ? 2 : existing.difficulte());
    JComboBox<DefiStatut> status = new JComboBox<>(DefiStatut.values());
    status.setRenderer(labelRenderer(ChallengeTexts::status));
    status.setSelectedItem(
        existing == null
            ? (defaultStatus == null ? DefiStatut.OUVERT : defaultStatus)
            : existing.statut());
    status.setEnabled(existing != null);
    JPanel form = new JPanel(new GridBagLayout());
    int row = 0;
    addFormRow(form, row++, Messages.get("challenge.form.title"), title);
    addFormRow(form, row++, Messages.get("challenge.form.category"), category);
    addFormRow(form, row++, Messages.get("challenge.form.difficulty"), difficulty);
    addFormRow(form, row++, Messages.get("challenge.column.status"), status);
    addFormRow(form, row++, Messages.get("challenge.form.abandon.reason"), abandonReason);
    addFormRow(
        form,
        row,
        Messages.get("challenge.form.description"),
        UiComponents.wrappingScrollPane(description));
    try {
      return InlineMessage.showForm(
          parent,
          form,
          Messages.get(existing == null ? "challenge.form.create" : "challenge.form.edit"),
          InlineMessage.byKeyword(
              "titre",
              title,
              "motif",
              abandonReason,
              "description",
              description,
              "difficulté",
              difficulty,
              "démarche",
              status),
          () -> {
            String challengeTitle = title.getText().trim();
            if (challengeTitle.isEmpty())
              throw new ValidationException(Messages.get("challenge.form.title.required"));
            DefiStatut newStatus = (DefiStatut) status.getSelectedItem();
            LocalDateTime now = LocalDateTime.now();
            Defi challenge =
                Defi.builder()
                    .id(existing == null ? 0 : existing.id())
                    .userId(
                        existing == null
                            ? utilisateurService
                                .findActive()
                                .orElseThrow(() ->
                                    new ValidationException(Messages.get("common.profile.missing")))
                                .id()
                            : existing.userId())
                    .objectifId(existing == null ? null : existing.objectifId().orElse(null))
                    .titre(challengeTitle)
                    .description(description.getText().trim())
                    .categorie(
                        category.getText().trim().isEmpty()
                            ? Messages.get("challenge.category.default")
                            : category.getText().trim())
                    .motifAbandon(abandonReason.getText().trim())
                    .statut(newStatus)
                    .difficulte((Integer) difficulty.getSelectedItem())
                    .dateCreation(existing == null ? now : existing.dateCreation())
                    .dateResolution(
                        newStatus == DefiStatut.RÉSOLU
                            ? existing == null ? now : existing.dateResolution().orElse(now)
                            : null)
                    .dateMaj(now)
                    .build();
            if (existing == null) controller.defiService().create(challenge);
            else controller.defiService().update(challenge);
          });
    } catch (RuntimeException exception) {
      errorSink.accept(Messages.get("challenge.error.save"), exception);
      return false;
    }
  }

  /** Shows the challenge summary and its steps; returns true when steps were added. */
  boolean showDetails(Defi selected, long userId) {
    JDialog dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(parent),
            selected.titre(),
            Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    JPanel content = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    content.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_M,
            DesignTokens.SPACE_L));

    JPanel summary = new JPanel();
    summary.setOpaque(false);
    summary.setLayout(new BoxLayout(summary, BoxLayout.Y_AXIS));
    JLabel heading = UiComponents.sectionTitle(selected.titre());
    heading.setAlignmentX(Component.LEFT_ALIGNMENT);
    summary.add(heading);
    summary.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    JPanel meta = UiComponents.flowLeft(DesignTokens.SPACE_S);
    meta.setAlignmentX(Component.LEFT_ALIGNMENT);
    meta.add(UiComponents.neutralBadge(ChallengeTexts.status(selected.statut())));
    if (selected.categorie() != null && !selected.categorie().isBlank()) {
      meta.add(UiComponents.neutralBadge(selected.categorie()));
    }
    meta.add(
        UiComponents.caption(Messages.format("kanban.card.difficulty", selected.difficulte())));
    summary.add(meta);
    summary.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    String descriptionText =
        selected.description() == null || selected.description().isBlank()
            ? Messages.get("challenge.details.no.description")
            : selected.description();
    summary.add(UiComponents.wrappingText(descriptionText, 44));
    if (selected.motifAbandon() != null && !selected.motifAbandon().isBlank()) {
      summary.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
      summary.add(
          UiComponents.mutedText(
              Messages.format("challenge.details.abandon", selected.motifAbandon()), 44));
    }
    content.add(summary, BorderLayout.NORTH);

    DefaultListModel<Demarche> steps = new DefaultListModel<>();
    JList<Demarche> stepList =
        UiComponents.listWithEmptyText(steps, Messages.get("challenge.steps.empty"));
    stepList.setCellRenderer((list, step, index, selectedValue, focused) -> {
      StringBuilder metaText =
          new StringBuilder(step.date().format(DATE_FORMAT))
              .append(", ")
              .append(ChallengeTexts.result(step.resultat()));
      if (step.tempsPasseMin() != null) {
        metaText.append(", ").append(Messages.format("common.minutes", step.tempsPasseMin()));
      }
      String notes =
          step.notes() == null || step.notes().isBlank()
              ? ""
              : "<br>" + HtmlSanitizer.escape(step.notes()).replace("\n", "<br>");
      JLabel label =
          new JLabel(
              "<html><b>"
                  + HtmlSanitizer.escape(step.description())
                  + "</b><br>"
                  + HtmlSanitizer.escape(metaText.toString())
                  + notes
                  + "</html>");
      label.setBorder(
          BorderFactory.createEmptyBorder(
              DesignTokens.SPACE_S,
              DesignTokens.SPACE_S,
              DesignTokens.SPACE_S,
              DesignTokens.SPACE_S));
      label.setOpaque(selectedValue);
      if (selectedValue) {
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    try {
      controller.demarcheService().findByDefiId(userId, selected.id()).forEach(steps::addElement);
    } catch (RuntimeException exception) {
      dialog.dispose();
      errorSink.accept(Messages.get("challenge.error.load.steps"), exception);
      return false;
    }
    JPanel stepPanel = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    JLabel stepsTitle = new JLabel(Messages.get("challenge.steps.history"));
    stepsTitle.setFont(DesignTokens.bodyStrongFont());
    stepPanel.add(stepsTitle, BorderLayout.NORTH);
    JScrollPane stepScroll = new JScrollPane(stepList);
    stepScroll.setBorder(DesignTokens.outline());
    stepPanel.add(stepScroll, BorderLayout.CENTER);
    content.add(stepPanel, BorderLayout.CENTER);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, DesignTokens.SPACE_S, 0));
    AtomicBoolean stepsModified = new AtomicBoolean(false);
    JButton addStep = new JButton(Messages.get("challenge.steps.add"));
    addStep.addActionListener(event -> {
      if (showStepEditor(selected, userId)) {
        stepsModified.set(true);
        steps.clear();
        try {
          controller
              .demarcheService()
              .findByDefiId(userId, selected.id())
              .forEach(steps::addElement);
        } catch (RuntimeException exception) {
          dialog.dispose();
          errorSink.accept(Messages.get("challenge.error.refresh.steps"), exception);
        }
      }
    });
    JButton close = UiComponents.primary(new JButton(Messages.get("common.close")));
    close.setToolTipText(Messages.get("common.close.window"));
    close.addActionListener(event -> dialog.dispose());
    actions.add(addStep);
    actions.add(close);
    content.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(content);
    dialog.setSize(600, 520);
    dialog.setLocationRelativeTo(parent);
    dialog.setVisible(true);
    return stepsModified.get();
  }

  /** Records a new step; returns true when it was saved. */
  boolean showStepEditor(Defi challenge, long userId) {
    JTextField title = new JTextField(28);
    JTextArea notes = new JTextArea(4, 28);
    notes.setLineWrap(true);
    notes.setWrapStyleWord(true);
    JComboBox<DemarcheResultat> result = new JComboBox<>(DemarcheResultat.values());
    result.setRenderer(labelRenderer(ChallengeTexts::result));
    JSpinner minutes = new JSpinner(new SpinnerNumberModel(15, 0, 100_000, 15));
    JCheckBox trackTime = new JCheckBox(Messages.get("challenge.steps.track.time"), true);
    trackTime.addActionListener(event -> minutes.setEnabled(trackTime.isSelected()));
    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("challenge.steps.form.title"), title);
    addFormRow(form, 1, Messages.get("challenge.steps.form.result"), result);
    addFormRow(
        form,
        2,
        Messages.get("challenge.steps.form.notes"),
        UiComponents.wrappingScrollPane(notes));
    JPanel time = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    time.add(trackTime);
    time.add(minutes);
    addFormRow(form, 3, Messages.get("challenge.steps.form.time"), time);
    try {
      return InlineMessage.showForm(
          parent,
          form,
          Messages.get("challenge.steps.document"),
          InlineMessage.byKeyword(
              "description", title, "résultat", result, "temps", minutes, "notes", notes),
          () ->
              controller
                  .demarcheService()
                  .create(
                      userId,
                      new Demarche(
                          0,
                          challenge.id(),
                          title.getText().trim(),
                          LocalDateTime.now(),
                          (DemarcheResultat) result.getSelectedItem(),
                          notes.getText().trim(),
                          trackTime.isSelected() ? (Integer) minutes.getValue() : null)));
    } catch (RuntimeException exception) {
      errorSink.accept(Messages.get("challenge.error.save.step"), exception);
      return false;
    }
  }

  /** Asks for an abandon reason; returns null when cancelled. */
  String promptAbandonReason() {
    return JOptionPane.showInputDialog(
        parent,
        Messages.get("challenge.abandon.prompt"),
        Messages.get("challenge.abandon.title"),
        JOptionPane.PLAIN_MESSAGE);
  }

  boolean confirmDelete(Defi selected) {
    return JOptionPane.showConfirmDialog(
            parent,
            Messages.format("challenge.delete.confirm", selected.titre()),
            Messages.get("challenge.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        == JOptionPane.YES_OPTION;
  }

  /** Asks for a short closing note when a challenge without successful step is resolved. */
  QuickResolution promptQuickResolve(Defi defi) {
    JTextField noteField = new JTextField(Messages.get("kanban.drop.resolve.default"), 28);
    noteField.selectAll();
    JSpinner minutesSpinner = new JSpinner(new SpinnerNumberModel(15, 0, 10_000, 5));

    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("kanban.drop.resolve.prompt"), noteField);
    addFormRow(form, 1, Messages.get("kanban.drop.resolve.minutes"), minutesSpinner);

    int choice =
        JOptionPane.showConfirmDialog(
            parent,
            form,
            Messages.format("kanban.drop.resolve.title", defi.titre()),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return null;
    String note = noteField.getText().trim();
    if (note.isEmpty()) note = Messages.get("kanban.drop.resolve.default");
    int minutes = (Integer) minutesSpinner.getValue();
    return new QuickResolution(note, minutes > 0 ? minutes : null);
  }

  /** Lists abandoned challenges with restore and delete actions. */
  void showArchives(List<Defi> archived, Consumer<Defi> restore, Consumer<Defi> delete) {
    JDialog dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(parent),
            Messages.get("kanban.archives.title"),
            Dialog.ModalityType.APPLICATION_MODAL);
    JPanel root = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    root.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_M,
            DesignTokens.SPACE_L));
    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, DesignTokens.SPACE_S, 0));
    JButton close = new JButton(Messages.get("common.close"));
    close.addActionListener(event -> dialog.dispose());

    if (archived.isEmpty()) {
      root.add(UiComponents.mutedBody(Messages.get("kanban.archives.empty")), BorderLayout.CENTER);
    } else {
      DefaultListModel<Defi> model = new DefaultListModel<>();
      archived.forEach(model::addElement);
      JList<Defi> list = new JList<>(model);
      list.setCellRenderer((l, value, index, isSelected, cellHasFocus) -> {
        String reason = value.motifAbandon() == null ? "" : value.motifAbandon();
        JLabel row =
            new JLabel(
                "<html><b>"
                    + HtmlSanitizer.escape(value.titre())
                    + "</b><br>"
                    + HtmlSanitizer.escape(reason)
                    + "</html>");
        row.setBorder(
            BorderFactory.createEmptyBorder(
                DesignTokens.SPACE_S,
                DesignTokens.SPACE_S + 4,
                DesignTokens.SPACE_S,
                DesignTokens.SPACE_S + 4));
        row.setOpaque(isSelected);
        if (isSelected) {
          row.setBackground(l.getSelectionBackground());
          row.setForeground(l.getSelectionForeground());
        }
        return row;
      });
      JScrollPane scroll = new JScrollPane(list);
      scroll.setBorder(DesignTokens.outline());
      root.add(scroll, BorderLayout.CENTER);

      JButton restoreButton = new JButton(Messages.get("kanban.archives.restore"));
      restoreButton.addActionListener(event -> {
        Defi selected = list.getSelectedValue();
        if (selected == null) return;
        dialog.dispose();
        restore.accept(selected);
      });
      JButton deleteButton = UiComponents.danger(new JButton(Messages.get("common.delete")));
      deleteButton.addActionListener(event -> {
        Defi selected = list.getSelectedValue();
        if (selected == null) return;
        dialog.dispose();
        delete.accept(selected);
      });
      buttons.add(deleteButton);
      buttons.add(restoreButton);
    }
    buttons.add(close);
    root.add(buttons, BorderLayout.SOUTH);

    dialog.setContentPane(root);
    dialog.setSize(520, 380);
    dialog.setLocationRelativeTo(parent);
    dialog.setVisible(true);
  }

  private static <T> javax.swing.ListCellRenderer<T> labelRenderer(
      java.util.function.Function<T, String> text) {
    javax.swing.DefaultListCellRenderer delegate = new javax.swing.DefaultListCellRenderer();
    return (list, value, index, selected, focused) ->
        delegate.getListCellRendererComponent(
            list, value == null ? "" : text.apply(value), index, selected, focused);
  }

  static void addFormRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints lc = new GridBagConstraints();
    lc.gridx = 0;
    lc.gridy = row;
    lc.anchor = GridBagConstraints.NORTHWEST;
    lc.insets = new Insets(6, 0, DesignTokens.SPACE_S, DesignTokens.SPACE_M);
    form.add(new JLabel(label), lc);
    GridBagConstraints fc = new GridBagConstraints();
    fc.gridx = 1;
    fc.gridy = row;
    fc.weightx = 1;
    fc.fill = GridBagConstraints.HORIZONTAL;
    fc.insets = new Insets(0, 0, DesignTokens.SPACE_S, 0);
    form.add(field, fc);
  }
}
