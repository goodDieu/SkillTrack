package com.skilltrack.ui;

import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.service.AuthService;
import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Local account dialog: registration, login, password change and recovery. */
public final class AuthDialog extends JDialog {
  private static final Logger LOGGER = LoggerFactory.getLogger(AuthDialog.class);
  private static final int FIELD_WIDTH = 300;
  private JLabel headingTitle;

  private final AuthService authService;
  private final boolean openPasswordTab;
  private final DatabaseManager databaseManager;
  private final boolean continueRememberedSessionAvailable;
  private boolean authenticated;
  private boolean rememberMeSelected;
  private boolean restoreRequested;
  private boolean continueRememberedSessionRequested;
  private String authenticatedEmail;

  public AuthDialog(JFrame owner, AuthService authService) {
    this(owner, authService, false, null);
  }

  public AuthDialog(JFrame owner, AuthService authService, boolean openPasswordTab) {
    this(owner, authService, openPasswordTab, null);
  }

  public AuthDialog(
      JFrame owner,
      AuthService authService,
      boolean openPasswordTab,
      DatabaseManager databaseManager) {
    this(owner, authService, openPasswordTab, databaseManager, false);
  }

  public AuthDialog(
      JFrame owner,
      AuthService authService,
      boolean openPasswordTab,
      DatabaseManager databaseManager,
      boolean continueRememberedSessionAvailable) {
    super(owner, Messages.get("auth.title"), true);
    setIconImages(AppLogo.createWindowIcons());
    this.authService = authService;
    this.openPasswordTab = openPasswordTab;
    this.databaseManager = databaseManager;
    this.continueRememberedSessionAvailable = continueRememberedSessionAvailable;
    setSize(880, 620);
    setResizable(false);
    setLocationRelativeTo(owner);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    setContentPane(buildContent());
    addWindowListener(
        new java.awt.event.WindowAdapter() {
          @Override
          public void windowOpened(java.awt.event.WindowEvent event) {
            focusFirstField();
          }
        });
    DialogFocus.bringToFrontOnShow(this);
  }

  public boolean isAuthenticated() {
    return authenticated;
  }

  public boolean isRememberMeSelected() {
    return rememberMeSelected;
  }

  public String authenticatedEmail() {
    return authenticatedEmail;
  }

  public boolean isRestoreRequested() {
    return restoreRequested;
  }

  public boolean isContinueRememberedSessionRequested() {
    return continueRememberedSessionRequested;
  }

  private void focusFirstField() {
    Component first = findFirstEditableComponent(getContentPane());
    if (first != null) first.requestFocusInWindow();
  }

  private Component findFirstEditableComponent(Container container) {
    for (Component component : container.getComponents()) {
      if (!component.isShowing()) continue;
      if (component instanceof JTextField || component instanceof JPasswordField) return component;
      if (component instanceof Container child) {
        Component result = findFirstEditableComponent(child);
        if (result != null) return result;
      }
    }
    return null;
  }

  private JPanel buildContent() {
    JPanel content = new JPanel(new BorderLayout());
    content.setBackground(DesignTokens.surface());
    content.add(buildBrandPanel(), BorderLayout.WEST);
    content.add(buildAccountPanel(), BorderLayout.CENTER);
    return content;
  }

