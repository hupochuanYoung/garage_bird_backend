package com.tothemoon.dto.vehicle;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.OdometerUnit;
import com.tothemoon.enums.Transmission;
import com.tothemoon.enums.VehicleRelationship;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  String regNumber,
  String regCountry,
  String vin,
  String make,
  String model,
  String variant,
  String color,
  String internalNote,
  Integer year,
  Integer engineSizeCc,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer lastOdometerValue,
  FuelType fuelType,
  Transmission transmission,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) OdometerUnit lastOdometerUnit,
  LocalDate nctDueDate,
  LocalDate lastServiceDate,
  @Valid List<@NotNull CustomerLink> customers
) {
  public record CustomerLink(@NotNull Long customerId, @NotNull VehicleRelationship relationship) {
  }
}
