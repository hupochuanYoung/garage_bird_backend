package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record SubmitRequestDTO(
    @NotNull RequestType type,
    @Valid RequestContactDTO customer,
    @Valid RequestVehicleDTO vehicle,
    @Valid @Size(max = 50) List<RequestItemInputDTO> items,
    LocalDate preferredDate,
    BookingBucket preferredBucket,
    String customerNote,
    ContactChannel contactChannel) {}