  private JPanel buildBrandPanel() {
    JPanel panel = new JPanel(new BorderLayout());
    panel.setPreferredSize(new Dimension(288, 620));
    panel.setBackground(DesignTokens.sidebar());
    panel.setBorder(
        BorderFactory.createCompoundBorder(
            AppThemePalette.matte(0, 0, 0, 1, DesignTokens.border()),
            BorderFactory.createEmptyBorder(
                DesignTokens.SPACE_XL,
                DesignTokens.SPACE_XL,
                DesignTokens.SPACE_XL,
                DesignTokens.SPACE_L)));

    JPanel brand = new JPanel();
    brand.setOpaque(false);
    brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));

    JPanel identity = UiComponents.flowLeft(DesignTokens.SPACE_S);
    identity.setAlignmentX(LEFT_ALIGNMENT);
    identity.add(new JLabel(AppLogo.createIcon(32)));
    JLabel name = new JLabel(Messages.get("app.name"));
    name.setFont(DesignTokens.sectionTitleFont());
    identity.add(name);
    identity.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
    brand.add(identity);
    brand.add(Box.createVerticalStrut(DesignTokens.SPACE_XL));

    JTextArea title = UiComponents.wrappingText(Messages.get("auth.brand.title"), 14);
    title.setFont(DesignTokens.pageTitleFont());
    brand.add(title);
    brand.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    brand.add(UiComponents.mutedText(Messages.get("auth.brand.subtitle"), 18));

    JTextArea note = UiComponents.mutedText(Messages.get("auth.brand.note"), 18);
    note.setFont(DesignTokens.captionFont());
    panel.add(brand, BorderLayout.NORTH);
    panel.add(note, BorderLayout.SOUTH);
    return panel;
  }

  private JPanel buildAccountPanel() {
    JPanel panel = new JPanel(new BorderLayout(0, DesignTokens.SPACE_L));
    panel.setBackground(DesignTokens.surface());
    panel.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_XL, DesignTokens.SPACE_XL + 8, DesignTokens.SPACE_L, 40));

    JPanel heading = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    heading.setOpaque(false);
    headingTitle = UiComponents.pageTitle(Messages.get("auth.heading.title"));
    heading.add(headingTitle, BorderLayout.WEST);
    JPanel settingsArea = UiComponents.flowRight(DesignTokens.SPACE_S);
    settingsArea.add(buildThemeButton());
    settingsArea.add(buildLanguageSelector());
    heading.add(settingsArea, BorderLayout.EAST);
    panel.add(heading, BorderLayout.NORTH);

    CardLayout cards = new CardLayout();
    JPanel cardsPanel = new JPanel(cards);
    cardsPanel.setOpaque(false);

    if (authService.hasRegisteredAccount()) {
      cardsPanel.add(buildLoginPanel(cards, cardsPanel), "login");
      cardsPanel.add(buildPasswordPanel(), "password");
      cardsPanel.add(buildForgotPasswordPanel(cards, cardsPanel), "forgot");
      JPanel tabs = UiComponents.flowLeft(0);
      tabs.setBorder(AppThemePalette.matte(0, 0, 1, 0, DesignTokens.border()));
      JButton loginTab = modeButton("auth.tab.login");
      JButton passwordTab = modeButton("auth.tab.password");
      loginTab.addActionListener(event -> {
        updateModeButtons(tabs, loginTab);
        cards.show(cardsPanel, "login");
      });
      passwordTab.addActionListener(event -> {
        updateModeButtons(tabs, passwordTab);
        cards.show(cardsPanel, "password");
      });
      tabs.add(loginTab);
      tabs.add(passwordTab);
      JPanel accountBody = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
      accountBody.setOpaque(false);
      accountBody.add(tabs, BorderLayout.NORTH);
      accountBody.add(cardsPanel, BorderLayout.CENTER);
      boolean password = openPasswordTab;
      updateModeButtons(tabs, password ? passwordTab : loginTab);
      cards.show(cardsPanel, password ? "password" : "login");
      panel.add(accountBody, BorderLayout.CENTER);
    } else {
      cardsPanel.add(buildLoginPanel(cards, cardsPanel), "login");
      cardsPanel.add(buildRegistrationPanel(cards, cardsPanel), "register");
      panel.add(cardsPanel, BorderLayout.CENTER);
      cards.show(cardsPanel, "login");
    }
    return panel;
  }

  private JPanel buildRegistrationPanel(CardLayout cards, JPanel cardsPanel) {
    JPanel panel = formPanel();
    InlineMessage message = new InlineMessage();
    JTextField name = textField(Messages.get("auth.placeholder.name"));
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JTextField career = textField(Messages.get("auth.career.hint"));
    career.getAccessibleContext().setAccessibleName(Messages.get("auth.field.career"));
    JPasswordField password = passwordField();
    JPasswordField confirmation = passwordField();

    int row = 0;
    addField(panel, row++, Messages.get("auth.field.name"), name);
    addField(panel, row++, Messages.get("auth.field.email"), email);
    addField(panel, row++, Messages.get("auth.field.career"), career);
    addField(panel, row++, Messages.get("auth.field.password"), password);
    addField(panel, row++, Messages.get("auth.field.confirmation"), confirmation);
    panel.add(UiComponents.wrappingCaption(Messages.get("auth.password.policy")), grid(row++, 1));

    message.dismissOn(name, email, career, password, confirmation);
    var fieldFor =
        InlineMessage.byKeyword(
            "nom",
            name,
            "électronique",
            email,
            "compte existe",
            email,
            "objectif",
            career,
            "mot de passe",
            password);
    JButton create = primaryButton("auth.button.create", "auth.tip.create");
    create.addActionListener(event -> {
      char[] pwd = password.getPassword();
      char[] confirm = confirmation.getPassword();
      try {
        if (!Arrays.equals(pwd, confirm)) {
          message.error(Messages.get("auth.password.mismatch"), confirmation);
          return;
        }
        String recoveryCode =
            authService.register(name.getText(), email.getText(), career.getText(), pwd);
        authenticatedEmail = email.getText().trim();
        authenticated = true;
        RecoveryCodeDialog.show(this, recoveryCode);
        dispose();
      } catch (ValidationException | IllegalStateException exception) {
        message.error(exception.getMessage(), fieldFor.apply(exception.getMessage()));
      } finally {
        Arrays.fill(pwd, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(create, buttonGrid(row++));
    panel.add(message, grid(row++, 1));
    JButton loginLink = linkButton(Messages.get("auth.link.have.account"));
    loginLink.addActionListener(event -> cards.show(cardsPanel, "login"));
    panel.add(loginLink, grid(row, 1));
    JPanel card = wrapTop(panel);
    // The page title names the form on display: sign-in or account creation.
    card.addComponentListener(
        new java.awt.event.ComponentAdapter() {
          @Override
          public void componentShown(java.awt.event.ComponentEvent event) {
            headingTitle.setText(Messages.get("auth.heading.register"));
          }

          @Override
          public void componentHidden(java.awt.event.ComponentEvent event) {
            headingTitle.setText(Messages.get("auth.heading.title"));
          }
        });
    return card;
  }

  private JPanel buildLoginPanel(CardLayout cards, JPanel cardsPanel) {
    JPanel panel = formPanel();
    InlineMessage message = new InlineMessage();
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JPasswordField password = passwordField();

    addField(panel, 0, Messages.get("auth.field.email"), email);
    addField(panel, 1, Messages.get("auth.field.password"), password);
    message.dismissOn(email, password);

    JCheckBox stay = new JCheckBox(Messages.get("auth.remember"));
    stay.setOpaque(false);
    panel.add(stay, grid(2, 1));
    JButton forgot = linkButton(Messages.get("auth.link.forgot"));
    if (authService.hasRegisteredAccount()) {
      forgot.addActionListener(event -> cards.show(cardsPanel, "forgot"));
    } else {
      forgot.addActionListener(event -> message.info(Messages.get("auth.no.account")));
    }

    JButton login = primaryButton("auth.button.login", "auth.tip.login");
    getRootPane().setDefaultButton(login);
    login.addActionListener(event -> {
      char[] pwd = password.getPassword();
      try {
        if (authService.authenticate(email.getText(), pwd)) {
          authenticatedEmail = email.getText().trim();
          rememberMeSelected = stay.isSelected();
          authenticated = true;
          dispose();
        } else {
          message.error(Messages.get("auth.login.failed"), password);
          password.selectAll();
        }
      } catch (ValidationException | IllegalStateException exception) {
        message.error(exception.getMessage(), email);
      } finally {
        Arrays.fill(pwd, '\0');
      }
    });
    panel.add(login, buttonGrid(3));

    int nextRow = 4;
    if (continueRememberedSessionAvailable) {
      JButton continueSession = new JButton(Messages.get("auth.button.continue"));
      continueSession.setToolTipText(Messages.get("auth.tip.continue"));
      continueSession.setPreferredSize(new Dimension(FIELD_WIDTH, 36));
      continueSession.addActionListener(event -> {
        continueRememberedSessionRequested = true;
        dispose();
      });
      panel.add(continueSession, buttonGrid(nextRow++));
    }
    panel.add(message, grid(nextRow++, 1));
    panel.add(forgot, grid(nextRow++, 1));
    if (!authService.hasRegisteredAccount()) {
      JButton register = linkButton(Messages.get("auth.link.create.account"));
      register.addActionListener(event -> cards.show(cardsPanel, "register"));
      panel.add(register, grid(nextRow++, 1));
    }
    if (databaseManager != null && !authService.hasRegisteredAccount()) {
      JButton restore = linkButton(Messages.get("auth.link.restore"));
      restore.addActionListener(event -> restoreBackup(restore, message));
      panel.add(restore, grid(nextRow, 1));
    }
    return wrapTop(panel);
  }

  private void restoreBackup(JButton button, InlineMessage message) {
    if (authService.hasRegisteredAccount()) {
      return;
    }
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle(Messages.get("auth.restore.choose.title"));
    chooser.setFileFilter(
        new FileNameExtensionFilter(Messages.get("auth.restore.file.filter"), "db"));
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path backup = chooser.getSelectedFile().toPath();

    JPasswordField passphrase = new JPasswordField(24);
    passphrase.putClientProperty(
        "JTextField.trailingComponent",
        PasswordVisibilityControl.attach(passphrase, "database.key.show", "database.key.hide"));
    passphrase.setPreferredSize(new Dimension(FIELD_WIDTH, DesignTokens.CONTROL_HEIGHT + 4));
    JPanel passphrasePanel = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    passphrasePanel.add(UiComponents.wrappingText(Messages.get("auth.restore.passphrase"), 36));
    passphrasePanel.add(passphrase, BorderLayout.SOUTH);
    int passphraseChoice =
        JOptionPane.showConfirmDialog(
            this,
            passphrasePanel,
            Messages.get("auth.restore.title"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    char[] backupPassphrase = passphrase.getPassword();
    passphrase.setText("");
    if (passphraseChoice != JOptionPane.OK_OPTION) {
      Arrays.fill(backupPassphrase, '\0');
      return;
    }
    try {
      DatabaseEncryption.validatePassphrase(backupPassphrase);
    } catch (IllegalArgumentException exception) {
      Arrays.fill(backupPassphrase, '\0');
      message.error(Messages.get("database.key.too.short"));
      return;
    }

    int confirmation =
        JOptionPane.showConfirmDialog(
            this,
            UiComponents.wrappingText(Messages.get("auth.restore.confirm"), 40),
            Messages.get("auth.restore.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (confirmation != JOptionPane.YES_OPTION) {
      Arrays.fill(backupPassphrase, '\0');
      return;
    }

    button.setEnabled(false);
    message.info(Messages.get("auth.restore.running"));
    new SwingWorker<Path, Void>() {
      @Override
      protected Path doInBackground() {
        Path safetyBackup = databaseManager.createBackup();
        databaseManager.restoreFromEncryptedBackup(backup, backupPassphrase);
        return safetyBackup;
      }

      @Override
      protected void done() {
        Arrays.fill(backupPassphrase, '\0');
        button.setEnabled(true);
        try {
          Path safetyBackup = get();
          restoreRequested = true;
          JOptionPane.showMessageDialog(
              AuthDialog.this,
              UiComponents.wrappingText(
                  Messages.format("auth.restore.success", safetyBackup.getFileName()), 40),
              Messages.get("auth.restore.title"),
              JOptionPane.INFORMATION_MESSAGE);
          dispose();
        } catch (Exception exception) {
          LOGGER.error("Portable database restore failed", exception);
          message.error(Messages.format("auth.restore.error", rootCause(exception).getMessage()));
        }
      }
    }.execute();
  }

  private static Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private JPanel buildPasswordPanel() {
    JPanel panel = formPanel();
    InlineMessage message = new InlineMessage();
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JPasswordField current = passwordField();
    JPasswordField newPassword = passwordField();
    JPasswordField confirmation = passwordField();

    addField(panel, 0, Messages.get("auth.field.email"), email);
    addField(panel, 1, Messages.get("auth.field.current.password"), current);
    addField(panel, 2, Messages.get("auth.field.new.password"), newPassword);
    addField(panel, 3, Messages.get("auth.field.confirmation"), confirmation);
    panel.add(UiComponents.wrappingCaption(Messages.get("auth.password.policy")), grid(4, 1));

    message.dismissOn(email, current, newPassword, confirmation);
    var changeFieldFor =
        InlineMessage.byKeyword(
            "actuel", current, "mot de passe", newPassword, "électronique", email);
    JButton change = primaryButton("auth.button.update", "auth.tip.update");
    change.addActionListener(event -> {
      char[] cur = current.getPassword();
      char[] next = newPassword.getPassword();
      char[] confirm = confirmation.getPassword();
      try {
        if (!Arrays.equals(next, confirm)) {
          message.error(Messages.get("auth.password.mismatch"), confirmation);
          return;
        }
        authService.changePassword(email.getText(), cur, next);
        current.setText("");
        newPassword.setText("");
        confirmation.setText("");
        message.success(Messages.get("auth.password.changed"));
      } catch (ValidationException | IllegalStateException exception) {
        message.error(exception.getMessage(), changeFieldFor.apply(exception.getMessage()));
      } finally {
        Arrays.fill(cur, '\0');
        Arrays.fill(next, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(change, buttonGrid(5));
    panel.add(message, grid(6, 1));

    JButton newRecoveryCode = linkButton(Messages.get("auth.link.new.recovery"));
    newRecoveryCode.addActionListener(event -> {
      char[] cur = current.getPassword();
      try {
        RecoveryCodeDialog.show(this, authService.regenerateRecoveryCode(email.getText(), cur));
        message.clearError();
      } catch (ValidationException | IllegalStateException exception) {
        message.error(exception.getMessage(), changeFieldFor.apply(exception.getMessage()));
      } finally {
        Arrays.fill(cur, '\0');
      }
    });
    panel.add(newRecoveryCode, grid(7, 1));
    return wrapTop(panel);
  }

  private JPanel buildForgotPasswordPanel(CardLayout cards, JPanel cardsPanel) {
    JPanel panel = formPanel();
    InlineMessage message = new InlineMessage();
    JTextArea explanation = UiComponents.mutedText(Messages.get("auth.recovery.explanation"), 30);
    panel.add(explanation, grid(0, 1));

    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JTextField recoveryCode = textField(Messages.get("auth.placeholder.recovery"));
    JPasswordField newPassword = passwordField();
    JPasswordField confirmation = passwordField();
    addField(panel, 1, Messages.get("auth.field.email"), email);
    addField(panel, 2, Messages.get("auth.field.recovery"), recoveryCode);
    addField(panel, 3, Messages.get("auth.field.new.password"), newPassword);
    addField(panel, 4, Messages.get("auth.field.confirmation"), confirmation);

    message.dismissOn(email, recoveryCode, newPassword, confirmation);
    var resetFieldFor =
        InlineMessage.byKeyword(
            "récupération", recoveryCode, "mot de passe", newPassword, "électronique", email);
    JButton reset = primaryButton("auth.button.reset", "auth.tip.reset");
    reset.addActionListener(event -> {
      char[] next = newPassword.getPassword();
      char[] confirm = confirmation.getPassword();
      try {
        if (!Arrays.equals(next, confirm)) {
          message.error(Messages.get("auth.password.mismatch"), confirmation);
          return;
        }
        int confirmationChoice =
            JOptionPane.showConfirmDialog(
                this,
                Messages.get("auth.reset.confirm"),
                Messages.get("auth.button.reset"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirmationChoice != JOptionPane.YES_OPTION) return;
        String nextCode = authService.resetPassword(email.getText(), recoveryCode.getText(), next);
        RecoveryCodeDialog.show(this, nextCode);
        newPassword.setText("");
        confirmation.setText("");
        recoveryCode.setText("");
        cards.show(cardsPanel, "login");
        message.clear();
      } catch (ValidationException | IllegalStateException exception) {
        message.error(exception.getMessage(), resetFieldFor.apply(exception.getMessage()));
      } finally {
        Arrays.fill(next, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(reset, buttonGrid(5));
    panel.add(message, grid(6, 1));

    JButton back = linkButton(Messages.get("auth.link.back.login"));
    back.addActionListener(event -> cards.show(cardsPanel, "login"));
    panel.add(back, grid(7, 1));
    return wrapTop(panel);
  }

  private static JPanel formPanel() {
    JPanel panel = new JPanel(new GridBagLayout());
    panel.setOpaque(false);
    return panel;
  }

  private static JPanel wrapTop(JPanel form) {
    JPanel wrapper = new JPanel(new BorderLayout());
    wrapper.setOpaque(false);
    wrapper.add(form, BorderLayout.NORTH);
    return wrapper;
  }

  private JButton modeButton(String key) {
    JButton button = new JButton(Messages.get(key));
    button.setContentAreaFilled(false);
    button.setFocusPainted(false);
    return button;
  }

  private void updateModeButtons(JPanel tabs, JButton selected) {
    for (Component component : tabs.getComponents()) {
      if (component instanceof JButton button) {
        boolean active = button == selected;
        button.setBorder(
            BorderFactory.createCompoundBorder(
                AppThemePalette.matte(
                    0, 0, 2, 0, active ? DesignTokens.accent() : DesignTokens.surface()),
                BorderFactory.createEmptyBorder(
                    DesignTokens.SPACE_S, DesignTokens.SPACE_M - 4, 6, DesignTokens.SPACE_M - 4)));
        button.setForeground(active ? DesignTokens.text() : DesignTokens.muted());
        button.setFont(active ? DesignTokens.bodyStrongFont() : DesignTokens.bodyFont());
      }
    }
  }

  private JButton buildThemeButton() {
    boolean dark = AppThemePalette.currentPalette().dark();
    JButton button =
        UiComponents.iconButton(
            dark ? AppIcon.Name.SUN : AppIcon.Name.MOON,
            Messages.get(dark ? "settings.activate.light" : "settings.activate.dark"));
    button.addActionListener(event -> {
      var target = AppThemePalette.toggleLightDark(AppThemePalette.currentStyle());
      AppThemePalette.saveStylePreference(target);
      AppThemePalette.applyLive(target);
      rebuild();
    });
    return button;
  }

  private JComboBox<LanguageOption> buildLanguageSelector() {
    JComboBox<LanguageOption> language =
        new JComboBox<>(
            new LanguageOption[] {
              new LanguageOption("fr", "Français"), new LanguageOption("en", "English")
            });
    language.setSelectedIndex("en".equals(Messages.locale().getLanguage()) ? 1 : 0);
    language.getAccessibleContext().setAccessibleName(Messages.get("settings.language"));
    language.addActionListener(event -> {
      LanguageOption selected = (LanguageOption) language.getSelectedItem();
      if (selected == null || selected.code().equals(Messages.locale().getLanguage())) return;
      Messages.setLanguage(selected.code());
      setTitle(Messages.get("auth.title"));
      rebuild();
    });
    return language;
  }

  private void rebuild() {
    setContentPane(buildContent());
    revalidate();
    repaint();
    focusFirstField();
  }

  private record LanguageOption(String code, String label) {
    @Override
    public String toString() {
      return label;
    }
  }

  private static JButton linkButton(String label) {
    JButton button = new JButton(label);
    button.putClientProperty("JButton.buttonType", "borderless");
    button.setContentAreaFilled(false);
    button.setBorder(
        BorderFactory.createEmptyBorder(DesignTokens.SPACE_XS, 0, DesignTokens.SPACE_XS, 0));
    button.setForeground(DesignTokens.accent());
    button.setHorizontalAlignment(JButton.LEFT);
    return button;
  }

  private static JTextField textField(String placeholder) {
    JTextField field = new JTextField();
    field.setPreferredSize(new Dimension(FIELD_WIDTH, DesignTokens.CONTROL_HEIGHT + 4));
    field.setMinimumSize(new Dimension(200, DesignTokens.CONTROL_HEIGHT + 4));
    field.putClientProperty("JTextField.placeholderText", placeholder);
    field.getAccessibleContext().setAccessibleName(placeholder);
    return field;
  }

  private static JPasswordField passwordField() {
    JPasswordField field = new JPasswordField();
    field.setPreferredSize(new Dimension(FIELD_WIDTH, DesignTokens.CONTROL_HEIGHT + 4));
    field.setMinimumSize(new Dimension(200, DesignTokens.CONTROL_HEIGHT + 4));
    field.putClientProperty("JPasswordField.showCapsLock", Boolean.TRUE);
    field.putClientProperty(
        "JTextField.trailingComponent", PasswordVisibilityControl.attach(field));
    return field;
  }

  private static JButton primaryButton(String labelKey, String tooltipKey) {
    JButton button = UiComponents.primary(new JButton(Messages.get(labelKey)));
    String description = Messages.get(tooltipKey);
    button.setToolTipText(description);
    button.getAccessibleContext().setAccessibleName(description);
    button.setPreferredSize(new Dimension(FIELD_WIDTH, DesignTokens.CONTROL_HEIGHT + 4));
    button.setMinimumSize(new Dimension(200, DesignTokens.CONTROL_HEIGHT + 4));
    return button;
  }

  private static void addField(JPanel panel, int row, String label, JComponent field) {
    JLabel heading = new JLabel(label);
    heading.setLabelFor(field);
    GridBagConstraints labelConstraints = grid(row, 0);
    labelConstraints.anchor = GridBagConstraints.WEST;
    labelConstraints.insets = new Insets(0, 0, DesignTokens.SPACE_S + 4, DesignTokens.SPACE_M);
    panel.add(heading, labelConstraints);
    panel.add(field, grid(row, 1));
  }

  private static GridBagConstraints buttonGrid(int row) {
    GridBagConstraints constraints = grid(row, 1);
    constraints.insets = new Insets(DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S, 0);
    return constraints;
  }

  private static GridBagConstraints grid(int row, int column) {
    GridBagConstraints constraints = new GridBagConstraints();
    constraints.gridx = column;
    constraints.gridy = row;
    constraints.weightx = column == 1 ? 1 : 0;
    constraints.fill = column == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
    constraints.anchor = GridBagConstraints.WEST;
    constraints.insets = new Insets(0, 0, DesignTokens.SPACE_S + 4, 0);
    return constraints;
  }
}
