package com.skilltrack.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import javax.swing.Icon;

/** Small, resolution-independent line icons used by the desktop interface. */
public final class AppIcon implements Icon {
  public enum Name {
    DASHBOARD,
    CHALLENGE,
    GOAL,
    METHOD,
    CAREER,
    STUDIO,
    PROGRAMME,
    NOTIFICATION,
    SETTINGS,
    PLUS,
    REFRESH,
    EYE,
    EYE_OFF,
    THEME,
    LOGIN,
    REGISTER,
    KEY,
    PROFILE,
    LOGOUT,
    CHEVRON,
    EDIT,
    DELETE,
    DETAILS,
    CHECK,
    CLOSE,
    EXPORT,
    SAVE,
    RESTORE,
    SEARCH,
    SUN,
    MOON,
    COPY,
    STAR,
    KANBAN,
    LIST,
    MORE,
    CHEVRON_LEFT,
    CHEVRON_RIGHT,
    PIN,
    PIN_FILLED,
    CLOCK,
    SIDEBAR_COLLAPSE,
    SIDEBAR_EXPAND
  }

  private final Name name;
  private final Color color;
  private final int size;

  public AppIcon(Name name, Color color, int size) {
    this.name = name;
    this.color = color;
    this.size = size;
  }

  public AppIcon(Name name, int size) {
    this(name, null, size);
  }

  @Override
  public int getIconWidth() {
    return size;
  }

  @Override
  public int getIconHeight() {
    return size;
  }

  @Override
  public void paintIcon(Component component, Graphics graphics, int x, int y) {
    Graphics2D g = (Graphics2D) graphics.create();
    g.translate(x, y);
    g.scale(size / 24.0, size / 24.0);
    g.setColor(
        color != null
            ? ThemeColor.live(color)
            : component == null ? Color.BLACK : component.getForeground());
    g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    switch (name) {
      case DASHBOARD -> dashboard(g);
      case CHALLENGE -> challenge(g);
      case GOAL -> goal(g);
      case METHOD -> method(g);
      case CAREER -> career(g);
      case STUDIO -> studio(g);
      case PROGRAMME -> programme(g);
      case NOTIFICATION -> notification(g);
      case SETTINGS -> settings(g);
      case PLUS -> {
        g.draw(new Line2D.Double(12, 5, 12, 19));
        g.draw(new Line2D.Double(5, 12, 19, 12));
      }
      case REFRESH -> refresh(g);
      case EYE, EYE_OFF -> eye(g, name == Name.EYE_OFF);
      case THEME -> theme(g);
      case LOGIN -> login(g);
      case REGISTER -> register(g);
      case KEY -> key(g);
      case PROFILE -> profile(g);
      case LOGOUT -> logout(g);
      case CHEVRON -> {
        g.draw(new Line2D.Double(7, 9, 12, 14));
        g.draw(new Line2D.Double(12, 14, 17, 9));
      }
      case EDIT -> edit(g);
      case DELETE -> delete(g);
      case DETAILS -> details(g);
      case CHECK -> check(g);
      case CLOSE -> close(g);
      case EXPORT -> export(g);
      case SAVE -> save(g);
      case RESTORE -> restore(g);
      case SEARCH -> search(g);
      case SUN -> sun(g);
      case MOON -> moon(g);
      case COPY -> copy(g);
      case STAR -> star(g);
      case KANBAN -> kanban(g);
      case LIST -> listView(g);
      case MORE -> more(g);
      case CHEVRON_LEFT -> {
        g.draw(new Line2D.Double(15, 6, 9, 12));
        g.draw(new Line2D.Double(9, 12, 15, 18));
      }
      case CHEVRON_RIGHT -> {
        g.draw(new Line2D.Double(9, 6, 15, 12));
        g.draw(new Line2D.Double(15, 12, 9, 18));
      }
      case PIN, PIN_FILLED -> pin(g, name == Name.PIN_FILLED);
      case SIDEBAR_COLLAPSE, SIDEBAR_EXPAND -> sidebarToggle(g, name == Name.SIDEBAR_EXPAND);
      case CLOCK -> {
        g.draw(new Ellipse2D.Double(4, 4, 16, 16));
        g.draw(new Line2D.Double(12, 8, 12, 12));
        g.draw(new Line2D.Double(12, 12, 15, 14));
      }
    }
    g.dispose();
  }

