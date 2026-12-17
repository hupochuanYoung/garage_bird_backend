package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CreateJobDTO(
    Long existingCustomerId,
    @Valid CustomerInputDTO newCustomer,
    Long existingVehicleId,
    @Valid VehicleInputDTO newVehicle,
    @Valid List<JobItemInputDTO> items,
    @Min(0) Integer odometerValue,
    OdometerUnit odometerUnit,
    String customerNote,
    String internalNote) {}
