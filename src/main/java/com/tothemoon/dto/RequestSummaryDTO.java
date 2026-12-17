package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RequestSummaryDTO(
    Long id,
    String requestNumber,
    RequestType type,
    RequestStatus status,
    String displayStatus,
    RequestSource source,
    String customerName,
    String phone,
    String regNumber,
    String vehicleMake,
    String vehicleModel,
    Integer vehicleYear,
    String serviceSummary,
    LocalDate preferredDate,
    BookingBucket preferredBucket,
    QuoteStatus latestQuoteStatus,
    Long latestQuoteTotalCents,
    Instant createdAt) {}
