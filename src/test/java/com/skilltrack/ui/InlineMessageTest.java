package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;

class InlineMessageTest {
  @Test
  void errorStaysUntilTheNextSuccessfulAction() {
    InlineMessage message = new InlineMessage();

    message.error("Entrez une durée en jours valide.");

    assertThat(message.isVisible()).isTrue();
    assertThat(message.kind()).isEqualTo(InlineMessage.Kind.ERROR);
    assertThat(message.autoClearPending()).isFalse();
    assertThat(message.getAccessibleContext().getAccessibleName())
        .isEqualTo("Entrez une durée en jours valide.");

    message.clearError();

    assertThat(message.isVisible()).isFalse();
    assertThat(message.text()).isEmpty();
  }

  @Test
  void successClearsItselfAfterFourSecondsAndIsNotHiddenByClearError() {
    InlineMessage message = new InlineMessage();

    message.success("Programme créé : Lessive");

    assertThat(message.autoClearPending()).isTrue();
    assertThat(message.clearDelay()).isEqualTo(InlineMessage.SUCCESS_DELAY_MS).isEqualTo(4000);
    message.clearError();
    assertThat(message.isVisible()).isTrue();
  }

  @Test
  void expiryOfAHiddenScreenMessageReleasesItsSpace() {
    InlineMessage message = new InlineMessage();
    message.success("Objectif créé.");

    message.expire();

    assertThat(message.isVisible()).isFalse();
    assertThat(message.text()).isEmpty();
    assertThat(message.isPreferredSizeSet()).isFalse();
  }

  @Test
  void successReplacesAPreviousError() {
    InlineMessage message = new InlineMessage();
    JTextField duration = new JTextField();
    message.error("Durée invalide", duration);

    message.success("Programme créé");

    assertThat(message.kind()).isEqualTo(InlineMessage.Kind.SUCCESS);
    assertThat(message.text()).isEqualTo("Programme créé");
    assertThat(message.isFlagged(duration)).isFalse();
  }

  @Test
  void editingTheFlaggedFieldRemovesTheErrorAndTheOutline() {
    InlineMessage message = new InlineMessage();
    JTextField duration = new JTextField("abc");
    duration.getAccessibleContext().setAccessibleDescription("Durée en jours");

    message.error("Entrez une durée en jours valide.", duration);

    assertThat(message.isFlagged(duration)).isTrue();
    assertThat(duration.getClientProperty(InlineMessage.OUTLINE_PROPERTY)).isEqualTo("error");
    assertThat(message.firstFlagged()).isSameAs(duration);
    assertThat(duration.getAccessibleContext().getAccessibleDescription())
        .isEqualTo("Entrez une durée en jours valide.");

    duration.setText("7");

    assertThat(message.isVisible()).isFalse();
    assertThat(message.isFlagged(duration)).isFalse();
    assertThat(duration.getClientProperty(InlineMessage.OUTLINE_PROPERTY)).isNull();
    assertThat(message.firstFlagged()).isNull();
    assertThat(duration.getAccessibleContext().getAccessibleDescription())
        .isEqualTo("Durée en jours");
  }

  @Test
  void aTextAreaIsOutlinedOnItsScrollPane() {
    InlineMessage message = new InlineMessage();
    JTextArea plan = new JTextArea();
    JScrollPane scroll = new JScrollPane(plan);

    message.error("Une étape par jour", plan);

    assertThat(scroll.getClientProperty(InlineMessage.OUTLINE_PROPERTY)).isEqualTo("error");
    plan.setText("Lire");
    assertThat(scroll.getClientProperty(InlineMessage.OUTLINE_PROPERTY)).isNull();
    assertThat(message.isVisible()).isFalse();
  }

  @Test
  void watchedSelectionsAndInputsDismissErrorsAndPrompts() {
    InlineMessage message = new InlineMessage();
    JComboBox<String> filter = new JComboBox<>(new String[] {"Tous", "En cours"});
    JTable table = new JTable(3, 2);
    JSpinner spinner = new JSpinner();
    message.dismissOn(filter, table, spinner);

    message.error("Impossible de charger");
    filter.setSelectedIndex(1);
    assertThat(message.isVisible()).isFalse();

    message.info("Sélectionnez une ligne.");
    table.setRowSelectionInterval(1, 1);
    assertThat(message.isVisible()).isFalse();

    message.error("Valeur invalide");
    spinner.setValue(3);
    assertThat(message.isVisible()).isFalse();
  }

  @Test
  void editsDoNotHideASuccess() {
    InlineMessage message = new InlineMessage();
    JTextField title = new JTextField();
    message.dismissOn(title);

    message.success("Enregistré");
    title.setText("Nouveau");

    assertThat(message.isVisible()).isTrue();
  }

  @Test
  void exclusiveMessagesNeverShowTogether() {
    InlineMessage page = new InlineMessage();
    InlineMessage form = new InlineMessage();
    InlineMessage.exclusive(page, form);

    page.error("Impossible de démarrer le programme");
    form.success("Programme créé");

    assertThat(page.isVisible()).isFalse();
    assertThat(form.isVisible()).isTrue();
  }

  @Test
  void mapsValidationMessagesToFieldsByKeyword() {
    JTextField title = new JTextField();
    JTextField reason = new JTextField();
    var fieldFor = InlineMessage.byKeyword("titre", title, "motif", reason);

    assertThat(fieldFor.apply("Le titre est obligatoire")).isSameAs(title);
    assertThat(fieldFor.apply("Un motif d’abandon est obligatoire")).isSameAs(reason);
    assertThat(fieldFor.apply("Autre erreur")).isNull();
    assertThat(fieldFor.apply(null)).isNull();
  }

  @Test
  void collectsFormInputsWithoutButtonsOrSpinnerInternals() {
    JPanel form = new JPanel();
    JTextField name = new JTextField();
    JSpinner spinner = new JSpinner();
    JTextArea notes = new JTextArea();
    JPanel nested = new JPanel();
    nested.add(new JScrollPane(notes));
    form.add(name);
    form.add(spinner);
    form.add(new JButton("OK"));
    form.add(nested);

    assertThat(InlineMessage.inputsOf(form)).containsExactly(name, spinner, notes);
  }

  @Test
  void leavingTheScreenClearsTheMessage() {
    InlineMessage message = new InlineMessage();
    JPanel screen = new JPanel();
    screen.add(message);
    message.error("Impossible de démarrer le programme");
    message.showingChanged(true, screen);

    message.showingChanged(false, message);
    assertThat(message.isVisible()).as("hiding itself is not a screen change").isTrue();

    message.showingChanged(true, message);
    message.showingChanged(false, screen);
    assertThat(message.isVisible()).isFalse();
  }
}
