package com.tothemoon.dto.job;

import com.tothemoon.enums.BookingBucket;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record JobScheduleDTO(
  @NotNull LocalDate scheduledDate,
  @NotNull BookingBucket scheduledBucket,
  String reason,
  Boolean allowOverCapacity,
  String overCapacityReason
) {
}
