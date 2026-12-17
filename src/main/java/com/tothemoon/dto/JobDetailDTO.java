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

public record JobDetailDTO(
    @JsonUnwrapped JobSummaryDTO summary,
    Long requestId,
    Long quoteId,
    CustomerSummaryDTO customer,
    VehicleSummaryDTO vehicle,
    Integer estimatedMinutes,
    Integer odometerValue,
    OdometerUnit odometerUnit,
    HoldReason holdReason,
    String customerNote,
    String internalNote,
    List<JobItemDTO> items,
    List<JobStatusChangeDTO> timeline,
    String cancellationReason) {}
