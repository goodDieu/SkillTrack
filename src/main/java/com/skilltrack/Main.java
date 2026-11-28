package com.skilltrack;

import com.formdev.flatlaf.FlatLightLaf;
import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.service.AuthService;
import com.skilltrack.service.RememberedSessionStore;
import com.skilltrack.ui.AuthDialog;
import com.skilltrack.ui.DatabasePassphraseDialog;
import com.skilltrack.ui.MainFrame;
import com.skilltrack.ui.StartupSplash;
import com.skilltrack.ui.UiComponents;
import java.awt.EventQueue;
import java.lang.Thread.UncaughtExceptionHandler;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.prefs.Preferences;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Main {
  private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

  private Main() {}

  public static void main(String[] args) {
    System.setProperty("sun.java2d.uiScale", "auto");
    System.setProperty("awtAppClassName", "SkillTrack");
    Thread.setDefaultUncaughtExceptionHandler(new GlobalExceptionHandler());
    boolean darkTheme = Preferences.userNodeForPackage(Main.class).getBoolean("darkTheme", true);
    if (darkTheme) com.formdev.flatlaf.FlatDarkLaf.setup();
    else FlatLightLaf.setup();
    UiComponents.installInteractiveCursors();
    EventQueue.invokeLater(Main::showStartupSplash);
  }

  private static void showStartupSplash() {
    try {
      AppPaths.ensureDirectories();
      char[] passphrase = DatabasePassphraseDialog.request();
      if (passphrase == null) {
        System.exit(0);
        return;
      }
      boolean encryptedDatabaseExists =
          isEncryptedDatabase(
                  AppPaths.databaseFile(),
                  AppPaths.databaseFile()
                      .resolveSibling(AppPaths.databaseFile().getFileName() + ".restore-pending"))
              || hasEncryptedBackup();
      StartupSplash splash = new StartupSplash();
      splash.setVisible(true);
      new SwingWorker<StartupState, Void>() {
        @Override
        protected StartupState doInBackground() throws Exception {
          try {
            DatabaseManager databaseManager = DatabaseManager.getInstance(passphrase);
            databaseManager.initialize();
          } finally {
            Arrays.fill(passphrase, '\0');
          }
          Runtime.getRuntime()
              .addShutdownHook(
                  new Thread(() -> {
                    try (DatabaseManager ignored = DatabaseManager.getInstance()) {
                    } catch (Exception exception) {
                      LOGGER.error("Shutdown failed", exception);
                    }
                  }));
          AuthService authService = new AuthService(DatabaseManager.getInstance()::openConnection);
          RememberedSessionStore rememberedSessionStore = new RememberedSessionStore();
          String rememberedToken = rememberedSessionStore.load();
          boolean authenticated = false;
          if (rememberedToken != null) {
            var renewedToken = authService.rotateRememberedSession(rememberedToken);
            if (renewedToken.isPresent()) {
              rememberedSessionStore.save(renewedToken.get());
              authenticated = true;
            } else {
              authService.revokeRememberedSession();
              rememberedSessionStore.clear();
            }
          }
          return new StartupState(authService, rememberedSessionStore, authenticated);
        }

        @Override
        protected void done() {
          try {
            StartupState state = get();
            AuthService authService = state.authService();
            boolean continueRememberedSessionAvailable = state.authenticated();
            while (true) {
              AuthDialog authDialog =
                  new AuthDialog(
                      splash,
                      authService,
                      false,
                      DatabaseManager.getInstance(),
                      continueRememberedSessionAvailable);
              authDialog.setVisible(true);
              if (authDialog.isContinueRememberedSessionRequested()) {
                splash.dispose();
                new MainFrame().setVisible(true);
                return;
              }
              if (authDialog.isRestoreRequested()) {
                state.rememberedSessionStore().clear();
                continueRememberedSessionAvailable = false;
                authService = new AuthService(DatabaseManager.getInstance()::openConnection);
                continue;
              }
              if (!authDialog.isAuthenticated()) {
                splash.dispose();
                System.exit(0);
                return;
              }
              if (authDialog.isRememberMeSelected()) {
                state
                    .rememberedSessionStore()
                    .save(authService.createRememberedSession(authDialog.authenticatedEmail()));
              } else {
                authService.revokeRememberedSession();
                state.rememberedSessionStore().clear();
              }
              break;
            }
            splash.dispose();
            new MainFrame().setVisible(true);
          } catch (Exception exception) {
            splash.dispose();
            LOGGER.error("Application startup failed", exception);
            try {
              DatabaseManager.getInstance().forgetPassphrase();
            } catch (Exception closeException) {
              exception.addSuppressed(closeException);
            }
            if (encryptedDatabaseExists && DatabasePassphraseDialog.retryAfterFailure()) {
              EventQueue.invokeLater(Main::showStartupSplash);
              return;
            }
            JOptionPane.showMessageDialog(
                null,
                "SkillTrack ne peut pas démarrer : " + rootCause(exception).getMessage(),
                "Erreur de démarrage",
                JOptionPane.ERROR_MESSAGE);
          }
        }
      }.execute();
    } catch (Exception exception) {
      LOGGER.error("Cannot display application logo", exception);
      JOptionPane.showMessageDialog(
          null,
          "Impossible d’afficher le logo de SkillTrack : " + exception.getMessage(),
          "Erreur de démarrage",
          JOptionPane.ERROR_MESSAGE);
    }
  }

  private static Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private static boolean isEncryptedDatabase(
      java.nio.file.Path database, java.nio.file.Path pendingRestore) throws java.io.IOException {
    return (Files.exists(database) && !DatabaseEncryption.isPlaintextDatabase(database))
        || (Files.exists(pendingRestore)
            && !DatabaseEncryption.isPlaintextDatabase(pendingRestore));
  }

  private static boolean hasEncryptedBackup() throws java.io.IOException {
    java.nio.file.Path backupDirectory = AppPaths.dataDirectory().resolve("backups");
    if (!Files.isDirectory(backupDirectory)) return false;
    try (var backups = Files.list(backupDirectory)) {
      for (java.nio.file.Path backup :
          backups.filter(path -> path.toString().endsWith(".db")).toList()) {
        if (!DatabaseEncryption.isPlaintextDatabase(backup)) return true;
      }
    }
    return false;
  }

  private record StartupState(
      AuthService authService,
      RememberedSessionStore rememberedSessionStore,
      boolean authenticated) {}

  private record GlobalExceptionHandler() implements UncaughtExceptionHandler {
    public void uncaughtException(Thread thread, Throwable throwable) {
      LOGGER.error("Unhandled exception in {}", thread.getName(), throwable);
      EventQueue.invokeLater(() ->
          JOptionPane.showMessageDialog(
              null,
              "An unexpected error occurred. It has been recorded in the application log.",
              "SkillTrack",
              JOptionPane.ERROR_MESSAGE));
    }
  }
}
