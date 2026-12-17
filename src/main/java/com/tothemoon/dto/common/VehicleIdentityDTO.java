package com.tothemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.Transmission;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleIdentityDTO(
  String regNumber,
  String regCountry,
  String make,
  String model,
  String variant,
  String vin,
  Integer year,
  Integer engineSizeCc,
  FuelType fuelType,
  Transmission transmission
) {
}
