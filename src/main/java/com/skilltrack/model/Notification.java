package com.skilltrack.model;

import java.time.LocalDateTime;

public record Notification(
    long id,
    long userId,
    String type,
    String message,
    LocalDateTime dateCreation,
    boolean lu,
    String refType,
    Long refId,
    String canal) {}
