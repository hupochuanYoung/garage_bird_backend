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

public record VehicleDetailDTO(
    @JsonUnwrapped VehicleSummaryDTO summary,
    String vin,
    Integer lastOdometerValue,
    OdometerUnit lastOdometerUnit,
    LocalDate nctDueDate,
    LocalDate lastServiceDate,
    String internalNote,
    List<CustomerSummaryDTO> linkedCustomers) {}
