package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RequestVehicleDTO(
    @Size(max = 32) String regNumber,
    @Size(min = 2, max = 2) String regCountry,
    @Size(max = 80) String make,
    @Size(max = 80) String model,
    Integer year,
    @Size(max = 80) String variant,
    FuelType fuelType,
    Integer engineSizeCc,
    Transmission transmission,
    @Size(max = 17) String vin) {}
