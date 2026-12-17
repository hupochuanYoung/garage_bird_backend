package com.tothemoon.dto.portal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.BookingBucket;
import jakarta.validation.Valid;

import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AvailabilityDTO(
  LocalDate date,
  boolean available,
  int remainingCapacity,
  @Valid List<BookingBucket> availableBuckets
) {
}