  private void dashboard(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 3, 7.5, 7.5, 2.5, 2.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(13.5, 3, 7.5, 7.5, 2.5, 2.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 13.5, 7.5, 7.5, 2.5, 2.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(13.5, 13.5, 7.5, 7.5, 2.5, 2.5));
  }

  private void challenge(Graphics2D g) {
    g.draw(new Ellipse2D.Double(3, 3, 18, 18));
    g.draw(new Ellipse2D.Double(8, 8, 8, 8));
    g.draw(new Line2D.Double(12, 12, 19.5, 4.5));
    g.fill(new Ellipse2D.Double(18.5, 3.5, 3, 3));
  }

  private void goal(Graphics2D g) {
    g.draw(new Line2D.Double(6, 21, 6, 4));
    Path2D flag = new Path2D.Double();
    flag.moveTo(7, 5);
    flag.lineTo(19, 5);
    flag.lineTo(16, 9);
    flag.lineTo(19, 13);
    flag.lineTo(7, 13);
    flag.closePath();
    g.draw(flag);
  }

  private void method(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(4.5, 3, 15, 18, 3, 3));
    g.draw(new Line2D.Double(8, 8, 16, 8));
    g.draw(new Line2D.Double(8, 12, 16, 12));
    g.draw(new Line2D.Double(8, 16, 13.5, 16));
  }

  private void career(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 14, 4, 7, 1.5, 1.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(10, 9, 4, 12, 1.5, 1.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(17, 4, 4, 17, 1.5, 1.5));
    g.draw(new Line2D.Double(5, 12, 12, 7));
    g.draw(new Line2D.Double(14, 7, 19, 4));
  }

  private void notification(Graphics2D g) {
    Path2D bell = new Path2D.Double();
    bell.moveTo(5, 17);
    bell.curveTo(7, 15, 6, 8, 12, 7);
    bell.curveTo(18, 8, 17, 15, 19, 17);
    bell.closePath();
    g.draw(bell);
    g.draw(new Line2D.Double(4, 18, 20, 18));
    g.draw(new Ellipse2D.Double(10, 19, 4, 3));
  }

  private void settings(Graphics2D g) {
    g.draw(new Ellipse2D.Double(4, 4, 16, 16));
    g.draw(new Ellipse2D.Double(9, 9, 6, 6));
    for (int angle = 0; angle < 360; angle += 45) {
      double radians = Math.toRadians(angle);
      double inner = 8.5;
      double outer = 11;
      g.draw(
          new Line2D.Double(
              12 + Math.cos(radians) * inner,
              12 + Math.sin(radians) * inner,
              12 + Math.cos(radians) * outer,
              12 + Math.sin(radians) * outer));
    }
  }

  private void refresh(Graphics2D g) {
    g.drawArc(4, 4, 16, 16, 45, 290);
    Path2D arrow = new Path2D.Double();
    arrow.moveTo(17, 3);
    arrow.lineTo(21, 4);
    arrow.lineTo(20, 8);
    g.draw(arrow);
  }

  private void eye(Graphics2D g, boolean crossed) {
    Path2D outline = new Path2D.Double();
    outline.moveTo(2, 12);
    outline.quadTo(12, 2, 22, 12);
    outline.quadTo(12, 22, 2, 12);
    g.draw(outline);
    g.draw(new Ellipse2D.Double(9, 9, 6, 6));
    if (crossed) g.draw(new Line2D.Double(4, 20, 20, 4));
  }

  private void theme(Graphics2D g) {
    g.draw(new Ellipse2D.Double(4, 4, 16, 16));
    g.draw(new Line2D.Double(12, 4, 12, 20));
    g.draw(new Line2D.Double(12, 4, 17, 6));
    g.draw(new Line2D.Double(12, 20, 17, 18));
  }

  private void login(Graphics2D g) {
    g.drawRoundRect(4, 3, 10, 18, 2, 2);
    g.draw(new Line2D.Double(10, 12, 21, 12));
    g.draw(new Line2D.Double(16, 7, 21, 12));
    g.draw(new Line2D.Double(16, 17, 21, 12));
  }

  private void register(Graphics2D g) {
    g.draw(new Ellipse2D.Double(3, 3, 10, 10));
    g.drawArc(2, 13, 13, 9, 0, 180);
    g.draw(new Line2D.Double(18, 8, 18, 18));
    g.draw(new Line2D.Double(13, 13, 23, 13));
  }

  private void key(Graphics2D g) {
    g.draw(new Ellipse2D.Double(3, 8, 10, 10));
    g.draw(new Line2D.Double(11, 16, 21, 6));
    g.draw(new Line2D.Double(17, 10, 20, 13));
    g.draw(new Line2D.Double(14, 13, 17, 16));
  }

  private void profile(Graphics2D g) {
    g.draw(new Ellipse2D.Double(8, 3, 8, 8));
    g.drawArc(3, 12, 18, 11, 0, 180);
  }

  private void logout(Graphics2D g) {
    g.drawRoundRect(3, 3, 10, 18, 2, 2);
    g.draw(new Line2D.Double(10, 12, 21, 12));
    g.draw(new Line2D.Double(16, 7, 21, 12));
    g.draw(new Line2D.Double(16, 17, 21, 12));
  }

  private void edit(Graphics2D g) {
    g.draw(new Line2D.Double(5, 18, 17, 6));
    g.draw(new Line2D.Double(14.5, 5.5, 18.5, 9.5));
    Path2D tip = new Path2D.Double();
    tip.moveTo(4, 20);
    tip.lineTo(8, 19);
    tip.lineTo(5, 16);
    tip.closePath();
    g.draw(tip);
  }

  private void delete(Graphics2D g) {
    g.draw(new Line2D.Double(5, 7, 19, 7));
    g.draw(new Line2D.Double(9, 4, 15, 4));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(7, 8, 10, 12, 1.5, 1.5));
    g.draw(new Line2D.Double(10, 11, 10, 17));
    g.draw(new Line2D.Double(14, 11, 14, 17));
  }

  private void details(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(4, 3, 16, 18, 2, 2));
    g.draw(new Line2D.Double(8, 8, 16, 8));
    g.draw(new Line2D.Double(8, 12, 16, 12));
    g.draw(new Line2D.Double(8, 16, 13, 16));
  }

  private void check(Graphics2D g) {
    g.draw(new Line2D.Double(4, 13, 9, 18));
    g.draw(new Line2D.Double(9, 18, 20, 6));
  }

  private void close(Graphics2D g) {
    g.draw(new Line2D.Double(6, 6, 18, 18));
    g.draw(new Line2D.Double(18, 6, 6, 18));
  }

  private void export(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(4, 3, 16, 18, 2, 2));
    g.draw(new Line2D.Double(8, 8, 16, 8));
    g.draw(new Line2D.Double(8, 12, 16, 12));
    g.draw(new Line2D.Double(8, 16, 12, 16));
    g.draw(new Line2D.Double(14, 16, 19, 16));
    g.draw(new Line2D.Double(16, 13, 19, 16));
    g.draw(new Line2D.Double(16, 19, 19, 16));
  }

  private void save(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(4, 3, 16, 18, 2, 2));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(8, 3, 8, 6, 1, 1));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(8, 13, 8, 6, 1, 1));
  }

  private void restore(Graphics2D g) {
    g.drawArc(4, 4, 16, 16, 40, 280);
    g.draw(new Line2D.Double(5, 3, 5, 8));
    g.draw(new Line2D.Double(5, 8, 10, 8));
    g.draw(new Line2D.Double(12, 8, 12, 13));
    g.draw(new Line2D.Double(12, 13, 16, 13));
    g.draw(new Line2D.Double(16, 13, 16, 17));
  }

  private void search(Graphics2D g) {
    g.draw(new Ellipse2D.Double(3, 3, 13, 13));
    g.draw(new Line2D.Double(13, 13, 21, 21));
  }

  private void sun(Graphics2D g) {
    g.draw(new Ellipse2D.Double(8, 8, 8, 8));
    for (int angle = 0; angle < 360; angle += 45) {
      double radians = Math.toRadians(angle);
      g.draw(
          new Line2D.Double(
              12 + Math.cos(radians) * 7,
              12 + Math.sin(radians) * 7,
              12 + Math.cos(radians) * 10,
              12 + Math.sin(radians) * 10));
    }
  }

  private void moon(Graphics2D g) {
    Path2D crescent = new Path2D.Double();
    crescent.moveTo(17, 3);
    crescent.curveTo(10, 4, 7, 9, 8, 14);
    crescent.curveTo(9, 20, 15, 22, 21, 18);
    crescent.curveTo(16, 17, 13, 13, 13, 9);
    crescent.curveTo(13, 6, 14, 4, 17, 3);
    g.draw(crescent);
  }

  private void programme(Graphics2D g) {
    Path2D book = new Path2D.Double();
    book.moveTo(12, 6);
    book.curveTo(10, 4.5, 6.5, 4, 3.5, 4.5);
    book.lineTo(3.5, 18.5);
    book.curveTo(6.5, 18, 10, 18.5, 12, 20);
    book.curveTo(14, 18.5, 17.5, 18, 20.5, 18.5);
    book.lineTo(20.5, 4.5);
    book.curveTo(17.5, 4, 14, 4.5, 12, 6);
    g.draw(book);
    g.draw(new java.awt.geom.Line2D.Double(12, 6, 12, 20));
  }

  private void studio(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 18, 16, 3, 3));
    g.draw(new Ellipse2D.Double(6.5, 7.5, 3, 3));
    Path2D hills = new Path2D.Double();
    hills.moveTo(4, 17);
    hills.lineTo(10, 12);
    hills.lineTo(14, 15.5);
    hills.lineTo(17.5, 11.5);
    hills.lineTo(20, 17);
    g.draw(hills);
  }

  private void copy(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(8, 8, 12, 13, 2.5, 2.5));
    Path2D back = new Path2D.Double();
    back.moveTo(16, 8);
    back.lineTo(16, 5.5);
    back.quadTo(16, 3.5, 14, 3.5);
    back.lineTo(6.5, 3.5);
    back.quadTo(4.5, 3.5, 4.5, 5.5);
    back.lineTo(4.5, 14.5);
    back.quadTo(4.5, 16.5, 6.5, 16.5);
    back.lineTo(8, 16.5);
    g.draw(back);
  }

  private void star(Graphics2D g) {
    Path2D star = new Path2D.Double();
    for (int i = 0; i < 10; i++) {
      double angle = Math.toRadians(-90 + i * 36);
      double radius = (i % 2 == 0) ? 9.2 : 4.2;
      double px = 12 + Math.cos(angle) * radius;
      double py = 12 + Math.sin(angle) * radius;
      if (i == 0) star.moveTo(px, py);
      else star.lineTo(px, py);
    }
    star.closePath();
    g.draw(star);
  }

  private void kanban(Graphics2D g) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 4.8, 16, 1.5, 1.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(9.6, 4, 4.8, 11.5, 1.5, 1.5));
    g.draw(new java.awt.geom.RoundRectangle2D.Double(16.2, 4, 4.8, 14, 1.5, 1.5));
  }

  private void listView(Graphics2D g) {
    g.draw(new Line2D.Double(8, 6, 20, 6));
    g.draw(new Line2D.Double(8, 12, 20, 12));
    g.draw(new Line2D.Double(8, 18, 20, 18));
    g.fill(new Ellipse2D.Double(3.5, 4.8, 2.4, 2.4));
    g.fill(new Ellipse2D.Double(3.5, 10.8, 2.4, 2.4));
    g.fill(new Ellipse2D.Double(3.5, 16.8, 2.4, 2.4));
  }

  private void more(Graphics2D g) {
    g.fill(new Ellipse2D.Double(10, 4, 4, 4));
    g.fill(new Ellipse2D.Double(10, 10, 4, 4));
    g.fill(new Ellipse2D.Double(10, 16, 4, 4));
  }

  private void pin(Graphics2D g, boolean filled) {
    Path2D head = new Path2D.Double();
    head.moveTo(9, 4);
    head.lineTo(15, 4);
    head.lineTo(14, 10);
    head.lineTo(17, 14);
    head.lineTo(7, 14);
    head.lineTo(10, 10);
    head.closePath();
    if (filled) g.fill(head);
    g.draw(head);
    g.draw(new Line2D.Double(12, 14, 12, 20));
  }

  /** A window with its side panel, and a chevron pointing where the panel goes. */
  private static void sidebarToggle(Graphics2D g, boolean expand) {
    g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 18, 16, 4, 4));
    g.draw(new Line2D.Double(9, 4, 9, 20));
    if (expand) {
      g.draw(new Line2D.Double(13.5, 9, 16.5, 12));
      g.draw(new Line2D.Double(16.5, 12, 13.5, 15));
    } else {
      g.draw(new Line2D.Double(16.5, 9, 13.5, 12));
      g.draw(new Line2D.Double(13.5, 12, 16.5, 15));
    }
  }
}
