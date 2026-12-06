package com.skilltrack;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.service.AuthService;
import com.skilltrack.service.RememberedSessionStore;
import com.skilltrack.ui.AppThemePalette;
import com.skilltrack.ui.AuthDialog;
import com.skilltrack.ui.DatabasePassphraseDialog;
import com.skilltrack.ui.MainFrame;
import com.skilltrack.ui.Messages;
import com.skilltrack.ui.StartupSplash;
import com.skilltrack.ui.UiComponents;
import java.awt.EventQueue;
import java.lang.Thread.UncaughtExceptionHandler;
import java.nio.file.Files;
import java.util.Arrays;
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
    AppThemePalette.applyToFlatLaf(AppThemePalette.loadSavedStyle());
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
        private boolean databaseInitialized;

        @Override
        protected StartupState doInBackground() throws Exception {
          try {
            DatabaseManager databaseManager = DatabaseManager.getInstance(passphrase);
            databaseManager.initialize();
            databaseInitialized = true;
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
          boolean validSession = false;
          if (rememberedToken != null) {
            if (authService.hasValidRememberedSession(rememberedToken)) {
              validSession = true;
            } else {
              authService.revokeRememberedSession();
              rememberedSessionStore.clear();
              rememberedToken = null;
            }
          }
          return new StartupState(
              authService, rememberedSessionStore, validSession, rememberedToken);
        }

        @Override
        protected void done() {
          try {
            StartupState state = get();
            showAuthentication(splash, state, state.authService(), state.authenticated());
          } catch (Exception exception) {
            splash.dispose();
            LOGGER.error("Application startup failed", exception);
            try {
              DatabaseManager.getInstance().forgetPassphrase();
            } catch (Exception closeException) {
              exception.addSuppressed(closeException);
            }
            if (!databaseInitialized
                && encryptedDatabaseExists
                && DatabasePassphraseDialog.retryAfterFailure()) {
              EventQueue.invokeLater(Main::showStartupSplash);
              return;
            }
            JOptionPane.showMessageDialog(
                null,
                Messages.format("startup.error", rootCause(exception).getMessage()),
                Messages.get("startup.error.title"),
                JOptionPane.ERROR_MESSAGE);
          }
        }
      }.execute();
    } catch (Exception exception) {
      LOGGER.error("Cannot display application logo", exception);
      JOptionPane.showMessageDialog(
          null,
          Messages.format("startup.logo.error", exception.getMessage()),
          Messages.get("startup.error.title"),
          JOptionPane.ERROR_MESSAGE);
    }
  }

  /**
   * Shows the account dialog and continues the startup. Session store and database calls run in a
   * background worker so that the Swing thread is never blocked.
   */
  private static void showAuthentication(
      StartupSplash splash,
      StartupState state,
      AuthService authService,
      boolean continueRememberedSessionAvailable) {
    AuthDialog authDialog =
        new AuthDialog(
            splash,
            authService,
            false,
            DatabaseManager.getInstance(),
            continueRememberedSessionAvailable);
    authDialog.setVisible(true);
    if (authDialog.isContinueRememberedSessionRequested()) {
      runStartupStep(
          splash,
          () -> {
            var renewedToken = authService.rotateRememberedSession(state.rememberedToken());
            if (renewedToken.isPresent()) {
              state.rememberedSessionStore().save(renewedToken.get());
              return true;
            }
            authService.revokeRememberedSession();
            state.rememberedSessionStore().clear();
            return false;
          },
          renewed -> {
            if (renewed) openMainFrame(splash);
            else showAuthentication(splash, state, authService, false);
          });
      return;
    }
    if (authDialog.isRestoreRequested()) {
      runStartupStep(
          splash,
          () -> {
            state.rememberedSessionStore().clear();
            return new AuthService(DatabaseManager.getInstance()::openConnection);
          },
          restoredService -> showAuthentication(splash, state, restoredService, false));
      return;
    }
    if (!authDialog.isAuthenticated()) {
      splash.dispose();
      System.exit(0);
      return;
    }
    boolean remember = authDialog.isRememberMeSelected();
    String email = authDialog.authenticatedEmail();
    runStartupStep(
        splash,
        () -> {
          if (remember) {
            state.rememberedSessionStore().save(authService.createRememberedSession(email));
          } else {
            authService.revokeRememberedSession();
            state.rememberedSessionStore().clear();
          }
          return Boolean.TRUE;
        },
        ignored -> openMainFrame(splash));
  }

  private static void openMainFrame(StartupSplash splash) {
    splash.dispose();
    new MainFrame().setVisible(true);
  }

  private static <T> void runStartupStep(
      StartupSplash splash,
      java.util.concurrent.Callable<T> work,
      java.util.function.Consumer<T> next) {
    new SwingWorker<T, Void>() {
      @Override
      protected T doInBackground() throws Exception {
        return work.call();
      }

      @Override
      protected void done() {
        try {
          next.accept(get());
        } catch (Exception exception) {
          splash.dispose();
          LOGGER.error("Application startup failed", exception);
          JOptionPane.showMessageDialog(
              null,
              Messages.format("startup.error", rootCause(exception).getMessage()),
              Messages.get("startup.error.title"),
              JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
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
      boolean authenticated,
      String rememberedToken) {}

  private record GlobalExceptionHandler() implements UncaughtExceptionHandler {
    public void uncaughtException(Thread thread, Throwable throwable) {
      LOGGER.error("Unhandled exception in {}", thread.getName(), throwable);
      EventQueue.invokeLater(() ->
          JOptionPane.showMessageDialog(
              null,
              Messages.get("startup.unexpected"),
              "SkillTrack",
              JOptionPane.ERROR_MESSAGE));
    }
  }
}
