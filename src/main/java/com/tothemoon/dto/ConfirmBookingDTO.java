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

public record ConfirmBookingDTO(
    Long requestId,
    @NotNull LocalDate scheduledDate,
    @NotNull BookingBucket scheduledBucket,
    Long existingCustomerId,
    @Valid CustomerInputDTO newCustomer,
    Long existingVehicleId,
    @Valid VehicleInputDTO newVehicle,
    @Valid List<JobItemInputDTO> items,
    @Min(0) Integer estimatedMinutes,
    String internalNote,
    boolean allowOverCapacity) {}
