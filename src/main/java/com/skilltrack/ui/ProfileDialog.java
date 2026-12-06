package com.skilltrack.ui;

import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

public final class ProfileDialog extends JDialog {
  private final UtilisateurService service;

  public ProfileDialog(JFrame owner, UtilisateurService service) {
    super(owner, Messages.get("profile.local"), true);
    this.service = service;
    // Room for a two-line message: it appears in the free space under the fields, which do not
    // move or shrink.
    setSize(520, 470);
    setResizable(false);
    setLocationRelativeTo(owner);
    setContentPane(buildContent());
  }

  private JPanel buildContent() {
    JPanel content = new JPanel(new BorderLayout(0, DesignTokens.SPACE_L));
    content.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_L));
    InlineMessage message = new InlineMessage();

    JPanel header = new JPanel();
    header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("profile.configure"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("profile.local.description"));
    subtitle.setForeground(DesignTokens.muted());
    header.add(title);
    header.add(javax.swing.Box.createVerticalStrut(DesignTokens.SPACE_XS));
    header.add(subtitle);

    JPanel form = new JPanel(new GridBagLayout());
    JTextField name = new JTextField();
    JTextField email = new JTextField();
    JTextArea career = new JTextArea(5, 30);
    career.setLineWrap(true);
    career.setWrapStyleWord(true);

    Optional<Utilisateur> active = service.findActive();
    name.setText(active.map(Utilisateur::nom).orElse(""));
    email.setText(active.map(Utilisateur::email).orElse(""));
    career.setText(active.map(Utilisateur::objectifCarriere).orElse(""));
    if ("Utilisateur local".equals(name.getText()) || "Local user".equals(name.getText())) {
      name.setText("");
    }

    addField(form, 0, Messages.get("profile.name"), name);
    addField(form, 1, Messages.get("profile.email"), email);
    JScrollPane careerScroll = UiComponents.wrappingScrollPane(career);
    // GridBagLayout falls back to minimum sizes when the preferred ones do not fit: the area
    // keeps its height in both cases.
    careerScroll.setPreferredSize(new Dimension(240, 110));
    careerScroll.setMinimumSize(new Dimension(120, 110));
    addField(form, 2, Messages.get("career.goal"), careerScroll);
    GridBagConstraints filler = new GridBagConstraints();
    filler.gridy = 3;
    filler.weighty = 1;
    form.add(javax.swing.Box.createGlue(), filler);

    message.dismissOn(name, email, career);
    JPanel actions =
        new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, DesignTokens.SPACE_S, 0));
    JButton cancel = new JButton(Messages.get("profile.later"));
    cancel.setToolTipText(Messages.get("profile.cancel"));
    cancel.addActionListener(event -> dispose());
    JButton save = new JButton(Messages.get("profile.continue"));
    save.setToolTipText(Messages.get("profile.save"));
    UiComponents.primary(save);
    save.addActionListener(event -> {
      try {
        service.save(name.getText(), email.getText(), career.getText());
        dispose();
      } catch (ValidationException exception) {
        message.error(
            exception.getMessage(),
            InlineMessage.byKeyword("name", name, "email", email, "career", career)
                .apply(InlineMessage.fieldHint(exception)));
      }
    });
    actions.add(cancel);
    actions.add(save);

    content.add(header, BorderLayout.NORTH);
    content.add(form, BorderLayout.CENTER);
    JPanel south = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    south.add(message, BorderLayout.NORTH);
    south.add(actions, BorderLayout.SOUTH);
    content.add(south, BorderLayout.SOUTH);
    return content;
  }

  private void addField(JPanel form, int row, String label, java.awt.Component field) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.NORTHWEST;
    labelConstraints.insets = new Insets(6, 0, DesignTokens.SPACE_S, DesignTokens.SPACE_M);
    form.add(new JLabel(label), labelConstraints);

    GridBagConstraints fieldConstraints = new GridBagConstraints();
    fieldConstraints.gridx = 1;
    fieldConstraints.gridy = row;
    fieldConstraints.weightx = 1;
    fieldConstraints.anchor = GridBagConstraints.NORTHWEST;
    fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
    fieldConstraints.insets = new Insets(0, 0, DesignTokens.SPACE_S, 0);
    form.add(field, fieldConstraints);
  }
}
