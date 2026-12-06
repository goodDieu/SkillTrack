package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.controller.AppController;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.service.UtilisateurService;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reproduces the reported case: an error message must not survive a later success. */
class ProgrammesPanelMessagesTest {
  @TempDir Path tempDir;
  private Connection connection;
  private ProgrammesPanel panel;

  @BeforeEach
  void setUp() throws Exception {
    String url = "jdbc:sqlite:" + tempDir.resolve("test.db").toAbsolutePath();
    Flyway.configure()
        .dataSource(url, null, null)
        .locations("classpath:db/migration")
        .load()
        .migrate();
    connection = DriverManager.getConnection(url);
    try (Statement statement = connection.createStatement()) {
      statement.execute(
          "INSERT INTO utilisateur(nom,email,objectif_carriere,date_creation,preferences_json) "
              + "VALUES('Awa','awa@example.test','x','2026-01-01T00:00:00','{}')");
    }
    AppController controller = new AppController(connection);
    UtilisateurService users = new UtilisateurService(new UtilisateurDaoJdbc(connection));
    AtomicReference<ProgrammesPanel> created = new AtomicReference<>();
    SwingUtilities.invokeAndWait(() -> created.set(new ProgrammesPanel(controller, users)));
    panel = created.get();
  }

  @AfterEach
  void tearDown() throws Exception {
    connection.close();
  }

  @Test
  void durationErrorIsFlaggedThenClearedByTypingThenReplacedBySuccess() throws Exception {
    JTextComponent name = field("programme.create.name");
    JTextComponent duration = field("programme.create.duration");
    JTextComponent plan = field("programme.create.plan");
    AbstractButton create =
        find(
            AbstractButton.class,
            button -> Messages.get("programme.create.action").equals(button.getText()));
    InlineMessage form = messages().get(1);
    InlineMessage page = messages().get(0);

    onEdt(() -> {
      name.setText("Lessive");
      duration.setText("deux");
      plan.setText("Laver\nRepasser");
      create.doClick();
    });
    onEdt(() -> {
      assertThat(form.isVisible()).isTrue();
      assertThat(form.kind()).isEqualTo(InlineMessage.Kind.ERROR);
      assertThat(form.text()).isEqualTo(Messages.get("programme.create.duration.invalid"));
      assertThat(form.isFlagged((JComponent) duration)).isTrue();
      duration.setText("2");
    });
    onEdt(() -> {
      assertThat(form.isVisible()).as("editing the field dismisses the error").isFalse();
      assertThat(form.isFlagged((JComponent) duration)).isFalse();
      duration.setText("deux");
      create.doClick();
    });
    onEdt(() -> assertThat(form.kind()).isEqualTo(InlineMessage.Kind.ERROR));

    // The user fixes the duration and creates the programme: the success replaces the error.
    onEdt(() -> {
      duration.setText("2");
      create.doClick();
    });
    long deadline = System.currentTimeMillis() + 10_000;
    while (System.currentTimeMillis() < deadline) {
      AtomicReference<InlineMessage.Kind> kind = new AtomicReference<>();
      onEdt(() -> kind.set(form.isVisible() ? form.kind() : null));
      if (kind.get() == InlineMessage.Kind.SUCCESS) break;
      Thread.sleep(50);
    }
    onEdt(() -> {
      assertThat(form.kind()).isEqualTo(InlineMessage.Kind.SUCCESS);
      assertThat(form.text()).contains("Lessive");
      assertThat(page.isVisible()).isFalse();
      assertThat(name.getText()).isEmpty();
    });
  }

  @Test
  void planLineCountMismatchFlagsThePlan() throws Exception {
    JTextComponent name = field("programme.create.name");
    JTextComponent duration = field("programme.create.duration");
    JTextComponent plan = field("programme.create.plan");
    AbstractButton create =
        find(
            AbstractButton.class,
            button -> Messages.get("programme.create.action").equals(button.getText()));
    InlineMessage form = messages().get(1);

    onEdt(() -> {
      name.setText("Lessive");
      duration.setText("3");
      plan.setText("Laver\nRepasser\n\n");
      create.doClick();
    });
    onEdt(() -> {
      assertThat(form.text()).isEqualTo(Messages.format("programme.create.plan.count", 2, 3));
      assertThat(form.isFlagged((JComponent) plan)).isTrue();
      assertThat(form.isFlagged((JComponent) duration)).isFalse();
    });
  }

  @Test
  void trailingBlankLinesAreNotSteps() {
    assertThat(ProgrammesPanel.planLines("A\nB\n\n")).containsExactly("A", "B");
    assertThat(ProgrammesPanel.planLines("  ")).isEmpty();
    assertThat(ProgrammesPanel.planLines(null)).isEmpty();
  }

  private JTextComponent field(String key) {
    String name = Messages.get(key);
    return find(
        JTextComponent.class, text -> name.equals(text.getAccessibleContext().getAccessibleName()));
  }

  private List<InlineMessage> messages() {
    List<InlineMessage> found = new ArrayList<>();
    collect(panel, InlineMessage.class, value -> true, found);
    return found;
  }

  private <T extends Component> T find(Class<T> type, Predicate<T> test) {
    List<T> found = new ArrayList<>();
    collect(panel, type, test, found);
    assertThat(found).as(type.getSimpleName()).isNotEmpty();
    return found.get(0);
  }

  private static <T extends Component> void collect(
      Container root, Class<T> type, Predicate<T> test, List<T> found) {
    for (Component child : root.getComponents()) {
      if (type.isInstance(child) && test.test(type.cast(child))) found.add(type.cast(child));
      if (child instanceof Container container) collect(container, type, test, found);
    }
  }

  private static void onEdt(Runnable action) throws Exception {
    SwingUtilities.invokeAndWait(action);
  }
}
