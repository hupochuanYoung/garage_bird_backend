package com.tothemoon.dto.garage;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GarageSettingsDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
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
  @PositiveOrZero Long labourRateCents,
  BigDecimal latitude,
  BigDecimal longitude,
  @PositiveOrZero Integer maxDailyCapacity,
  @PositiveOrZero Integer leadTimeHours,
  Boolean active,
  @Valid List<@NotNull BusinessHours> businessHours,
  @Valid List<@NotNull Closure> closures,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
) {
  public record Closure(
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate,
    String reason
  ) {
  }

  public record BusinessHours(
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
    @NotNull Integer dayOfWeek,
    @NotNull LocalTime openTime,
    @NotNull LocalTime closeTime
  ) {
  }
}
