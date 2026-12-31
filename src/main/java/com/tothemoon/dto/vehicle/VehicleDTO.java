package com.tothemoon.dto.vehicle;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.OdometerUnit;
import com.tothemoon.enums.Transmission;
import com.tothemoon.enums.VehicleRelationship;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @Size(max = 32) String regNumber,
  @Size(max = 2) String regCountry,
  @Size(max = 17) String vin,
  @Size(max = 80) String make,
  @Size(max = 80) String model,
  @Size(max = 80) String variant,
  @Size(max = 50) String color,
  String internalNote,
  Integer year,
  @PositiveOrZero Integer engineSizeCc,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer lastOdometerValue,
  FuelType fuelType,
  Transmission transmission,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) OdometerUnit lastOdometerUnit,
  LocalDate nctDueDate,
  LocalDate lastServiceDate,
  @Valid List<@NotNull CustomerLink> customers,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
) {
  public record CustomerLink(
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
    @NotNull Long customerId,
    @NotNull VehicleRelationship relationship
  ) {
  }
}
