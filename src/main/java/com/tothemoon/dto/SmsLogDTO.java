package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record SmsLogDTO(
    Long id,
    Integer attemptNumber,
    SmsStatus status,
    Instant sentAt,
    Instant deliveredAt,
    String errorCode) {}
