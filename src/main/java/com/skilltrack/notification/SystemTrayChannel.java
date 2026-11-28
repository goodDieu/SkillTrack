package com.skilltrack.notification;

import com.skilltrack.ui.AppLogo;
import java.awt.SystemTray;
import java.awt.TrayIcon;

public final class SystemTrayChannel implements NotificationChannel {
  private final java.util.concurrent.atomic.AtomicReference<TrayIcon> trayIcon =
      new java.util.concurrent.atomic.AtomicReference<>();

  public String name() {
    return "TRAY";
  }

  public boolean send(String message) throws Exception {
    if (!SystemTray.isSupported()) return false;
    TrayIcon icon = trayIcon.get();
    if (icon == null) {
      icon = new TrayIcon(AppLogo.createIcon(32).getImage(), "SkillTrack");
      icon.setImageAutoSize(true);
      SystemTray.getSystemTray().add(icon);
      trayIcon.set(icon);
    }
    icon.displayMessage("SkillTrack", message, TrayIcon.MessageType.INFO);
    return true;
  }
}
