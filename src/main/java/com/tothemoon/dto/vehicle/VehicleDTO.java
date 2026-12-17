package com.tothemoon.dto.vehicle;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.OdometerUnit;
import com.tothemoon.enums.Transmission;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleDTO(
  Long id,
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
  Integer lastOdometerValue,
  FuelType fuelType,
  Transmission transmission,
  OdometerUnit lastOdometerUnit,
  LocalDate nctDueDate,
  LocalDate lastServiceDate
) {
}
