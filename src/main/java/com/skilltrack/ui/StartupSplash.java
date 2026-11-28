package com.skilltrack.ui;

import java.awt.Dimension;
import java.awt.Image;
import java.awt.Toolkit;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;

public final class StartupSplash extends JFrame {
  public StartupSplash() {
    super(Messages.get("app.name"));
    setIconImages(AppLogo.createWindowIcons());
    setUndecorated(true);
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    Image image = AppLogo.loadImage();
    Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
    double scale =
        Math.min(
            1.0,
            Math.min(
                (screen.width * 0.7) / image.getWidth(null),
                (screen.height * 0.7) / image.getHeight(null)));
    int width = Math.max(1, (int) Math.round(image.getWidth(null) * scale));
    int height = Math.max(1, (int) Math.round(image.getHeight(null) * scale));
    Image scaled = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
    JLabel logo = new JLabel(new ImageIcon(scaled));
    logo.getAccessibleContext().setAccessibleName("Logo SkillTrack");
    setContentPane(logo);
    setSize(width, height);
    setLocationRelativeTo(null);
  }
}
