package com.skilltrack.notification;

import com.skilltrack.ui.AppLogo;
import java.awt.SystemTray;
import java.awt.TrayIcon;

public final class SystemTrayChannel implements NotificationChannel {
  private static final Object TRAY_LOCK = new Object();
  private static TrayIcon sharedTrayIcon;
  private static boolean shutdownHookRegistered;

  public String name() {
    return "TRAY";
  }

  public boolean send(String message) throws Exception {
    if (!SystemTray.isSupported()) return false;
    TrayIcon icon = getOrCreateTrayIcon();
    icon.displayMessage("SkillTrack", message == null ? "" : message, TrayIcon.MessageType.INFO);
    return true;
  }

  private static TrayIcon getOrCreateTrayIcon() throws Exception {
    synchronized (TRAY_LOCK) {
      if (sharedTrayIcon == null) {
        TrayIcon icon = new TrayIcon(AppLogo.createIcon(32).getImage(), "SkillTrack");
        icon.setImageAutoSize(true);
        SystemTray.getSystemTray().add(icon);
        sharedTrayIcon = icon;
        if (!shutdownHookRegistered) {
          shutdownHookRegistered = true;
          Runtime.getRuntime()
              .addShutdownHook(
                  new Thread(
                      () -> {
                        synchronized (TRAY_LOCK) {
                          if (sharedTrayIcon != null && SystemTray.isSupported()) {
                            SystemTray.getSystemTray().remove(sharedTrayIcon);
                            sharedTrayIcon = null;
                          }
                        }
                      },
                      "skilltrack-tray-cleanup"));
        }
      }
      return sharedTrayIcon;
    }
  }
}
