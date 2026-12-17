package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record NotificationSummaryDTO(
    Long id,
    NotificationType type,
    NotificationChannel channel,
    String maskedRecipient,
    NotificationStatus status,
    Instant scheduledAt,
    Integer attemptCount,
    SmsStatus latestDeliveryStatus) {}
