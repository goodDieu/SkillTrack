package com.skilltrack.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class TelegramChannel implements NotificationChannel {
  private static final ObjectMapper JSON = new ObjectMapper();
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
    String body =
        "chat_id="
            + URLEncoder.encode(chatId, StandardCharsets.UTF_8)
            + "&text="
            + URLEncoder.encode(message, StandardCharsets.UTF_8);
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    HttpResponse<String> response =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build()
            .send(request, HttpResponse.BodyHandlers.ofString());
    return response.statusCode() < 300
        && JSON.readTree(response.body()).path("ok").asBoolean(false);
  }
}
