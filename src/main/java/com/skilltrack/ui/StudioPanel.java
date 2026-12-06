package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Appearance screen: choose one of the four themes, set the profile picture and manage the images
 * and texts stored with the template configuration.
 */
public final class StudioPanel extends JPanel {
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final Consumer<TemplateStyle> onStyleApplied;
  private final Runnable onAvatarChanged;
  private final Map<TemplateStyle, JPanel> styleCards = new EnumMap<>(TemplateStyle.class);
  private final Map<TemplateStyle, JRadioButton> styleRadios = new EnumMap<>(TemplateStyle.class);
  private final Map<TemplateImageSlot, JLabel> slotPreviews =
      new EnumMap<>(TemplateImageSlot.class);
  private final Map<TemplateImageSlot, JButton> slotResetButtons =
      new EnumMap<>(TemplateImageSlot.class);
  private final Map<TemplateImageSlot, JPanel> slotCards = new EnumMap<>(TemplateImageSlot.class);
  private final JTextField headlineField = new JTextField(26);
  private final JTextField taglineField = new JTextField(34);
  private final JCheckBox motionCheck = new JCheckBox(Messages.get("studio.motion.enabled"), true);
  private final JLabel avatarPreviewLabel = new JLabel();
  private final JLabel avatarUserNameLabel = new JLabel();
  private final InlineMessage statusMessage = new InlineMessage();
  private final JButton avatarChooseButton = new JButton(Messages.get("studio.avatar.choose"));
  private final JButton avatarResetButton = new JButton(Messages.get("studio.slot.reset"));
  private BufferedImage currentAvatarImage;
  private String currentProfileName = Messages.get("account.name");
  private TemplateStyle selectedStyle = AppThemePalette.currentStyle();
  private SwingWorker<LoadedStudio, Void> activeLoad;

  /** Configuration read when the screen was loaded, then the one last saved. */
  private TemplateConfig loadedConfig;

  public StudioPanel(AppController controller, UtilisateurService utilisateurService) {
    this(controller, utilisateurService, ignored -> {}, () -> {});
  }

