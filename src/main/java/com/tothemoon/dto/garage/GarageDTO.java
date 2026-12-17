package com.tothemoon.dto.garage;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GarageDTO(
  Long id,
  String name,
  String phone,
  String email,
  String addressLine1,
  String addressLine2,
  String city,
  String county,
  String eircode,
  String timezone,
  String currency,
  BigDecimal latitude,
  BigDecimal longitude,
  Integer maxDailyCapacity,
  Integer leadTimeHours,
  boolean active,
  @Valid List<BusinessHoursDTO> businessHours
) {
  public record BusinessHoursDTO(
    @NotNull Integer dayOfWeek,
    @NotNull LocalTime openTime,
    @NotNull LocalTime closeTime
  ) {
  }
}
