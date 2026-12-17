package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RescheduleJobDTO(
    @NotNull LocalDate scheduledDate,
    @NotNull BookingBucket scheduledBucket,
    String reason,
    boolean allowOverCapacity) {}
