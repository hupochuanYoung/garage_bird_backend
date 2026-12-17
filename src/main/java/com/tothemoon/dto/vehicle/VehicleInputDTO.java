package com.tothemoon.dto.vehicle;

import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.Transmission;

import java.time.LocalDate;

public record VehicleInputDTO(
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
  FuelType fuelType,
  Transmission transmission,
  LocalDate nctDueDate,
  LocalDate lastServiceDate
) {
}
