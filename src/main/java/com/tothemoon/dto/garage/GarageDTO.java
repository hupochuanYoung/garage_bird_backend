package com.tothemoon.dto.garage;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GarageDTO(
  Long id,
  String name,
  String phone,
  @Email String email,
  String addressLine1,
  String addressLine2,
  String city,
  String county,
  String eircode,
  String timezone,
  String currency,
  BigDecimal latitude,
  BigDecimal longitude,
  @PositiveOrZero Integer maxDailyCapacity,
  @PositiveOrZero Integer leadTimeHours,
  Boolean active,
  @Valid List<BusinessHoursDTO> businessHours
) {
  public record BusinessHoursDTO(
    @NotNull Integer dayOfWeek,
    @NotNull LocalTime openTime,
    @NotNull LocalTime closeTime
  ) {
  }
}
