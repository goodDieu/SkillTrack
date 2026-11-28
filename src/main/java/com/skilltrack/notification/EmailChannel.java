package com.skilltrack.notification;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.util.Properties;

public final class EmailChannel implements NotificationChannel {
  private final String host;
  private final int port;
  private final String user;
  private final String password;
  private final String sender;
  private final String recipient;
  private final boolean ssl;

  public EmailChannel(String host, int port, String user, String password, String recipient) {
    this(host, port, user, password, user, recipient, false);
  }

  public EmailChannel(
      String host, int port, String user, String password, String recipient, boolean ssl) {
    this(host, port, user, password, user, recipient, ssl);
  }

  public EmailChannel(
      String host,
      int port,
      String user,
      String password,
      String sender,
      String recipient,
      boolean ssl) {
    this.host = host;
    this.port = port;
    this.user = user;
    this.password = password;
    this.sender = sender;
    this.recipient = recipient;
    this.ssl = ssl;
  }

  public String name() {
    return "EMAIL";
  }

  public boolean send(String message) throws Exception {
    if (host == null
        || host.isBlank()
        || sender == null
        || sender.isBlank()
        || recipient == null
        || recipient.isBlank()) return false;
    boolean authenticate = user != null && !user.isBlank();
    Properties properties = new Properties();
    properties.put("mail.smtp.host", host);
    properties.put("mail.smtp.port", String.valueOf(port));
    properties.put("mail.smtp.auth", Boolean.toString(authenticate));
    properties.put("mail.smtp.starttls.enable", Boolean.toString(!ssl));
    properties.put("mail.smtp.starttls.required", Boolean.toString(!ssl));
    properties.put("mail.smtp.ssl.enable", Boolean.toString(ssl));
    properties.put("mail.smtp.connectiontimeout", "5000");
    properties.put("mail.smtp.timeout", "10000");
    Session session = Session.getInstance(properties, authenticator());
    Message email = new MimeMessage(session);
    email.setFrom(new InternetAddress(sender));
    email.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient));
    email.setSubject("SkillTrack notification");
    email.setText(message);
    Transport.send(email);
    return true;
  }

  private Authenticator authenticator() {
    if (user == null || user.isBlank()) return null;
    return new Authenticator() {
      @Override
      protected PasswordAuthentication getPasswordAuthentication() {
        return new PasswordAuthentication(user, password);
      }
    };
  }
}
