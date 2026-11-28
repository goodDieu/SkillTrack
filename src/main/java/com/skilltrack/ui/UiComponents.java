package com.skilltrack.ui;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.WindowEvent;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.ScrollPaneConstants;
import javax.swing.text.JTextComponent;

public final class UiComponents {
  private static final Set<Container> LISTENING_CONTAINERS =
      Collections.newSetFromMap(new WeakHashMap<>());
  private static boolean cursorListenerInstalled;

  private UiComponents() {}

  public static void installInteractiveCursors() {
    if (!cursorListenerInstalled) {
      AWTEventListener listener =
          event -> {
            if (event instanceof WindowEvent windowEvent
                && windowEvent.getID() == WindowEvent.WINDOW_OPENED) {
              installInteractiveCursors(windowEvent.getWindow());
            } else if (event instanceof ContainerEvent containerEvent
                && containerEvent.getID() == ContainerEvent.COMPONENT_ADDED) {
              installInteractiveCursors(containerEvent.getChild());
            } else if (event instanceof ComponentEvent componentEvent
                && componentEvent.getID() == ComponentEvent.COMPONENT_SHOWN
                && componentEvent.getComponent() instanceof Window window) {
              installInteractiveCursors(window);
            }
          };
      Toolkit.getDefaultToolkit()
          .addAWTEventListener(
              listener,
              AWTEvent.WINDOW_EVENT_MASK
                  | AWTEvent.CONTAINER_EVENT_MASK
                  | AWTEvent.COMPONENT_EVENT_MASK);
      cursorListenerInstalled = true;
    }
    for (Window window : Window.getWindows()) installInteractiveCursors(window);
  }

  static void installInteractiveCursors(Component component) {
    if (isInteractive(component) && !component.isCursorSet()) {
      component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    if (!(component instanceof Container container)) return;
    for (Component child : container.getComponents()) installInteractiveCursors(child);
    synchronized (LISTENING_CONTAINERS) {
      if (!LISTENING_CONTAINERS.add(container)) return;
    }
    container.addContainerListener(
        new ContainerListener() {
          @Override
          public void componentAdded(ContainerEvent event) {
            installInteractiveCursors(event.getChild());
          }

          @Override
          public void componentRemoved(ContainerEvent event) {}
        });
  }

  private static boolean isInteractive(Component component) {
    return component instanceof AbstractButton
        || component instanceof JComboBox<?>
        || component instanceof JList<?>
        || component instanceof JTable
        || component instanceof JTree
        || component instanceof JTabbedPane
        || (!(component instanceof JTextComponent)
            && component.getMouseListeners().length > 0
            && (component instanceof JLabel || component instanceof JPanel));
  }

  static JButton withIcon(JButton button, AppIcon.Name name, String description) {
    button.setIcon(new AppIcon(name, 18));
    button.setIconTextGap(7);
    if (description != null && !description.isBlank()) button.setToolTipText(description);
    return button;
  }

  static JScrollPane wrappingScrollPane(JTextArea textArea) {
    JScrollPane scrollPane = new JScrollPane(textArea);
    scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    return scrollPane;
  }
}
