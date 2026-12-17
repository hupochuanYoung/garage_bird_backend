package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record JobSummaryDTO(
    Long id,
    String jobNumber,
    Long customerId,
    String customerName,
    String customerPhone,
    Long vehicleId,
    String regNumber,
    String make,
    String model,
    String serviceSummary,
    JobStage stage,
    LocalDate scheduledDate,
    BookingBucket scheduledBucket,
    Long estimatedTotalCents,
    boolean priceIncomplete,
    Long finalPriceCents,
    String currency) {}
