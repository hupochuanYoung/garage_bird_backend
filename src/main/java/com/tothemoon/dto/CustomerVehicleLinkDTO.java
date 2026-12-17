package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CustomerVehicleLinkDTO(
    @NotNull Long customerId,
    @NotNull Long vehicleId,
    VehicleRelationship relationship,
    Boolean nctReminderEnabled,
    Boolean serviceReminderEnabled) {}