  public StudioPanel(
      AppController controller,
      UtilisateurService utilisateurService,
      Consumer<TemplateStyle> onStyleApplied,
      Runnable onAvatarChanged) {
    this.controller = Objects.requireNonNull(controller);
    this.utilisateurService = Objects.requireNonNull(utilisateurService);
    this.onStyleApplied = onStyleApplied == null ? ignored -> {} : onStyleApplied;
    this.onAvatarChanged = onAvatarChanged == null ? () -> {} : onAvatarChanged;

    // The reserved message line under the header already separates it from the content.
    setLayout(new BorderLayout(0, DesignTokens.SPACE_S));
    setOpaque(false);

    BusyButton applyButton =
        UiComponents.primary(
            new BusyButton(Messages.get("studio.apply"), Messages.get("studio.apply.saving")));
    applyButton.addActionListener(event -> saveAndApplyConfiguration(applyButton));
    JPanel header =
        UiComponents.pageHeader(
            Messages.get("studio.title"), Messages.get("studio.subtitle"), applyButton);
    JPanel top = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(InlineMessage.reservedLine(statusMessage), BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    JPanel body = new ViewportWidthPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

    JPanel styleSection = buildStyleSection();
    JPanel avatarSection = buildAvatarSection();
    JPanel imageSection = buildImageSection();
    JPanel optionsSection = buildOptionsSection();
    styleSection.setAlignmentX(LEFT_ALIGNMENT);
    avatarSection.setAlignmentX(LEFT_ALIGNMENT);
    imageSection.setAlignmentX(LEFT_ALIGNMENT);
    optionsSection.setAlignmentX(LEFT_ALIGNMENT);
    body.add(styleSection);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(avatarSection);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(imageSection);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(optionsSection);

    JScrollPane scroll = new JScrollPane(body);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(18);
    add(scroll, BorderLayout.CENTER);

    updateAvatarPreview();
    refreshData();
  }

  void refreshData() {
    if (activeLoad != null && !activeLoad.isDone()) {
      activeLoad.cancel(true);
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<LoadedStudio, Void> worker =
        new SwingWorker<>() {
          @Override
          protected LoadedStudio doInBackground() {
            Utilisateur user = activeUser();
            TemplateConfig config = controller.templateStudioService().loadConfig(user.id());
            Map<TemplateImageSlot, TemplateAsset> assets =
                controller.templateStudioService().loadAssets(user.id());
            Map<TemplateImageSlot, ImageIcon> thumbnails = new EnumMap<>(TemplateImageSlot.class);
            BufferedImage avatar = null;
            for (var entry : assets.entrySet()) {
              if (entry.getKey() == TemplateImageSlot.PROFILE_AVATAR) {
                avatar = AvatarHelper.decodeSquareAvatar(entry.getValue().imageData());
              } else {
                ImageIcon icon = buildThumbnail(entry.getValue().imageData(), 210, 96);
                if (icon != null) thumbnails.put(entry.getKey(), icon);
              }
            }
            String displayName =
                user.nom() == null || user.nom().isBlank()
                    ? Messages.get("account.name")
                    : user.nom();
            return new LoadedStudio(config, thumbnails, avatar, displayName);
          }

          @Override
          protected void done() {
            if (isCancelled() || activeLoad != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              applyLoaded(get());
              statusMessage.clearError();
            } catch (Exception exception) {
              showError(Messages.get("studio.error.load"), rootCause(exception));
            }
          }
        };
    activeLoad = worker;
    worker.execute();
  }

  void refreshThemeColors() {
    // The theme may have been changed elsewhere (header button, Settings, Ctrl+D): the selected
    // card follows the theme in use.
    applyStyleSelection(AppThemePalette.currentStyle(), false);
    for (JLabel preview : slotPreviews.values()) {
      preview.setForeground(DesignTokens.muted());
      preview.setBorder(DesignTokens.outline());
    }
    updateAvatarPreview();
    revalidate();
    repaint();
  }

  private JPanel buildStyleSection() {
    JPanel section = cardSection(Messages.get("studio.styles.heading"));
    JPanel grid = new JPanel(new GridLayout(1, 4, DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    grid.setOpaque(false);
    ButtonGroup group = new ButtonGroup();
    grid.add(
        styleCard(
            group,
            TemplateStyle.PAPER_CUTOUT,
            Messages.get("studio.style.paper"),
            Messages.get("studio.style.paper.desc")));
    grid.add(
        styleCard(
            group,
            TemplateStyle.MOTION_3D,
            Messages.get("studio.style.3d"),
            Messages.get("studio.style.3d.desc")));
    grid.add(
        styleCard(
            group,
            TemplateStyle.VECTOR,
            Messages.get("studio.style.vector"),
            Messages.get("studio.style.vector.desc")));
    grid.add(
        styleCard(
            group,
            TemplateStyle.CLAYMATION,
            Messages.get("studio.style.claymation"),
            Messages.get("studio.style.claymation.desc")));
    JPanel content = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    content.setOpaque(false);
    content.add(UiComponents.caption(Messages.get("studio.preview.live")), BorderLayout.NORTH);
    content.add(grid, BorderLayout.CENTER);
    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private JPanel styleCard(
      ButtonGroup group, TemplateStyle style, String title, String description) {
    UiComponents.Card card =
        UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_S + 4), DesignTokens.SPACE_S + 4);
    card.setSelected(style == selectedStyle);
    card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

    StylePreviewCanvas preview = new StylePreviewCanvas(style);

    JRadioButton radio = new JRadioButton(title);
    radio.setOpaque(false);
    radio.setFont(DesignTokens.bodyStrongFont());
    radio.addActionListener(event -> applyStyleSelection(style, true));
    group.add(radio);

    // Caption font kept after a theme change (mutedText would reset it to the body font).
    JTextArea desc = UiComponents.wrappingCaption(description);

    JPanel text = new JPanel(new BorderLayout(0, DesignTokens.SPACE_XS));
    text.setOpaque(false);
    text.add(radio, BorderLayout.NORTH);
    text.add(desc, BorderLayout.CENTER);

    card.add(preview, BorderLayout.NORTH);
    card.add(text, BorderLayout.CENTER);

    java.awt.event.MouseAdapter clickHandler =
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent event) {
            applyStyleSelection(style, true);
          }
        };
    card.addMouseListener(clickHandler);
    preview.addMouseListener(clickHandler);
    desc.addMouseListener(clickHandler);

    styleCards.put(style, card);
    styleRadios.put(style, radio);
    return card;
  }

  private JPanel buildAvatarSection() {
    JPanel section = cardSection(Messages.get("studio.avatar.heading"));

    JPanel content = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    content.setOpaque(false);

    avatarPreviewLabel.setPreferredSize(new Dimension(64, 64));
    avatarPreviewLabel.setHorizontalAlignment(SwingConstants.CENTER);

    JPanel meta = new JPanel();
    meta.setOpaque(false);
    meta.setLayout(new BoxLayout(meta, BoxLayout.Y_AXIS));
    avatarUserNameLabel.setFont(DesignTokens.bodyStrongFont());
    avatarUserNameLabel.setText(currentProfileName);
    meta.add(Box.createVerticalGlue());
    meta.add(avatarUserNameLabel);
    meta.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    meta.add(UiComponents.caption(Messages.get("studio.avatar.subtitle")));
    meta.add(Box.createVerticalGlue());

    JPanel actions = UiComponents.flowRight(DesignTokens.SPACE_S);
    avatarChooseButton.addActionListener(
        event -> chooseImageForSlot(TemplateImageSlot.PROFILE_AVATAR, avatarChooseButton));
    avatarResetButton.setEnabled(false);
    avatarResetButton.addActionListener(
        event -> resetImageForSlot(TemplateImageSlot.PROFILE_AVATAR, avatarResetButton));
    actions.add(avatarResetButton);
    actions.add(avatarChooseButton);
    JPanel actionsWrapper = new JPanel(new GridBagLayout());
    actionsWrapper.setOpaque(false);
    actionsWrapper.add(actions);

    content.add(avatarPreviewLabel, BorderLayout.WEST);
    content.add(meta, BorderLayout.CENTER);
    content.add(actionsWrapper, BorderLayout.EAST);
    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private JPanel buildImageSection() {
    JPanel section = cardSection(Messages.get("studio.images.heading"));
    JPanel grid = new JPanel(new GridLayout(1, 2, DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    grid.setOpaque(false);
    grid.add(
        imageSlotCard(
            TemplateImageSlot.HERO_BANNER,
            Messages.get("studio.slot.hero"),
            Messages.get("studio.slot.hero.hint")));
    grid.add(
        imageSlotCard(
            TemplateImageSlot.CARD_TEXTURE,
            Messages.get("studio.slot.texture"),
            Messages.get("studio.slot.texture.hint")));
    section.add(grid, BorderLayout.CENTER);
    return section;
  }

  private JPanel imageSlotCard(TemplateImageSlot slot, String title, String hint) {
    JPanel card =
        UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_S), DesignTokens.SPACE_S + 4);

    JPanel top = new JPanel();
    top.setOpaque(false);
    top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
    JLabel label = new JLabel(title);
    label.setFont(DesignTokens.bodyStrongFont());
    top.add(label);
    top.add(Box.createVerticalStrut(2));
    top.add(UiComponents.caption(hint));

    JLabel preview = new JLabel(Messages.get("studio.slot.default"), SwingConstants.CENTER);
    preview.setPreferredSize(new Dimension(210, 96));
    preview.setBorder(DesignTokens.outline());
    preview.setForeground(DesignTokens.muted());
    slotPreviews.put(slot, preview);

    JPanel buttons = UiComponents.flowRight(DesignTokens.SPACE_S);
    JButton upload = new JButton(Messages.get("studio.slot.upload"));
    upload.addActionListener(event -> chooseImageForSlot(slot, upload));
    JButton reset = new JButton(Messages.get("studio.slot.reset"));
    reset.setEnabled(false);
    reset.addActionListener(event -> resetImageForSlot(slot, reset));
    slotResetButtons.put(slot, reset);
    buttons.add(reset);
    buttons.add(upload);

    card.add(top, BorderLayout.NORTH);
    card.add(preview, BorderLayout.CENTER);
    card.add(buttons, BorderLayout.SOUTH);
    slotCards.put(slot, card);
    return card;
  }

  private JPanel buildOptionsSection() {
    JPanel section = cardSection(Messages.get("studio.options.heading"));
    JPanel content = new JPanel(new GridBagLayout());
    content.setOpaque(false);

    headlineField.putClientProperty(
        "JTextField.placeholderText", Messages.get("studio.headline.placeholder"));
    taglineField.putClientProperty(
        "JTextField.placeholderText", Messages.get("studio.tagline.placeholder"));
    motionCheck.setOpaque(false);

    addOptionRow(content, 0, Messages.get("studio.headline"), headlineField);
    addOptionRow(content, 1, Messages.get("studio.tagline"), taglineField);
    addOptionRow(content, 2, "", motionCheck);

    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private void applyStyleSelection(TemplateStyle style, boolean liveApply) {
    selectedStyle = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    for (var entry : styleCards.entrySet()) {
      boolean active = entry.getKey() == selectedStyle;
      ((UiComponents.Card) entry.getValue()).setSelected(active);
      styleRadios.get(entry.getKey()).setSelected(active);
    }
    if (liveApply) {
      AppThemePalette.saveStylePreference(selectedStyle);
      onStyleApplied.accept(selectedStyle);
      persistConfigQuietly();
    }
  }

  private void persistConfigQuietly() {
    TemplateConfig base = loadedConfig;
    TemplateStyle chosen = selectedStyle;
    String headline = headlineField.getText().trim();
    String tagline = taglineField.getText().trim();
    boolean motion = motionCheck.isSelected();
    new SwingWorker<TemplateConfig, Void>() {
      @Override
      protected TemplateConfig doInBackground() {
        return controller
            .templateStudioService()
            .saveConfig(configToSave(base, chosen, headline, tagline, motion));
      }

      @Override
      protected void done() {
        try {
          loadedConfig = get();
        } catch (Exception ignored) {
          // Saved again with the next explicit save; the style is already applied.
        }
      }
    }.execute();
  }

  /**
   * The configuration to store: the options of this screen over the loaded configuration. Reusing
   * the configuration read when the screen opened saves two database connections per save (the
   * encrypted database derives its key on each connection). Runs off the Swing thread.
   */
  private TemplateConfig configToSave(
      TemplateConfig base, TemplateStyle chosen, String headline, String tagline, boolean motion) {
    TemplateConfig existing =
        base != null ? base : controller.templateStudioService().loadConfig(activeUser().id());
    return new TemplateConfig(
        existing.userId(),
        chosen,
        headline,
        tagline,
        motion,
        existing.showKpis(),
        existing.showWeeklyChart(),
        existing.showChallenges(),
        existing.showObjectives(),
        existing.showSkills(),
        existing.showMethods(),
        LocalDateTime.now());
  }

  private void applyLoaded(LoadedStudio loaded) {
    TemplateConfig cfg = loaded.config();
    loadedConfig = cfg;
    currentProfileName = loaded.profileName();
    avatarUserNameLabel.setText(currentProfileName);
    currentAvatarImage = loaded.avatarImage();
    avatarResetButton.setEnabled(currentAvatarImage != null);
    updateAvatarPreview();

    // Respect the currently active live style while syncing saved options
    applyStyleSelection(AppThemePalette.currentStyle(), false);
    headlineField.setText(cfg.headline() == null ? "" : cfg.headline());
    taglineField.setText(cfg.tagline() == null ? "" : cfg.tagline());
    motionCheck.setSelected(cfg.motionEnabled());

    for (TemplateImageSlot slot :
        new TemplateImageSlot[] {TemplateImageSlot.HERO_BANNER, TemplateImageSlot.CARD_TEXTURE}) {
      ImageIcon thumb = loaded.thumbnails().get(slot);
      JLabel label = slotPreviews.get(slot);
      JButton reset = slotResetButtons.get(slot);
      if (thumb != null) {
        label.setIcon(thumb);
        label.setText("");
        reset.setEnabled(true);
      } else {
        label.setIcon(null);
        label.setText(Messages.get("studio.slot.default"));
        reset.setEnabled(false);
      }
    }
  }

  private void updateAvatarPreview() {
    Color accent = AppThemePalette.currentPalette().accent();
    avatarPreviewLabel.setIcon(
        AvatarHelper.createCircularIcon(
            currentAvatarImage, initials(currentProfileName), accent, 68));
  }

  private void chooseImageForSlot(TemplateImageSlot slot, JButton button) {
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle(
        slot == TemplateImageSlot.PROFILE_AVATAR
            ? Messages.get("studio.avatar.choose")
            : Messages.get("studio.slot.upload"));
    chooser.setFileFilter(
        new FileNameExtensionFilter("Images (PNG, JPG, JPEG, GIF)", "png", "jpg", "jpeg", "gif"));
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path file = chooser.getSelectedFile().toPath();
    button.setEnabled(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<ImportedImage, Void>() {
      @Override
      protected ImportedImage doInBackground() {
        Utilisateur user = activeUser();
        TemplateAsset saved = controller.templateStudioService().importImage(user.id(), slot, file);
        if (slot == TemplateImageSlot.PROFILE_AVATAR) {
          return new ImportedImage(null, AvatarHelper.decodeSquareAvatar(saved.imageData()));
        }
        return new ImportedImage(buildThumbnail(saved.imageData(), 210, 96), null);
      }

      @Override
      protected void done() {
        button.setEnabled(true);
        setCursor(Cursor.getDefaultCursor());
        try {
          ImportedImage imported = get();
          statusMessage.clearError();
          if (slot == TemplateImageSlot.PROFILE_AVATAR) {
            currentAvatarImage = imported.avatarImage();
            avatarResetButton.setEnabled(currentAvatarImage != null);
            updateAvatarPreview();
            onAvatarChanged.run();
          } else {
            JLabel label = slotPreviews.get(slot);
            ImageIcon icon = imported.thumbnail();
            label.setIcon(icon);
            label.setText(icon == null ? Messages.get("studio.slot.default") : "");
            slotResetButtons.get(slot).setEnabled(true);
          }
        } catch (Exception exception) {
          statusMessage.error(
              Messages.format(
                  "common.error.details",
                  Messages.get(
                      slot == TemplateImageSlot.PROFILE_AVATAR
                          ? "studio.error.avatar"
                          : "studio.error.upload"),
                  imageErrorReason(rootCause(exception))));
        }
      }
    }.execute();
  }

  /**
   * Reason shown to the user for a refused image, in the interface language: the size, the
   * dimensions or the format, chosen from the message key of the service error.
   */
  static String imageErrorReason(Throwable cause) {
    if (!(cause instanceof com.skilltrack.util.ValidationException validation))
      return cause.getMessage() == null ? "" : cause.getMessage();
    String key = validation.key();
    if (key.startsWith("validation.image.size") || key.endsWith("tooLarge"))
      return Messages.get("studio.error.image.size");
    if (key.endsWith("dimensions")) return Messages.get("studio.error.image.dimensions");
    return Messages.get("studio.error.image.format");
  }

  private void resetImageForSlot(TemplateImageSlot slot, JButton button) {
    button.setEnabled(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.templateStudioService().removeImage(activeUser().id(), slot);
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.clearError();
          if (slot == TemplateImageSlot.PROFILE_AVATAR) {
            currentAvatarImage = null;
            avatarResetButton.setEnabled(false);
            updateAvatarPreview();
            onAvatarChanged.run();
          } else {
            JLabel label = slotPreviews.get(slot);
            label.setIcon(null);
            label.setText(Messages.get("studio.slot.default"));
            button.setEnabled(false);
          }
        } catch (Exception exception) {
          button.setEnabled(true);
          showError(Messages.get("studio.error.reset"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void saveAndApplyConfiguration(BusyButton button) {
    if (button.isBusy()) return;
    button.setBusy(true);
    statusMessage.clear();
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    TemplateConfig base = loadedConfig;
    TemplateStyle chosen = selectedStyle;
    String headline = headlineField.getText().trim();
    String tagline = taglineField.getText().trim();
    boolean motion = motionCheck.isSelected();
    new SwingWorker<TemplateConfig, Void>() {
      @Override
      protected TemplateConfig doInBackground() {
        return controller
            .templateStudioService()
            .saveConfig(configToSave(base, chosen, headline, tagline, motion));
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          loadedConfig = get();
          AppThemePalette.saveStylePreference(chosen);
          onStyleApplied.accept(chosen);
          // Success fades out on its own after a few seconds.
          statusMessage.success(Messages.get("studio.apply.success"));
        } catch (Exception exception) {
          showError(Messages.get("studio.error.save"), rootCause(exception));
        } finally {
          button.setBusy(false);
        }
      }
    }.execute();
  }

  private Utilisateur activeUser() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")));
  }

  private JPanel cardSection(String title) {
    JPanel card =
        UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_M), DesignTokens.SPACE_L);
    card.add(UiComponents.sectionTitle(title), BorderLayout.NORTH);
    return card;
  }

  private void addOptionRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints lc = new GridBagConstraints();
    lc.gridx = 0;
    lc.gridy = row;
    lc.anchor = GridBagConstraints.WEST;
    lc.insets = new Insets(DesignTokens.SPACE_XS, 0, DesignTokens.SPACE_S, DesignTokens.SPACE_M);
    form.add(new JLabel(label), lc);
    GridBagConstraints fc = new GridBagConstraints();
    fc.gridx = 1;
    fc.gridy = row;
    fc.weightx = 1;
    fc.fill = GridBagConstraints.HORIZONTAL;
    fc.insets = new Insets(0, 0, DesignTokens.SPACE_S, 0);
    form.add(field, fc);
  }

  private static String initials(String name) {
    if (name == null || name.isBlank()) return "?";
    String[] parts = name.trim().split("\\s+");
    if (parts.length == 0 || parts[0].isEmpty()) return "?";
    String first = parts[0].substring(0, 1);
    return parts.length == 1
        ? first.toUpperCase(Locale.ROOT)
        : (first + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
  }

  private static ImageIcon buildThumbnail(byte[] bytes, int maxWidth, int maxHeight) {
    try {
      BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
      if (img == null) return null;
      double scale =
          Math.min(
              1.0,
              Math.min((double) maxWidth / img.getWidth(), (double) maxHeight / img.getHeight()));
      int w = Math.max(1, (int) Math.round(img.getWidth() * scale));
      int h = Math.max(1, (int) Math.round(img.getHeight() * scale));
      Image scaled = img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
      return new ImageIcon(scaled);
    } catch (Exception ignored) {
      return null;
    }
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
  }

  private record LoadedStudio(
      TemplateConfig config,
      Map<TemplateImageSlot, ImageIcon> thumbnails,
      BufferedImage avatarImage,
      String profileName) {}

  private record ImportedImage(ImageIcon thumbnail, BufferedImage avatarImage) {}

  /** Miniature of the application layout drawn with the colors of one theme. */
  private static final class StylePreviewCanvas extends JComponent {
    private final TemplateStyle style;

    StylePreviewCanvas(TemplateStyle style) {
      this.style = style;
      setPreferredSize(new Dimension(200, 104));
      setMinimumSize(new Dimension(140, 96));
      setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        AppThemePalette.Palette p = AppThemePalette.forStyle(style);
        int arc = DesignTokens.RADIUS * 2;
        RoundRectangle2D frame = new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, arc, arc);
        g.setClip(frame);
        g.setColor(p.canvas());
        g.fill(frame);

        int sidebarWidth = Math.round(w * 0.24f);
        g.setColor(p.sidebar());
        g.fillRect(0, 0, sidebarWidth, h);
        g.setColor(p.border());
        g.drawLine(sidebarWidth, 0, sidebarWidth, h);
        g.setColor(DesignTokens.mix(p.sidebar(), p.accent(), p.dark() ? 0.25 : 0.14));
        g.fill(new RoundRectangle2D.Double(6, 14, sidebarWidth - 12, 9, 4, 4));
        g.setColor(DesignTokens.mix(p.sidebar(), p.text(), 0.18));
        for (int row = 0; row < 3; row++) {
          g.fill(new RoundRectangle2D.Double(9, 30 + row * 12, sidebarWidth - 22, 5, 3, 3));
        }

        int cx = sidebarWidth + 10;
        int cw = w - cx - 10;
        RoundRectangle2D card = new RoundRectangle2D.Double(cx, 14, cw, h - 28, 8, 8);
        g.setColor(p.surface());
        g.fill(card);
        g.setColor(p.border());
        g.draw(card);
        g.setColor(p.text());
        g.fill(new RoundRectangle2D.Double(cx + 10, 24, cw * 0.45, 6, 3, 3));
        g.setColor(DesignTokens.mix(p.surface(), p.text(), 0.25));
        g.fill(new RoundRectangle2D.Double(cx + 10, 36, cw * 0.7, 4, 2, 2));
        g.setColor(DesignTokens.mix(p.surface(), p.text(), 0.08));
        g.fill(new RoundRectangle2D.Double(cx + 10, h - 32, cw - 20, 5, 3, 3));
        g.setColor(p.accent());
        g.fill(new RoundRectangle2D.Double(cx + 10, h - 32, (cw - 20) * 0.6, 5, 3, 3));

        g.setClip(null);
        g.setColor(p.border());
        g.draw(frame);
      } finally {
        g.dispose();
      }
    }
  }
}
