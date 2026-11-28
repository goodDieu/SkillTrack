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
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

public final class ProfileDialog extends JDialog {
  private final UtilisateurService service;

  public ProfileDialog(JFrame owner, UtilisateurService service) {
    super(owner, Messages.get("profile.local"), true);
    this.service = service;
    setSize(520, 430);
    setResizable(false);
    setLocationRelativeTo(owner);
    setContentPane(buildContent());
  }

  private JPanel buildContent() {
    JPanel content = new JPanel(new BorderLayout(0, 16));
    content.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

    JPanel header = new JPanel();
    header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("profile.configure"));
    title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 22f));
    JLabel subtitle = new JLabel(Messages.get("profile.local.description"));
    subtitle.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
    header.add(title);
    header.add(javax.swing.Box.createVerticalStrut(6));
    header.add(subtitle);

    JPanel form = new JPanel(new GridBagLayout());
    JTextField name = new JTextField();
    JTextField email = new JTextField();
    JTextArea career = new JTextArea(5, 30);
    career.setLineWrap(true);
    career.setWrapStyleWord(true);
    career.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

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
    careerScroll.setPreferredSize(new Dimension(300, 110));
    addField(form, 2, Messages.get("career.goal"), careerScroll);

    JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
    JButton cancel = new JButton(Messages.get("profile.later"));
    UiComponents.withIcon(cancel, AppIcon.Name.CLOSE, Messages.get("profile.cancel"));
    cancel.addActionListener(event -> dispose());
    JButton save = new JButton(Messages.get("profile.continue"));
    UiComponents.withIcon(save, AppIcon.Name.SAVE, Messages.get("profile.save"));
    save.putClientProperty("JButton.buttonType", "roundRect");
    save.addActionListener(event -> {
      try {
        service.save(name.getText(), email.getText(), career.getText());
        dispose();
      } catch (ValidationException exception) {
        JOptionPane.showMessageDialog(
            this,
            exception.getMessage(),
            Messages.get("profile.invalid"),
            JOptionPane.WARNING_MESSAGE);
      }
    });
    actions.add(cancel);
    actions.add(save);

    content.add(header, BorderLayout.NORTH);
    content.add(form, BorderLayout.CENTER);
    content.add(actions, BorderLayout.SOUTH);
    return content;
  }

  private void addField(JPanel form, int row, String label, java.awt.Component field) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.NORTHWEST;
    labelConstraints.insets = new Insets(4, 0, 8, 12);
    form.add(new JLabel(label), labelConstraints);

    GridBagConstraints fieldConstraints = new GridBagConstraints();
    fieldConstraints.gridx = 1;
    fieldConstraints.gridy = row;
    fieldConstraints.weightx = 1;
    fieldConstraints.weighty = row == 2 ? 1 : 0;
    fieldConstraints.anchor = GridBagConstraints.NORTHWEST;
    fieldConstraints.fill = row == 2 ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL;
    fieldConstraints.insets = new Insets(0, 0, 8, 0);
    form.add(field, fieldConstraints);
  }
}
