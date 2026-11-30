package com.skilltrack.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.service.AuthService;
import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.prefs.Preferences;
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
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Modern local account experience for registration, login and password change. */
public final class AuthDialog extends JDialog {
  private static final Logger LOGGER = LoggerFactory.getLogger(AuthDialog.class);
  private final AuthService authService;
  private final boolean openPasswordTab;
  private final DatabaseManager databaseManager;
  private final boolean continueRememberedSessionAvailable;
  private Color ink;
  private Color muted;
  private Color surface;
  private Color accentText;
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
    ink = UIManager.getColor("Label.foreground");
    muted = UIManager.getColor("Label.disabledForeground");
    surface = UIManager.getColor("Panel.background");
    accentText =
        UiColors.accentText(UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatDarkLaf);
    setSize(940, 660);
    setResizable(false);
    setLocationRelativeTo(owner);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    setContentPane(buildContent());
    addWindowListener(
        new java.awt.event.WindowAdapter() {
          @Override
          public void windowOpened(java.awt.event.WindowEvent event) {
            java.awt.Component first = findFirstEditableComponent(getContentPane());
            if (first != null) first.requestFocusInWindow();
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

  private java.awt.Component findFirstEditableComponent(java.awt.Container container) {
    for (java.awt.Component component : container.getComponents()) {
      if (component instanceof JTextField || component instanceof JPasswordField) return component;
      if (component instanceof java.awt.Container child) {
        java.awt.Component result = findFirstEditableComponent(child);
        if (result != null) return result;
      }
    }
    return null;
  }

  private JPanel buildContent() {
    JPanel content = new JPanel(new BorderLayout());
    content.setPreferredSize(new Dimension(940, 660));
    content.add(buildBrandPanel(), BorderLayout.WEST);
    content.add(buildAccountPanel(), BorderLayout.CENTER);
    return content;
  }

  private JPanel buildBrandPanel() {
    JPanel panel = new JPanel();
    panel.setPreferredSize(new Dimension(300, 660));
    panel.setBackground(UiColors.BRAND);
    panel.setLayout(new BorderLayout());
    panel.setBorder(BorderFactory.createEmptyBorder(42, 36, 36, 36));

    JPanel brand = new JPanel();
    brand.setOpaque(false);
    brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));

    JLabel mark = new JLabel(AppLogo.createIcon(44));
    mark.setAlignmentX(LEFT_ALIGNMENT);
    brand.add(mark);
    brand.add(Box.createVerticalStrut(26));

    JLabel title = new JLabel(Messages.get("auth.brand.title"));
    title.setForeground(Color.WHITE);
    title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
    brand.add(title);
    brand.add(Box.createVerticalStrut(14));

    JLabel subtitle = new JLabel(Messages.get("auth.brand.subtitle"));
    subtitle.setForeground(new Color(196, 201, 216));
    subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 14f));
    brand.add(subtitle);

