package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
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
 * Live Swing Appearance & Avatar Studio allowing users to preview and instantly apply SkillTrack's
 * 4 visual styles (Paper Cutout, 3D Motion, Vector, Claymation), customize their circular profile
 * avatar across the app, and manage encrypted local visual assets.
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
  private final java.util.List<JPanel> sectionCards = new java.util.ArrayList<>();
  private final JTextField headlineField = new JTextField(26);
  private final JTextField taglineField = new JTextField(34);
  private final JCheckBox motionCheck = new JCheckBox(Messages.get("studio.motion.enabled"), true);
  private final JLabel subtitleLabel = new JLabel(Messages.get("studio.subtitle"));
  private final JLabel styleHintLabel = new JLabel(Messages.get("studio.preview.live"));
  private final JLabel avatarPreviewLabel = new JLabel();
  private final JLabel avatarUserNameLabel = new JLabel();
  private final JLabel avatarSubtitleLabel = new JLabel(Messages.get("studio.avatar.subtitle"));
  private final JButton avatarChooseButton = new JButton(Messages.get("studio.avatar.choose"));
  private final JButton avatarResetButton = new JButton(Messages.get("studio.slot.reset"));
  private BufferedImage currentAvatarImage;
  private String currentProfileName = Messages.get("account.name");
  private TemplateStyle selectedStyle = AppThemePalette.currentStyle();
  private SwingWorker<LoadedStudio, Void> activeLoad;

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

    setLayout(new BorderLayout(0, 18));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(12, 12));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("studio.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
    subtitleLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
    headings.add(title);
    headings.add(Box.createVerticalStrut(4));
    headings.add(subtitleLabel);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    actions.setOpaque(false);
    JButton applyButton = new JButton(Messages.get("studio.apply"));
    UiComponents.withIcon(applyButton, AppIcon.Name.CHECK, Messages.get("studio.apply"));
    applyButton.putClientProperty("JButton.buttonType", "roundRect");
    applyButton.addActionListener(event -> saveAndApplyConfiguration(applyButton));
    actions.add(applyButton);
    header.add(headings, BorderLayout.WEST);
    header.add(actions, BorderLayout.EAST);
    add(header, BorderLayout.NORTH);

    JPanel body = new StudioContentPanel();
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
    body.add(Box.createVerticalStrut(16));
    body.add(avatarSection);
    body.add(Box.createVerticalStrut(16));
    body.add(imageSection);
    body.add(Box.createVerticalStrut(16));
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
            } catch (Exception exception) {
              showError(Messages.get("studio.error.load"), rootCause(exception));
            }
          }
        };
    activeLoad = worker;
    worker.execute();
  }

  void refreshThemeColors() {
    TemplateStyle active = AppThemePalette.currentStyle();
    AppThemePalette.Palette palette = AppThemePalette.forStyle(active);
    subtitleLabel.setForeground(palette.muted());
    styleHintLabel.setForeground(palette.muted());
    avatarSubtitleLabel.setForeground(palette.muted());
    for (JPanel section : sectionCards) {
      section.setBackground(palette.surface());
      section.setBorder(AppThemePalette.cardBorder(active));
    }
    for (var entry : styleCards.entrySet()) {
      boolean isSelected = entry.getKey() == selectedStyle;
      entry.getValue().setBackground(palette.surface());
      entry.getValue().setBorder(AppThemePalette.cardBorder(active, isSelected, 12, 12, 12, 12));
    }
    for (var entry : slotCards.entrySet()) {
      entry.getValue().setBackground(palette.surface());
      entry.getValue().setBorder(AppThemePalette.cardBorder(active, false, 12, 12, 12, 12));
    }
    for (JLabel preview : slotPreviews.values()) {
      preview.setForeground(palette.muted());
      preview.setBorder(BorderFactory.createDashedBorder(palette.border()));
    }
    updateAvatarPreview();
    revalidate();
    repaint();
  }

  private JPanel buildStyleSection() {
    JPanel section = cardSection(Messages.get("studio.styles.heading"));
    JPanel topCopy = new JPanel(new BorderLayout(0, 6));
    topCopy.setOpaque(false);
    JLabel heading = new JLabel(Messages.get("studio.styles.heading"));
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 16f));
    styleHintLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
    topCopy.add(heading, BorderLayout.NORTH);
    topCopy.add(styleHintLabel, BorderLayout.SOUTH);
    section.removeAll();
    section.add(topCopy, BorderLayout.NORTH);

    JPanel grid = new JPanel(new GridLayout(1, 4, 14, 14));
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
    section.add(grid, BorderLayout.CENTER);
    return section;
  }

  private JPanel styleCard(
      ButtonGroup group, TemplateStyle style, String title, String description) {
    JPanel card = new JPanel(new BorderLayout(0, 10));
    card.setBackground(AppThemePalette.currentPalette().surface());
    card.setBorder(
        AppThemePalette.cardBorder(
            AppThemePalette.currentStyle(), style == selectedStyle, 12, 12, 12, 12));
    card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

    StylePreviewCanvas preview = new StylePreviewCanvas(style);

    JRadioButton radio = new JRadioButton(title);
    radio.setOpaque(false);
    radio.setFont(radio.getFont().deriveFont(Font.BOLD, 13.5f));
    radio.addActionListener(event -> applyStyleSelection(style, true));
    group.add(radio);

    JTextArea desc = new JTextArea(description);
    desc.setEditable(false);
    desc.setFocusable(false);
    desc.setOpaque(false);
    desc.setLineWrap(true);
    desc.setWrapStyleWord(true);
    desc.setRows(2);
    desc.setForeground(UIManager.getColor("Label.disabledForeground"));
    desc.setBorder(BorderFactory.createEmptyBorder());

    JPanel text = new JPanel(new BorderLayout(0, 4));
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

    JPanel content = new JPanel(new BorderLayout(16, 0));
    content.setOpaque(false);

    avatarPreviewLabel.setPreferredSize(new Dimension(72, 72));
    avatarPreviewLabel.setHorizontalAlignment(SwingConstants.CENTER);

    JPanel meta = new JPanel();
    meta.setOpaque(false);
    meta.setLayout(new BoxLayout(meta, BoxLayout.Y_AXIS));
    avatarUserNameLabel.setFont(avatarUserNameLabel.getFont().deriveFont(Font.BOLD, 15f));
    avatarUserNameLabel.setText(currentProfileName);
    avatarSubtitleLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
    meta.add(Box.createVerticalGlue());
    meta.add(avatarUserNameLabel);
    meta.add(Box.createVerticalStrut(4));
    meta.add(avatarSubtitleLabel);
    meta.add(Box.createVerticalGlue());

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 16));
    actions.setOpaque(false);
    UiComponents.withIcon(
        avatarChooseButton, AppIcon.Name.PROFILE, Messages.get("studio.avatar.choose"));
    avatarChooseButton.addActionListener(
        event -> chooseImageForSlot(TemplateImageSlot.PROFILE_AVATAR, avatarChooseButton));
    avatarResetButton.setEnabled(false);
    avatarResetButton.addActionListener(
        event -> resetImageForSlot(TemplateImageSlot.PROFILE_AVATAR, avatarResetButton));
    actions.add(avatarResetButton);
    actions.add(avatarChooseButton);

    content.add(avatarPreviewLabel, BorderLayout.WEST);
    content.add(meta, BorderLayout.CENTER);
    content.add(actions, BorderLayout.EAST);
    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private JPanel buildImageSection() {
    JPanel section = cardSection(Messages.get("studio.images.heading"));
    JPanel grid = new JPanel(new GridLayout(1, 2, 14, 14));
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
    JPanel card = new JPanel(new BorderLayout(0, 8));
    card.setBackground(AppThemePalette.currentPalette().surface());
    card.setBorder(
        AppThemePalette.cardBorder(AppThemePalette.currentStyle(), false, 12, 12, 12, 12));

    JPanel top = new JPanel();
    top.setOpaque(false);
    top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
    JLabel label = new JLabel(title);
    label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
    JLabel sub = new JLabel(hint);
    sub.setForeground(UIManager.getColor("Label.disabledForeground"));
    top.add(label);
    top.add(Box.createVerticalStrut(2));
    top.add(sub);

    JLabel preview = new JLabel(Messages.get("studio.slot.default"), SwingConstants.CENTER);
    preview.setPreferredSize(new Dimension(210, 96));
    preview.setBorder(BorderFactory.createDashedBorder(UIManager.getColor("Component.borderColor")));
    preview.setForeground(UIManager.getColor("Label.disabledForeground"));
    slotPreviews.put(slot, preview);

    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    buttons.setOpaque(false);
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
    TemplateStyle borderStyle = liveApply ? selectedStyle : AppThemePalette.currentStyle();
    for (var entry : styleCards.entrySet()) {
      boolean active = entry.getKey() == selectedStyle;
      entry.getValue().setBorder(AppThemePalette.cardBorder(borderStyle, active, 12, 12, 12, 12));
      styleRadios.get(entry.getKey()).setSelected(active);
    }
    if (liveApply) {
      AppThemePalette.saveStylePreference(selectedStyle);
      onStyleApplied.accept(selectedStyle);
      persistConfigQuietly();
    }
  }

  private void persistConfigQuietly() {
    TemplateStyle chosen = selectedStyle;
    String headline = headlineField.getText().trim();
    String tagline = taglineField.getText().trim();
    boolean motion = motionCheck.isSelected();
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        Utilisateur user = activeUser();
        TemplateConfig existing = controller.templateStudioService().loadConfig(user.id());
        TemplateConfig updated =
            new TemplateConfig(
                user.id(),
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
        controller.templateStudioService().saveConfig(updated);
        return null;
      }
    }.execute();
  }

  private void applyLoaded(LoadedStudio loaded) {
    TemplateConfig cfg = loaded.config();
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
        AvatarHelper.createCircularIcon(currentAvatarImage, initials(currentProfileName), accent, 68));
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
          return new ImportedImage(
              null, AvatarHelper.decodeSquareAvatar(saved.imageData()));
        }
        return new ImportedImage(buildThumbnail(saved.imageData(), 210, 96), null);
      }

      @Override
      protected void done() {
        button.setEnabled(true);
        setCursor(Cursor.getDefaultCursor());
        try {
          ImportedImage imported = get();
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
          showError(Messages.get("studio.error.upload"), rootCause(exception));
        }
      }
    }.execute();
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

  private void saveAndApplyConfiguration(JButton button) {
    button.setEnabled(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    TemplateStyle chosen = selectedStyle;
    String headline = headlineField.getText().trim();
    String tagline = taglineField.getText().trim();
    boolean motion = motionCheck.isSelected();
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        Utilisateur user = activeUser();
        TemplateConfig existing = controller.templateStudioService().loadConfig(user.id());
        TemplateConfig updated =
            new TemplateConfig(
                user.id(),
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
        controller.templateStudioService().saveConfig(updated);
        return null;
      }

      @Override
      protected void done() {
        button.setEnabled(true);
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          AppThemePalette.saveStylePreference(chosen);
          onStyleApplied.accept(chosen);
          JOptionPane.showMessageDialog(
              StudioPanel.this,
              Messages.get("studio.apply.success"),
              Messages.get("studio.title"),
              JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception exception) {
          showError(Messages.get("studio.error.save"), rootCause(exception));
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
    JPanel card = new JPanel(new BorderLayout(0, 12));
    card.setBackground(AppThemePalette.currentPalette().surface());
    card.setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle()));
    JLabel heading = new JLabel(title);
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 16f));
    card.add(heading, BorderLayout.NORTH);
    sectionCards.add(card);
    return card;
  }

  private void addOptionRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints lc = new GridBagConstraints();
    lc.gridx = 0;
    lc.gridy = row;
    lc.anchor = GridBagConstraints.WEST;
    lc.insets = new Insets(6, 0, 6, 12);
    form.add(new JLabel(label), lc);
    GridBagConstraints fc = new GridBagConstraints();
    fc.gridx = 1;
    fc.gridy = row;
    fc.weightx = 1;
    fc.fill = GridBagConstraints.HORIZONTAL;
    fc.insets = new Insets(4, 0, 6, 0);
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
    JOptionPane.showMessageDialog(
        this,
        Messages.format("common.error.details", title, exception.getMessage()),
        Messages.get("common.error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private record LoadedStudio(
      TemplateConfig config,
      Map<TemplateImageSlot, ImageIcon> thumbnails,
      BufferedImage avatarImage,
      String profileName) {}

  private record ImportedImage(ImageIcon thumbnail, BufferedImage avatarImage) {}

  /** Custom-painted live mini-mockup showing the actual feel of each visual style. */
  private static final class StylePreviewCanvas extends JComponent {
    private final TemplateStyle style;

    StylePreviewCanvas(TemplateStyle style) {
      this.style = style;
      setPreferredSize(new Dimension(210, 114));
      setMinimumSize(new Dimension(150, 108));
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
        int r = Math.min(18, p.cardRadius());
        RoundRectangle2D clip = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, r, r);
        g.setClip(clip);
        g.setColor(p.canvas());
        g.fill(clip);

        switch (style) {
          case PAPER_CUTOUT -> paintPaperPreview(g, w, h, p);
          case MOTION_3D -> paintMotion3dPreview(g, w, h, p);
          case VECTOR -> paintVectorPreview(g, w, h, p);
          case CLAYMATION -> paintClaymationPreview(g, w, h, p);
        }

        g.setClip(null);
        g.setColor(p.border());
        g.setStroke(new BasicStroke(style == TemplateStyle.VECTOR ? 1.8f : 1.1f));
        g.draw(new RoundRectangle2D.Double(1, 1, w - 2.5, h - 2.5, r, r));
      } finally {
        g.dispose();
      }
    }

    private void paintPaperPreview(Graphics2D g, int w, int h, AppThemePalette.Palette p) {
      // Soft sidebar tab
      g.setColor(p.sidebar());
      g.fillRect(0, 0, Math.round(w * 0.23f), h);
      g.setColor(p.accent());
      g.fill(new RoundRectangle2D.Double(8, 18, Math.round(w * 0.14f), 9, 6, 6));
      g.setColor(p.border());
      g.fill(new RoundRectangle2D.Double(8, 34, Math.round(w * 0.12f), 6, 4, 4));
      g.fill(new RoundRectangle2D.Double(8, 46, Math.round(w * 0.13f), 6, 4, 4));

      // Layered paper card with soft drop shadow
      int cx = Math.round(w * 0.30f);
      int cw = Math.round(w * 0.62f);
      g.setColor(new Color(43, 45, 66, 26));
      g.fill(new RoundRectangle2D.Double(cx + 3, 24, cw, h - 40, 14, 14));
      g.setColor(p.surface());
      g.fill(new RoundRectangle2D.Double(cx, 20, cw, h - 40, 14, 14));
      g.setColor(p.border());
      g.draw(new RoundRectangle2D.Double(cx, 20, cw, h - 40, 14, 14));

      // Washi tape strip rotated slightly
      Graphics2D tape = (Graphics2D) g.create();
      tape.rotate(Math.toRadians(-7), cx + cw * 0.5, 20);
      tape.setColor(new Color(242, 204, 143, 210));
      tape.fill(new RoundRectangle2D.Double(cx + cw * 0.34, 12, 34, 11, 3, 3));
      tape.dispose();

      // KPI dots & sage progress bar inside card
      g.setColor(p.accent());
      g.fill(new RoundRectangle2D.Double(cx + 12, 36, cw * 0.48, 8, 5, 5));
      g.setColor(p.secondaryAccent());
      g.fill(new RoundRectangle2D.Double(cx + 12, 52, cw * 0.68, 7, 5, 5));
      g.setColor(p.border());
      g.fill(new RoundRectangle2D.Double(cx + 12, 66, cw * 0.36, 6, 4, 4));
    }

    private void paintMotion3dPreview(Graphics2D g, int w, int h, AppThemePalette.Palette p) {
      // Glowing ambient orb
      RadialGradientPaint glow =
          new RadialGradientPaint(
              w * 0.72f,
              h * 0.34f,
              w * 0.45f,
              new float[] {0f, 1f},
              new Color[] {new Color(115, 107, 255, 125), new Color(14, 18, 36, 0)});
      g.setPaint(glow);
      g.fillRect(0, 0, w, h);

      // Dark dock rail
      g.setColor(p.sidebar());
      g.fillRect(0, 0, Math.round(w * 0.22f), h);
      g.setColor(p.accent());
      g.fill(new RoundRectangle2D.Double(7, 18, Math.round(w * 0.13f), 8, 6, 6));

      // Glass card
      int cx = Math.round(w * 0.29f);
      int cw = Math.round(w * 0.63f);
      g.setColor(new Color(28, 36, 68, 225));
      g.fill(new RoundRectangle2D.Double(cx, 18, cw, h - 34, 14, 14));
      g.setColor(new Color(115, 107, 255, 150));
      g.draw(new RoundRectangle2D.Double(cx, 18, cw, h - 34, 14, 14));

      // Glowing cyan motion spline
      Path2D spline = new Path2D.Double();
      spline.moveTo(cx + 12, h - 34);
      spline.curveTo(cx + cw * 0.32, h - 62, cx + cw * 0.56, h - 24, cx + cw - 12, 34);
      g.setColor(new Color(0, 212, 255, 70));
      g.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(spline);
      g.setColor(p.secondaryAccent());
      g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(spline);
      g.fill(new Ellipse2D.Double(cx + cw - 16, 30, 7, 7));
    }

    private void paintVectorPreview(Graphics2D g, int w, int h, AppThemePalette.Palette p) {
      // Swiss dotted grid
      g.setColor(new Color(20, 20, 24, 34));
      for (int gx = 10; gx < w; gx += 12) {
        for (int gy = 10; gy < h; gy += 12) {
          g.fillOval(gx, gy, 2, 2);
        }
      }

      // Hard offset shadow + bold 2px outlined card
      int cx = Math.round(w * 0.16f);
      int cw = Math.round(w * 0.68f);
      g.setColor(p.text());
      g.fill(new RoundRectangle2D.Double(cx + 4, 22, cw, h - 40, 6, 6));
      g.setColor(p.surface());
      g.fill(new RoundRectangle2D.Double(cx, 18, cw, h - 40, 6, 6));
      g.setColor(p.text());
      g.setStroke(new BasicStroke(2f));
      g.draw(new RoundRectangle2D.Double(cx, 18, cw, h - 40, 6, 6));

      // Bold cobalt & coral geometric bars
      g.setColor(p.accent());
      g.fillRect(cx + 12, 32, Math.round(cw * 0.44f), 11);
      g.setColor(p.secondaryAccent());
      g.fillRect(cx + 12, 50, Math.round(cw * 0.66f), 9);
      g.setColor(p.text());
      g.fillRect(cx + 12, 66, Math.round(cw * 0.30f), 6);
    }

    private void paintClaymationPreview(Graphics2D g, int w, int h, AppThemePalette.Palette p) {
      // Soft clay sidebar
      g.setColor(p.sidebar());
      g.fillRect(0, 0, Math.round(w * 0.22f), h);

      // Plump clay pod with warm ambient shadow + inner top highlight
      int cx = Math.round(w * 0.28f);
      int cw = Math.round(w * 0.64f);
      g.setColor(new Color(108, 92, 186, 40));
      g.fill(new RoundRectangle2D.Double(cx + 2, 22, cw, h - 36, 22, 22));
      g.setColor(p.surface());
      g.fill(new RoundRectangle2D.Double(cx, 18, cw, h - 38, 22, 22));
      g.setColor(Color.WHITE);
      g.setStroke(new BasicStroke(2f));
      g.draw(new RoundRectangle2D.Double(cx + 2, 20, cw - 4, h - 42, 20, 20));

      // Tactile clay pills
      g.setColor(p.accent());
      g.fill(new RoundRectangle2D.Double(cx + 12, 32, cw * 0.46, 14, 14, 14));
      g.setColor(p.secondaryAccent());
      g.fill(new RoundRectangle2D.Double(cx + 12, 54, cw * 0.64, 14, 14, 14));
      g.setColor(new Color(255, 255, 255, 110));
      g.fill(new RoundRectangle2D.Double(cx + 16, 35, cw * 0.26, 4, 4, 4));
    }
  }

  private static final class StudioContentPanel extends JPanel implements Scrollable {
    @Override
    public Dimension getPreferredScrollableViewportSize() {
      return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
      return 18;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
      return Math.max(visibleRect.height - 18, 18);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
      return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
      return false;
    }
  }
}
