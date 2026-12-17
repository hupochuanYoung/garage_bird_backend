package com.tothemoon.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Safe vehicle fields only (no VIN, odometer or internal note). Also used for vehicle snapshots. */
public record VehicleSummaryDTO(
    Long id,
    String regNumber,
    String regCountry,
    String make,
    String model,
    Integer year,
    String variant,
    FuelType fuelType,
    Integer engineSizeCc,
    Transmission transmission,
    String color) {}