    JLabel note = new JLabel(Messages.get("auth.brand.note"));
    note.setForeground(new Color(196, 201, 216));
    note.setFont(note.getFont().deriveFont(Font.PLAIN, 12f));
    note.setVerticalAlignment(SwingConstants.BOTTOM);
    panel.add(brand, BorderLayout.NORTH);
    panel.add(note, BorderLayout.SOUTH);
    return panel;
  }

  private JPanel buildAccountPanel() {
    JPanel panel = new JPanel(new BorderLayout());
    panel.setBackground(surface);
    panel.setBorder(BorderFactory.createEmptyBorder(34, 46, 28, 46));

    JPanel heading = new JPanel(new BorderLayout(12, 0));
    heading.setOpaque(false);
    JPanel headingCopy = new JPanel();
    headingCopy.setOpaque(false);
    headingCopy.setLayout(new BoxLayout(headingCopy, BoxLayout.Y_AXIS));
    JLabel eyebrow =
        new JLabel(
            Messages.get(
                authService.hasRegisteredAccount()
                    ? "auth.heading.account"
                    : "auth.heading.start"));
    eyebrow.setForeground(accentText);
    eyebrow.setFont(eyebrow.getFont().deriveFont(Font.BOLD, 11f));
    JLabel title = new JLabel(Messages.get("auth.heading.title"));
    title.setForeground(ink);
    title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
    headingCopy.add(eyebrow);
    headingCopy.add(Box.createVerticalStrut(7));
    headingCopy.add(title);
    heading.add(headingCopy, BorderLayout.WEST);
    JButton theme = buildThemeButton();
    JPanel themeArea = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    themeArea.setOpaque(false);
    themeArea.add(theme);
    themeArea.add(buildLanguageSelector());
    heading.add(themeArea, BorderLayout.EAST);
    panel.add(heading, BorderLayout.NORTH);

    CardLayout cards = new CardLayout();
    JPanel cardsPanel = new JPanel(cards);
    cardsPanel.setOpaque(false);
    cardsPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
    actions.setOpaque(false);

    if (authService.hasRegisteredAccount()) {
      cardsPanel.add(buildLoginPanel(cards, cardsPanel), "login");
      cardsPanel.add(buildPasswordPanel(), "password");
      cardsPanel.add(buildForgotPasswordPanel(cards, cardsPanel), "forgot");
      JButton loginTab = modeButton("auth.tab.login", AppIcon.Name.LOGIN, true);
      JButton passwordTab = modeButton("auth.tab.password", AppIcon.Name.KEY, false);
      loginTab.addActionListener(event -> {
        updateModeButtons(actions, loginTab);
        cards.show(cardsPanel, "login");
      });
      passwordTab.addActionListener(event -> {
        updateModeButtons(actions, passwordTab);
        cards.show(cardsPanel, "password");
      });
      actions.add(loginTab);
      actions.add(passwordTab);
      JPanel accountBody = new JPanel(new BorderLayout(0, 12));
      accountBody.setOpaque(false);
      accountBody.add(actions, BorderLayout.NORTH);
      accountBody.add(cardsPanel, BorderLayout.CENTER);
      if (openPasswordTab) {
        updateModeButtons(actions, passwordTab);
        cards.show(cardsPanel, "password");
      } else {
        updateModeButtons(actions, loginTab);
        cards.show(cardsPanel, "login");
      }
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
    JTextField name = textField(Messages.get("auth.placeholder.name"));
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JTextArea career = textarea();
    PasswordInput password = passwordField();
    PasswordInput confirmation = passwordField();

    addField(panel, 0, Messages.get("auth.field.name"), name);
    addField(panel, 1, Messages.get("auth.field.email"), email);
    JPanel careerContainer = new JPanel(new BorderLayout(0, 7));
    careerContainer.setOpaque(false);
    JScrollPane careerScroll = UiComponents.wrappingScrollPane(career);
    careerScroll.setPreferredSize(new Dimension(420, 48));
    careerScroll.setMinimumSize(new Dimension(240, 42));
    careerScroll.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(2, 2, 2, 2)));
    JLabel careerHint = new JLabel(Messages.get("auth.career.hint"));
    careerHint.setForeground(muted);
    careerHint.setFont(careerHint.getFont().deriveFont(11f));
    careerContainer.add(careerScroll, BorderLayout.CENTER);
    careerContainer.add(careerHint, BorderLayout.SOUTH);
    careerContainer.setPreferredSize(new Dimension(420, 64));
    careerContainer.setMinimumSize(new Dimension(240, 64));
    addField(panel, 2, Messages.get("auth.field.career"), careerContainer);
    addField(panel, 3, Messages.get("auth.field.password"), password.container());
    addField(panel, 4, Messages.get("auth.field.confirmation"), confirmation.container());

    JPanel policy = new JPanel(new BorderLayout());
    policy.setOpaque(false);
    policy.add(new JLabel(Messages.get("auth.password.policy")), BorderLayout.CENTER);
    policy.setForeground(muted);
    panel.add(policy, grid(5, 1, 1));

    JButton create = primaryButton("auth.button.create", AppIcon.Name.REGISTER, "auth.tip.create");
    create.addActionListener(event -> {
      char[] pwd = password.field().getPassword();
      char[] confirm = confirmation.field().getPassword();
      try {
        if (!Arrays.equals(pwd, confirm)) {
          showWarning(Messages.get("auth.password.mismatch"));
          return;
        }
        String recoveryCode =
            authService.register(name.getText(), email.getText(), career.getText(), pwd);
        authenticatedEmail = email.getText().trim();
        authenticated = true;
        showRecoveryCode(recoveryCode);
        dispose();
      } catch (ValidationException | IllegalStateException exception) {
        showWarning(exception.getMessage());
      } finally {
        Arrays.fill(pwd, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(create, grid(6, 1, 1));
    JButton loginLink = linkButton(Messages.get("auth.link.have.account"), AppIcon.Name.LOGIN);
    loginLink.addActionListener(event -> cards.show(cardsPanel, "login"));
    panel.add(loginLink, grid(7, 1, 1));
    return panel;
  }

  private JPanel buildLoginPanel(CardLayout cards, JPanel cardsPanel) {
    JPanel panel = formPanel();
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    PasswordInput password = passwordField();

    addField(panel, 0, Messages.get("auth.field.email"), email);
    addField(panel, 1, Messages.get("auth.field.password"), password.container());
    JCheckBox stay = new JCheckBox(Messages.get("auth.remember"));
    stay.setOpaque(false);
    stay.setForeground(muted);
    panel.add(stay, grid(2, 1, 1));

    JPanel recoveryRow = new JPanel(new BorderLayout());
    recoveryRow.setOpaque(false);
    JButton forgot = linkButton(Messages.get("auth.link.forgot"), AppIcon.Name.KEY);
    if (authService.hasRegisteredAccount()) {
      forgot.addActionListener(event -> cards.show(cardsPanel, "forgot"));
    } else {
      forgot.addActionListener(event -> showWarning(Messages.get("auth.no.account")));
    }
    recoveryRow.add(forgot, BorderLayout.EAST);
    panel.add(recoveryRow, grid(3, 1, 1));

    JButton login = primaryButton("auth.button.login", AppIcon.Name.LOGIN, "auth.tip.login");
    getRootPane().setDefaultButton(login);
    login.addActionListener(event -> {
      char[] pwd = password.field().getPassword();
      try {
        if (authService.authenticate(email.getText(), pwd)) {
          authenticatedEmail = email.getText().trim();
          rememberMeSelected = stay.isSelected();
          authenticated = true;
          dispose();
        } else {
          showWarning(Messages.get("auth.login.failed"));
        }
      } catch (ValidationException | IllegalStateException exception) {
        showWarning(exception.getMessage());
      } finally {
        Arrays.fill(pwd, '\0');
      }
    });
    panel.add(login, grid(4, 1, 1));

    int nextRow = 5;
    if (continueRememberedSessionAvailable) {
      JButton continueSession =
          primaryButton("auth.button.continue", AppIcon.Name.LOGIN, "auth.tip.continue");
      continueSession.addActionListener(event -> {
        continueRememberedSessionRequested = true;
        dispose();
      });
      panel.add(continueSession, grid(nextRow++, 1, 1));
    }
    if (!authService.hasRegisteredAccount()) {
      JButton back = linkButton(Messages.get("auth.link.create.account"), AppIcon.Name.REGISTER);
      back.addActionListener(event -> cards.show(cardsPanel, "register"));
      panel.add(back, grid(nextRow++, 1, 1));
    }
    if (databaseManager != null && !authService.hasRegisteredAccount()) {
      JButton restore = linkButton(Messages.get("auth.link.restore"), AppIcon.Name.RESTORE);
      restore.addActionListener(event -> restoreBackup(restore));
      panel.add(restore, grid(nextRow, 1, 1));
    }
    return panel;
  }

  private void restoreBackup(JButton button) {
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
    JPanel passphrasePanel = new JPanel(new BorderLayout(0, 8));
    passphrasePanel.add(new JLabel(Messages.get("auth.restore.passphrase")), BorderLayout.NORTH);
    passphrase.setPreferredSize(new Dimension(360, 44));
    passphrase.setMinimumSize(new Dimension(260, 44));
    JPanel passphraseInput = new JPanel(new BorderLayout());
    passphraseInput.add(passphrase, BorderLayout.CENTER);
    passphraseInput.add(
        PasswordVisibilityControl.attach(passphrase, "database.key.show", "database.key.hide"),
        BorderLayout.EAST);
    passphrasePanel.add(passphraseInput, BorderLayout.CENTER);
    int passphraseChoice =
        JOptionPane.showConfirmDialog(
            this,
            passphrasePanel,
            Messages.get("auth.restore.title"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.QUESTION_MESSAGE);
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
      showWarning(Messages.get("database.key.too.short"));
      return;
    }

    int confirmation =
        JOptionPane.showConfirmDialog(
            this,
            Messages.get("auth.restore.confirm"),
            Messages.get("auth.restore.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (confirmation != JOptionPane.YES_OPTION) {
      Arrays.fill(backupPassphrase, '\0');
      return;
    }

    button.setEnabled(false);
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
              Messages.format("auth.restore.success", safetyBackup.getFileName()),
              Messages.get("auth.restore.title"),
              JOptionPane.INFORMATION_MESSAGE);
          dispose();
        } catch (Exception exception) {
          LOGGER.error("Portable database restore failed", exception);
          Throwable cause = rootCause(exception);
          showWarning(Messages.format("auth.restore.error", cause.getMessage()));
        }
      }
    }.execute();
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private JPanel buildPasswordPanel() {
    JPanel panel = formPanel();
    JTextField email = textField(Messages.get("auth.placeholder.email"));
    PasswordInput current = passwordField();
    PasswordInput newPassword = passwordField();
    PasswordInput confirmation = passwordField();

    addField(panel, 0, Messages.get("auth.field.email"), email);
    addField(panel, 1, Messages.get("auth.field.current.password"), current.container());
    addField(panel, 2, Messages.get("auth.field.new.password"), newPassword.container());
    addField(panel, 3, Messages.get("auth.field.confirmation"), confirmation.container());

    JButton change = primaryButton("auth.button.update", AppIcon.Name.KEY, "auth.tip.update");
    change.addActionListener(event -> {
      char[] cur = current.field().getPassword();
      char[] next = newPassword.field().getPassword();
      char[] confirm = confirmation.field().getPassword();
      try {
        if (!Arrays.equals(next, confirm)) {
          showWarning(Messages.get("auth.password.mismatch"));
          return;
        }
        authService.changePassword(email.getText(), cur, next);
        JOptionPane.showMessageDialog(
            this,
            Messages.get("auth.password.changed"),
            Messages.get("auth.field.password"),
            JOptionPane.INFORMATION_MESSAGE);
        dispose();
      } catch (ValidationException | IllegalStateException exception) {
        showWarning(exception.getMessage());
      } finally {
        Arrays.fill(cur, '\0');
        Arrays.fill(next, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(change, grid(4, 1, 1));

    JButton newRecoveryCode = linkButton(Messages.get("auth.link.new.recovery"), AppIcon.Name.KEY);
    newRecoveryCode.addActionListener(event -> {
      char[] cur = current.field().getPassword();
      try {
        showRecoveryCode(authService.regenerateRecoveryCode(email.getText(), cur));
      } catch (ValidationException | IllegalStateException exception) {
        showWarning(exception.getMessage());
      } finally {
        Arrays.fill(cur, '\0');
      }
    });
    panel.add(newRecoveryCode, grid(5, 1, 1));
    return panel;
  }

  private JPanel buildForgotPasswordPanel(CardLayout cards, JPanel cardsPanel) {
    JPanel panel = formPanel();
    JLabel explanation = new JLabel(Messages.get("auth.recovery.explanation"));
    explanation.setForeground(muted);
    panel.add(explanation, grid(0, 1, 1));

    JTextField email = textField(Messages.get("auth.placeholder.email"));
    JTextField recoveryCode = textField(Messages.get("auth.placeholder.recovery"));
    PasswordInput newPassword = passwordField();
    PasswordInput confirmation = passwordField();
    addField(panel, 1, Messages.get("auth.field.email"), email);
    addField(panel, 2, Messages.get("auth.field.recovery"), recoveryCode);
    addField(panel, 3, Messages.get("auth.field.new.password"), newPassword.container());
    addField(panel, 4, Messages.get("auth.field.confirmation"), confirmation.container());

    JButton reset = primaryButton("auth.button.reset", AppIcon.Name.KEY, "auth.tip.reset");
    reset.addActionListener(event -> {
      char[] next = newPassword.field().getPassword();
      char[] confirm = confirmation.field().getPassword();
      try {
        if (!Arrays.equals(next, confirm)) {
          showWarning(Messages.get("auth.password.mismatch"));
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
        JOptionPane.showMessageDialog(
            this,
            Messages.get("auth.password.reset"),
            Messages.get("auth.account.restored"),
            JOptionPane.INFORMATION_MESSAGE);
        showRecoveryCode(nextCode);
        cards.show(cardsPanel, "login");
      } catch (ValidationException | IllegalStateException exception) {
        showWarning(exception.getMessage());
      } finally {
        Arrays.fill(next, '\0');
        Arrays.fill(confirm, '\0');
      }
    });
    panel.add(reset, grid(5, 1, 1));

    JButton back = linkButton(Messages.get("auth.link.back.login"), AppIcon.Name.LOGIN);
    back.addActionListener(event -> cards.show(cardsPanel, "login"));
    panel.add(back, grid(6, 1, 1));
    return panel;
  }

  private JPanel formPanel() {
    JPanel panel = new JPanel(new GridBagLayout());
    panel.setOpaque(false);
    panel.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
    return panel;
  }

  private JButton modeButton(String key, AppIcon.Name icon, boolean active) {
    JButton button = new JButton(Messages.get(key));
    button.setIcon(new AppIcon(icon, 17));
    button.setIconTextGap(7);
    button.setOpaque(false);
    button.setContentAreaFilled(false);
    button.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, active ? 2 : 0, 0, UiColors.ACCENT),
            BorderFactory.createEmptyBorder(8, 12, 8, 12)));
    button.setForeground(active ? accentText : ink);
    button.setFont(button.getFont().deriveFont(active ? Font.BOLD : Font.PLAIN));
    return button;
  }

  private JButton buildThemeButton() {
    boolean dark = UIManager.getLookAndFeel() instanceof FlatDarkLaf;
    JButton button =
        new JButton(dark ? Messages.get("settings.light") : Messages.get("settings.dark"));
    UiComponents.withIcon(
        button,
        dark ? AppIcon.Name.SUN : AppIcon.Name.MOON,
        Messages.get(dark ? "settings.activate.light" : "settings.activate.dark"));
    button.setPreferredSize(new Dimension(116, 42));
    button.setMinimumSize(new Dimension(116, 42));
    button.setFocusPainted(false);
    button.setForeground(ink);
    button.setBackground(surface);
    button.putClientProperty("JButton.buttonType", "borderless");
    button.addActionListener(event -> {
      boolean switchToDark = !(UIManager.getLookAndFeel() instanceof FlatDarkLaf);
      if (switchToDark) FlatDarkLaf.setup();
      else FlatLightLaf.setup();
      FlatLaf.updateUI();
      Preferences.userNodeForPackage(com.skilltrack.Main.class)
          .putBoolean("darkTheme", switchToDark);
      SwingUtilities.updateComponentTreeUI(this);
      setThemeColors();
      SwingUtilities.updateComponentTreeUI(this);
      setContentPane(buildContent());
      revalidate();
      repaint();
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
    language.setPreferredSize(new Dimension(112, 38));
    language.getAccessibleContext().setAccessibleName(Messages.get("settings.language"));
    language.addActionListener(event -> {
      LanguageOption selected = (LanguageOption) language.getSelectedItem();
      if (selected == null || selected.code().equals(Messages.locale().getLanguage())) return;
      Messages.setLanguage(selected.code());
      setTitle(Messages.get("auth.title"));
      setContentPane(buildContent());
      setLocationRelativeTo(getOwner());
      revalidate();
      repaint();
    });
    return language;
  }

  private void setThemeColors() {
    ink = UIManager.getColor("Label.foreground");
    muted = UIManager.getColor("Label.disabledForeground");
    surface = UIManager.getColor("Panel.background");
    accentText = UiColors.accentText(UIManager.getLookAndFeel() instanceof FlatDarkLaf);
  }

  private record LanguageOption(String code, String label) {
    @Override
    public String toString() {
      return label;
    }
  }

  private void updateModeButtons(JPanel actions, JButton selected) {
    for (java.awt.Component component : actions.getComponents()) {
      if (component instanceof JButton button) {
        boolean active = button == selected;
        button.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, active ? 2 : 0, 0, UiColors.ACCENT),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        button.setForeground(active ? accentText : ink);
        button.setFont(button.getFont().deriveFont(active ? Font.BOLD : Font.PLAIN));
      }
    }
  }

  private JButton linkButton(String label, AppIcon.Name icon) {
    JButton button = new JButton(label);
    button.setIcon(new AppIcon(icon, 16));
    button.setIconTextGap(6);
    button.setOpaque(false);
    button.setContentAreaFilled(false);
    button.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
    button.setForeground(accentText);
    button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
    button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
    button.setFocusable(true);
    return button;
  }

  private JTextField textField(String placeholder) {
    JTextField field = new JTextField();
    field.setPreferredSize(new Dimension(420, 48));
    field.setMinimumSize(new Dimension(420, 48));
    field.setFont(field.getFont().deriveFont(Font.PLAIN, 14f));
    field.setForeground(ink);
    field.setCaretColor(accentText);
    field.setOpaque(true);
    field.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(10, 14, 10, 14)));
    field.putClientProperty("JTextField.placeholderText", placeholder);
    field.putClientProperty("TextComponent.placeholderForeground", muted);
    field.putClientProperty("JTextField.placeholderForeground", muted);
    field.getAccessibleContext().setAccessibleName(placeholder);
    styleFocusField(field);
    return field;
  }

  private PasswordInput passwordField() {
    JPasswordField field = new JPasswordField();
    field.setPreferredSize(new Dimension(360, 50));
    field.setMinimumSize(new Dimension(360, 50));
    field.setFont(field.getFont().deriveFont(Font.PLAIN, 14f));
    field.setForeground(ink);
    field.setCaretColor(accentText);
    field.setOpaque(true);
    field.putClientProperty("JPasswordField.showCapsLock", Boolean.TRUE);
    field.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 4));
    JButton visibility = PasswordVisibilityControl.attach(field);

    JPanel container = new JPanel(new BorderLayout());
    container.setOpaque(false);
    container.setPreferredSize(new Dimension(420, 56));
    container.setMinimumSize(new Dimension(420, 56));
    container.setBorder(passwordBorder(false));
    container.add(field, BorderLayout.CENTER);
    container.add(visibility, BorderLayout.EAST);
    field.addFocusListener(
        new FocusAdapter() {
          @Override
          public void focusGained(FocusEvent event) {
            container.setBorder(passwordBorder(true));
          }

          @Override
          public void focusLost(FocusEvent event) {
            container.setBorder(passwordBorder(false));
          }
        });
    return new PasswordInput(field, container);
  }

  private javax.swing.border.Border passwordBorder(boolean focused) {
    return BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(
            focused ? UiColors.ACCENT : UIManager.getColor("Component.borderColor"),
            focused ? 2 : 1),
        BorderFactory.createEmptyBorder(0, 1, 0, 4));
  }

  private record PasswordInput(JPasswordField field, JPanel container) {}

  private JTextArea textarea() {
    JTextArea area = new JTextArea(1, 30);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setPreferredSize(new Dimension(420, 48));
    styleFocusField(area);
    area.getAccessibleContext().setAccessibleName(Messages.get("auth.field.career"));
    return area;
  }

  private void styleFocusField(JComponent field) {
    field.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(10, 14, 10, 14)));
    field.addFocusListener(
        new FocusAdapter() {
          @Override
          public void focusGained(FocusEvent event) {
            field.setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UiColors.ACCENT, 2),
                    BorderFactory.createEmptyBorder(9, 13, 9, 13)));
          }

          @Override
          public void focusLost(FocusEvent event) {
            field.setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
          }
        });
  }

  private JButton primaryButton(String labelKey, AppIcon.Name icon, String tooltipKey) {
    JButton button = new JButton(Messages.get(labelKey));
    String description = Messages.get(tooltipKey);
    button.setIcon(new AppIcon(icon, Color.WHITE, 17));
    button.setIconTextGap(8);
    button.setToolTipText(description);
    button.getAccessibleContext().setAccessibleName(description);
    button.setPreferredSize(new Dimension(420, 48));
    button.setMinimumSize(new Dimension(420, 48));
    button.setBackground(UiColors.ACCENT);
    button.setForeground(Color.WHITE);
    button.setOpaque(true);
    button.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
    button.putClientProperty("JButton.buttonType", "roundRect");
    button.setFont(button.getFont().deriveFont(Font.BOLD));
    return button;
  }

  private void addField(JPanel panel, int row, String label, JComponent field) {
    JLabel heading = new JLabel(label);
    heading.setForeground(ink);
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 12f));
    heading.setLabelFor(field);
    panel.add(heading, grid(row, 0, 1));
    panel.add(field, grid(row, 1, 1));
  }

  private GridBagConstraints grid(int row, int column, int width) {
    GridBagConstraints constraints = new GridBagConstraints();
    constraints.gridx = column;
    constraints.gridy = row;
    constraints.gridwidth = width;
    constraints.weightx = column == 1 ? 1 : 0;
    constraints.fill = column == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
    constraints.anchor = column == 0 ? GridBagConstraints.NORTHWEST : GridBagConstraints.NORTHWEST;
    constraints.insets = new Insets(column == 0 ? 8 : 4, column == 0 ? 0 : 18, 8, 0);
    return constraints;
  }

  /** Affiche le code une seule fois : il n'est jamais stocké en clair. */
  private void showRecoveryCode(String code) {
    JTextField field = new JTextField(code, 26);
    field.setEditable(false);
    field.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
    field.setHorizontalAlignment(SwingConstants.CENTER);
    field.addFocusListener(
        new java.awt.event.FocusAdapter() {
          @Override
          public void focusGained(java.awt.event.FocusEvent event) {
            field.selectAll();
          }
        });

    JButton copyButton = new JButton(Messages.get("auth.recovery.copy"));
    copyButton.setIcon(new AppIcon(AppIcon.Name.COPY, 16));
    copyButton.setToolTipText(Messages.get("auth.recovery.copy"));
    copyButton.addActionListener(
        event -> {
          java.awt.Toolkit.getDefaultToolkit()
              .getSystemClipboard()
              .setContents(new java.awt.datatransfer.StringSelection(code), null);
          copyButton.setText(Messages.get("auth.recovery.copied"));
          copyButton.setIcon(new AppIcon(AppIcon.Name.CHECK, 16));
          javax.swing.Timer resetTimer =
              new javax.swing.Timer(
                  2000,
                  ignored -> {
                    copyButton.setText(Messages.get("auth.recovery.copy"));
                    copyButton.setIcon(new AppIcon(AppIcon.Name.COPY, 16));
                  });
          resetTimer.setRepeats(false);
          resetTimer.start();
        });

    JPanel codeRow = new JPanel(new BorderLayout(8, 0));
    codeRow.setOpaque(false);
    codeRow.add(field, BorderLayout.CENTER);
    codeRow.add(copyButton, BorderLayout.EAST);

    JPanel content = new JPanel(new BorderLayout(0, 10));
    content.add(new JLabel(Messages.get("auth.recovery.notice")), BorderLayout.NORTH);
    content.add(codeRow, BorderLayout.CENTER);
    JOptionPane.showMessageDialog(
        this, content, Messages.get("auth.field.recovery"), JOptionPane.INFORMATION_MESSAGE);
  }

  private void showWarning(String message) {
    JOptionPane.showMessageDialog(
        this, message, Messages.get("auth.title"), JOptionPane.WARNING_MESSAGE);
  }
}
