package com.skilltrack.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

public final class TelegramChannel implements NotificationChannel {
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Pattern BOT_TOKEN_PATTERN =
      Pattern.compile("^[0-9]+:[A-Za-z0-9_-]{20,}$");
  private static final HttpClient SHARED_CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private final String token;
  private final String chatId;

  public TelegramChannel(String token, String chatId) {
    this.token = token;
    this.chatId = chatId;
  }

  public String name() {
    return "TELEGRAM";
  }

  public boolean send(String message) throws Exception {
    if (token == null || token.isBlank() || chatId == null || chatId.isBlank()) return false;
    String normalizedToken = token.trim();
    if (!BOT_TOKEN_PATTERN.matcher(normalizedToken).matches()) {
      throw new IllegalArgumentException("Invalid Telegram bot token format");
    }
    String safeMessage = message == null ? "" : message;
    String body =
        "chat_id="
            + URLEncoder.encode(chatId.trim(), StandardCharsets.UTF_8)
            + "&text="
            + URLEncoder.encode(safeMessage, StandardCharsets.UTF_8);
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create("https://api.telegram.org/bot" + normalizedToken + "/sendMessage"))
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    HttpResponse<String> response =
        SHARED_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    int status = response.statusCode();
    return status >= 200
        && status < 300
        && JSON.readTree(response.body()).path("ok").asBoolean(false);
  }
}
